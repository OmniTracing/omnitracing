package agui_test

import (
	"iter"
	"strings"
	"testing"

	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"google.golang.org/adk/v2/model"
	"google.golang.org/adk/v2/session"
	"google.golang.org/genai"
)

func TestStreamRunEmitsToolCallsAndDeduplicatedStreamingText(t *testing.T) {
	seq := fakeADKSequence()
	var events []agui.Event

	err := agui.StreamRun("thread-1", seq, func(ev agui.Event) error {
		events = append(events, ev)
		return nil
	})
	if err != nil {
		t.Fatalf("StreamRun failed: %v", err)
	}

	var types []string
	var text strings.Builder
	for _, ev := range events {
		types = append(types, ev.Type)
		if ev.Type == agui.TypeTextMessageContent {
			text.WriteString(ev.Delta)
		}
	}

	wantOrder := []string{
		agui.TypeRunStarted,
		agui.TypeToolCallStart,
		agui.TypeToolCallArgs,
		agui.TypeToolCallResult,
		agui.TypeToolCallEnd,
		agui.TypeTextMessageStart,
		agui.TypeTextMessageContent,
		agui.TypeTextMessageContent,
		agui.TypeTextMessageEnd,
		agui.TypeRunFinished,
	}
	if strings.Join(types, ",") != strings.Join(wantOrder, ",") {
		t.Fatalf("unexpected event sequence:\ngot:  %v\nwant: %v", types, wantOrder)
	}
	if text.String() != "根因是连接池耗尽。" {
		t.Fatalf("expected deduplicated streamed text, got %q", text.String())
	}
}

func fakeADKSequence() iter.Seq2[*session.Event, error] {
	callPart := &genai.Part{
		FunctionCall: &genai.FunctionCall{
			ID:   "call-1",
			Name: "query_metric_series",
			Args: map[string]any{"serviceName": "ad", "metricGroupKey": "apm_http_server", "metricName": "HTTP错误率"},
		},
	}
	respPart := &genai.Part{
		FunctionResponse: &genai.FunctionResponse{
			ID:   "call-1",
			Name: "query_metric_series",
			Response: map[string]any{
				"content": []any{map[string]any{"type": "text", "text": "### ✅ HTTP错误率 max=42%"}},
			},
		},
	}

	items := []*session.Event{
		{Author: "davis", LLMResponse: model.LLMResponse{Content: &genai.Content{Role: genai.RoleModel, Parts: []*genai.Part{callPart}}}},
		{Author: "davis", LLMResponse: model.LLMResponse{Content: &genai.Content{Role: genai.RoleUser, Parts: []*genai.Part{respPart}}}},
		{Author: "davis", LLMResponse: model.LLMResponse{Partial: true, Content: genai.NewContentFromText("根因是", genai.RoleModel)}},
		{Author: "davis", LLMResponse: model.LLMResponse{Partial: true, Content: genai.NewContentFromText("连接池耗尽。", genai.RoleModel)}},
		{Author: "davis", LLMResponse: model.LLMResponse{Partial: false, TurnComplete: true, Content: genai.NewContentFromText("根因是连接池耗尽。", genai.RoleModel)}},
	}

	return func(yield func(*session.Event, error) bool) {
		for _, item := range items {
			if !yield(item, nil) {
				return
			}
		}
	}
}
