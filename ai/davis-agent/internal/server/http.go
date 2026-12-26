package server

import (
	"context"
	"encoding/json"
	"fmt"
	"log/slog"
	"net/http"
	"strings"
	"sync"

	"github.com/google/uuid"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agent"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/summarizer"
)

// Handler serves HTTP endpoints for AG-UI SSE chat, cancellation, health checks,
// and structured diagnosis conclusion extraction.
type Handler struct {
	runtime    *agent.Runtime
	activeRuns sync.Map // conversationID -> *activeRun
}

type activeRun struct {
	cancel context.CancelFunc
}

type cancelRequest struct {
	ConversationID string `json:"conversationId"`
}

type summarizeRequest struct {
	RawReport string `json:"rawReport"`
	Operator  string `json:"operator,omitempty"`
}

type summarizeResponse struct {
	Status     string                           `json:"status"`
	Result     summarizer.SimplificationSummary `json:"result"`
	ResultJSON string                           `json:"resultJson"`
}

func NewHandler(rt *agent.Runtime) http.Handler {
	h := &Handler{runtime: rt}
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", h.handleHealth)
	mux.HandleFunc("GET /health", h.handleHealth)
	mux.HandleFunc("POST /api/v1/agui/chat", h.handleChatSSE)
	mux.HandleFunc("POST /api/v1/agui/cancel", h.handleCancel)
	mux.HandleFunc("POST /api/v1/workflows/summarize", h.handleSummarize)
	return mux
}

func (h *Handler) handleHealth(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"status":        "UP",
		"service":       "davis-agent",
		"llmConfigured": h.runtime.HasLLM(),
	})
}

func (h *Handler) handleChatSSE(w http.ResponseWriter, r *http.Request) {
	flusher, ok := w.(http.Flusher)
	if !ok {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "streaming unsupported"})
		return
	}

	var req agent.ChatRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json body"})
		return
	}
	if strings.TrimSpace(req.ConversationID) == "" {
		req.ConversationID = uuid.NewString()
	}

	prepareSSEHeaders(w)
	flusher.Flush()

	runCtx, cancel := context.WithCancel(r.Context())
	handle := &activeRun{cancel: cancel}
	h.registerRun(req.ConversationID, handle)
	defer h.unregisterRun(req.ConversationID, handle)

	err := h.runtime.ChatStream(runCtx, req, func(ev agui.Event) error {
		return writeSSEEvent(w, flusher, ev)
	})
	if err != nil && runCtx.Err() == nil {
		slog.Warn("davis chat stream ended with error", "conversationId", req.ConversationID, "err", err)
	}
	_, _ = fmt.Fprint(w, "data: [DONE]\n\n")
	flusher.Flush()
}

func (h *Handler) handleCancel(w http.ResponseWriter, r *http.Request) {
	var req cancelRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json body"})
		return
	}
	convID := strings.TrimSpace(req.ConversationID)
	cancelled := false
	if convID != "" {
		if entry, ok := h.activeRuns.LoadAndDelete(convID); ok {
			if run, ok := entry.(*activeRun); ok && run.cancel != nil {
				run.cancel()
				cancelled = true
			}
		}
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"conversationId": convID,
		"cancelled":      cancelled,
	})
}

func (h *Handler) handleSummarize(w http.ResponseWriter, r *http.Request) {
	var req summarizeRequest
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid json body"})
		return
	}
	if strings.TrimSpace(req.RawReport) == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "rawReport is required"})
		return
	}

	summary, rawJSON, err := h.runtime.Summarize(r.Context(), req.RawReport)
	if err != nil {
		slog.Warn("davis summarize failed", "operator", req.Operator, "err", err)
		writeJSON(w, http.StatusUnprocessableEntity, map[string]string{
			"status": "failed",
			"error":  err.Error(),
		})
		return
	}

	writeJSON(w, http.StatusOK, summarizeResponse{
		Status:     "succeeded",
		Result:     summary,
		ResultJSON: rawJSON,
	})
}

func (h *Handler) registerRun(convID string, handle *activeRun) {
	if prev, loaded := h.activeRuns.Swap(convID, handle); loaded {
		if prevRun, ok := prev.(*activeRun); ok && prevRun.cancel != nil {
			prevRun.cancel()
		}
	}
}

func (h *Handler) unregisterRun(convID string, handle *activeRun) {
	if handle.cancel != nil {
		handle.cancel()
	}
	h.activeRuns.CompareAndDelete(convID, handle)
}

func prepareSSEHeaders(w http.ResponseWriter) {
	h := w.Header()
	h.Set("Content-Type", "text/event-stream; charset=utf-8")
	h.Set("Cache-Control", "no-cache, no-transform")
	h.Set("Connection", "keep-alive")
	h.Set("X-Accel-Buffering", "no")
}

func writeSSEEvent(w http.ResponseWriter, flusher http.Flusher, ev agui.Event) error {
	payload, err := json.Marshal(ev)
	if err != nil {
		return err
	}
	if _, err := fmt.Fprintf(w, "event: %s\ndata: %s\n\n", ev.Type, payload); err != nil {
		return err
	}
	flusher.Flush()
	return nil
}

func writeJSON(w http.ResponseWriter, status int, body any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(body)
}
