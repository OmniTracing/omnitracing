package agui

import (
	"encoding/json"
	"fmt"
	"iter"
	"strings"
	"time"

	"github.com/google/uuid"
	"google.golang.org/adk/v2/session"
	"google.golang.org/genai"
)

const (
	TypeRunStarted         = "RUN_STARTED"
	TypeRunFinished        = "RUN_FINISHED"
	TypeRunError           = "RUN_ERROR"
	TypeTextMessageStart   = "TEXT_MESSAGE_START"
	TypeTextMessageContent = "TEXT_MESSAGE_CONTENT"
	TypeTextMessageEnd     = "TEXT_MESSAGE_END"
	TypeToolCallStart      = "TOOL_CALL_START"
	TypeToolCallArgs       = "TOOL_CALL_ARGS"
	TypeToolCallEnd        = "TOOL_CALL_END"
	TypeToolCallResult     = "TOOL_CALL_RESULT"
)

// Event represents an AG-UI protocol SSE event compatible with both observation-ai
// KnotSseEventObj and the web/console shadcn Trace & Bubble stream consumer.
type Event struct {
	Type            string         `json:"type"`
	Timestamp       int64          `json:"timestamp"`
	ThreadID        string         `json:"threadId,omitempty"`
	RunID           string         `json:"runId,omitempty"`
	MessageID       string         `json:"messageId,omitempty"`
	Role            string         `json:"role,omitempty"`
	Offset          int            `json:"offset"`
	Delta           string         `json:"delta,omitempty"`
	Content         string         `json:"content,omitempty"`
	ToolCallID      string         `json:"toolCallId,omitempty"`
	ToolCallName    string         `json:"toolCallName,omitempty"`
	ParentMessageID string         `json:"parentMessageId,omitempty"`
	DurationMs      int64          `json:"durationMs,omitempty"`
	IsError         bool           `json:"isError,omitempty"`
	StepName        string         `json:"stepName,omitempty"`
	RawEvent        map[string]any `json:"rawEvent,omitempty"`
}

// Sink receives translated AG-UI events in strict sequential order.
type Sink func(Event) error

// StreamRun consumes an ADK Runner sequence and emits standard AG-UI SSE lifecycle,
// structured TOOL_CALL_* activity events, and TEXT_MESSAGE_* markdown deltas.
func StreamRun(threadID string, seq iter.Seq2[*session.Event, error], sink Sink) error {
	tr := newTranslator(threadID, sink)
	if err := tr.emit(Event{Type: TypeRunStarted, Role: "assistant"}); err != nil {
		return err
	}

	for ev, runErr := range seq {
		if runErr != nil {
			_ = tr.closeOpenText()
			_ = tr.emit(Event{
				Type:    TypeRunError,
				Delta:   runErr.Error(),
				Content: runErr.Error(),
				IsError: true,
			})
			return runErr
		}
		if ev == nil {
			continue
		}
		if err := tr.handleADKEvent(ev); err != nil {
			return err
		}
	}

	if err := tr.closeOpenText(); err != nil {
		return err
	}
	return tr.emit(Event{
		Type:      TypeRunFinished,
		MessageID: tr.messageID,
		Role:      "assistant",
		RawEvent:  map[string]any{"message_id": tr.messageID},
	})
}

// StreamStaticNotice emits a complete AG-UI message turn for fallback notices
// (for example when no LLM API key is configured in demo deployments).
func StreamStaticNotice(threadID, notice string, sink Sink) error {
	tr := newTranslator(threadID, sink)
	if err := tr.emit(Event{Type: TypeRunStarted, Role: "assistant"}); err != nil {
		return err
	}
	if err := tr.emitTextDelta(notice); err != nil {
		return err
	}
	if err := tr.closeOpenText(); err != nil {
		return err
	}
	return tr.emit(Event{
		Type:      TypeRunFinished,
		MessageID: tr.messageID,
		Role:      "assistant",
		RawEvent:  map[string]any{"message_id": tr.messageID},
	})
}

type translator struct {
	threadID     string
	runID        string
	messageID    string
	offset       int
	textOpen     bool
	sawPartial   bool
	toolStarts   map[string]time.Time
	toolNames    map[string]string
	emittedCalls map[string]bool
	sink         Sink
}

func newTranslator(threadID string, sink Sink) *translator {
	if strings.TrimSpace(threadID) == "" {
		threadID = uuid.NewString()
	}
	return &translator{
		threadID:     threadID,
		runID:        "run-" + uuid.NewString(),
		messageID:    "msg-" + uuid.NewString(),
		toolStarts:   make(map[string]time.Time),
		toolNames:    make(map[string]string),
		emittedCalls: make(map[string]bool),
		sink:         sink,
	}
}

func (t *translator) handleADKEvent(ev *session.Event) error {
	if err := t.handleFunctionCalls(ev); err != nil {
		return err
	}
	if err := t.handleFunctionResponses(ev); err != nil {
		return err
	}
	return t.handleTextParts(ev)
}

func (t *translator) handleFunctionCalls(ev *session.Event) error {
	for fc := range ev.FunctionCalls() {
		if fc == nil {
			continue
		}
		if err := t.emitSingleFunctionCall(fc); err != nil {
			return err
		}
	}
	return nil
}

func (t *translator) emitSingleFunctionCall(fc *genai.FunctionCall) error {
	callID := strings.TrimSpace(fc.ID)
	if callID == "" {
		callID = "call-" + uuid.NewString()
	}
	if t.emittedCalls[callID] {
		return nil
	}
	t.emittedCalls[callID] = true
	if err := t.closeOpenText(); err != nil {
		return err
	}

	t.toolStarts[callID] = time.Now()
	t.toolNames[callID] = fc.Name

	if err := t.emit(Event{
		Type:            TypeToolCallStart,
		ToolCallID:      callID,
		ToolCallName:    fc.Name,
		ParentMessageID: t.messageID,
		Role:            "assistant",
	}); err != nil {
		return err
	}

	argsJSON := marshalCompactArgs(fc.Args)
	if argsJSON != "" {
		if err := t.emit(Event{
			Type:         TypeToolCallArgs,
			ToolCallID:   callID,
			ToolCallName: fc.Name,
			Delta:        argsJSON,
		}); err != nil {
			return err
		}
	}
	return nil
}

func (t *translator) handleFunctionResponses(ev *session.Event) error {
	for fr := range ev.FunctionResponses() {
		if fr == nil {
			continue
		}
		if err := t.emitSingleFunctionResponse(fr); err != nil {
			return err
		}
	}
	return nil
}

func (t *translator) emitSingleFunctionResponse(fr *genai.FunctionResponse) error {
	callID := resolveResponseCallID(fr, t.toolNames)
	toolName := fr.Name
	if toolName == "" {
		toolName = t.toolNames[callID]
	}

	var durationMs int64
	if started, ok := t.toolStarts[callID]; ok {
		durationMs = max(1, time.Since(started).Milliseconds())
		delete(t.toolStarts, callID)
	}

	output, isErr := extractToolOutput(fr.Response)
	if err := t.emit(Event{
		Type:         TypeToolCallResult,
		ToolCallID:   callID,
		ToolCallName: toolName,
		Content:      output,
		DurationMs:   durationMs,
		IsError:      isErr,
		Role:         "tool",
	}); err != nil {
		return err
	}
	return t.emit(Event{
		Type:         TypeToolCallEnd,
		ToolCallID:   callID,
		ToolCallName: toolName,
	})
}

func (t *translator) handleTextParts(ev *session.Event) error {
	if ev.Author == "user" || ev.Content == nil {
		return nil
	}
	text := extractNonThoughtText(ev.Content)
	if text == "" {
		if !ev.Partial {
			t.sawPartial = false
		}
		return nil
	}
	if ev.Partial {
		t.sawPartial = true
		return t.emitTextDelta(text)
	}
	if t.sawPartial {
		// Streaming mode already delivered incremental partial chunks for this turn.
		t.sawPartial = false
		return nil
	}
	return t.emitTextDelta(text)
}

func (t *translator) emitTextDelta(delta string) error {
	if delta == "" {
		return nil
	}
	if !t.textOpen {
		t.textOpen = true
		if err := t.emit(Event{
			Type:      TypeTextMessageStart,
			MessageID: t.messageID,
			Role:      "assistant",
		}); err != nil {
			return err
		}
	}
	return t.emit(Event{
		Type:      TypeTextMessageContent,
		MessageID: t.messageID,
		Role:      "assistant",
		Delta:     delta,
	})
}

func (t *translator) closeOpenText() error {
	if !t.textOpen {
		return nil
	}
	t.textOpen = false
	return t.emit(Event{
		Type:      TypeTextMessageEnd,
		MessageID: t.messageID,
		Role:      "assistant",
	})
}

func (t *translator) emit(ev Event) error {
	t.offset++
	ev.Offset = t.offset
	ev.Timestamp = time.Now().UnixMilli()
	ev.ThreadID = t.threadID
	ev.RunID = t.runID
	return t.sink(ev)
}

func marshalCompactArgs(args map[string]any) string {
	if len(args) == 0 {
		return "{}"
	}
	raw, err := json.Marshal(args)
	if err != nil {
		return "{}"
	}
	return string(raw)
}

func resolveResponseCallID(fr *genai.FunctionResponse, names map[string]string) string {
	if id := strings.TrimSpace(fr.ID); id != "" {
		return id
	}
	for id, name := range names {
		if name == fr.Name {
			return id
		}
	}
	return "call-" + uuid.NewString()
}

func extractNonThoughtText(content *genai.Content) string {
	var sb strings.Builder
	for _, p := range content.Parts {
		if p == nil || p.Thought || p.Text == "" {
			continue
		}
		sb.WriteString(p.Text)
	}
	return sb.String()
}

func extractToolOutput(resp map[string]any) (string, bool) {
	if len(resp) == 0 {
		return "", false
	}
	isErr, _ := resp["isError"].(bool)
	if errMsg := nonEmptyString(resp["error"]); errMsg != "" {
		return errMsg, true
	}
	if text, ok := extractPrimaryResultText(resp); ok {
		return text, isErr || looksLikeErrorCard(text)
	}
	raw, err := json.MarshalIndent(resp, "", "  ")
	if err != nil {
		return fmt.Sprintf("%v", resp), isErr
	}
	return string(raw), isErr
}

func extractPrimaryResultText(resp map[string]any) (string, bool) {
	if text, ok := extractMCPContentText(resp["content"]); ok {
		return text, true
	}
	for _, key := range []string{"output", "result"} {
		if val := nonEmptyString(resp[key]); val != "" {
			return val, true
		}
	}
	return "", false
}

func nonEmptyString(v any) string {
	s, _ := v.(string)
	return strings.TrimSpace(s)
}

func extractMCPContentText(v any) (string, bool) {
	if s, ok := v.(string); ok && s != "" {
		return s, true
	}
	items, ok := v.([]any)
	if !ok {
		return "", false
	}
	var parts []string
	for _, item := range items {
		m, ok := item.(map[string]any)
		if !ok {
			continue
		}
		if txt, ok := m["text"].(string); ok && txt != "" {
			parts = append(parts, txt)
		}
	}
	if len(parts) == 0 {
		return "", false
	}
	return strings.Join(parts, "\n"), true
}

func looksLikeErrorCard(text string) bool {
	return strings.Contains(text, "### ❌ [ERROR]") || strings.Contains(text, "### 🚫 [REJECTED]")
}
