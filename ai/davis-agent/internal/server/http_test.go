package server_test

import (
	"bufio"
	"bytes"
	"context"
	"encoding/json"
	"iter"
	"net/http"
	"net/http/httptest"
	"strings"
	"sync/atomic"
	"testing"

	"github.com/modelcontextprotocol/go-sdk/mcp"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agent"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/server"
	"google.golang.org/adk/v2/model"
	"google.golang.org/genai"
)

type incidentInput struct {
	IncidentID string `json:"incidentId"`
}

func TestServerEndToEndWithMCPAndSkills(t *testing.T) {
	mcpSrv := startFakeMCPServer(t)
	defer mcpSrv.Close()

	cfg := config.Default()
	cfg.MCP.Endpoint = mcpSrv.URL + "/mcp"
	cfg.MCP.DisableStandaloneSSE = true

	fakeLLM := &scriptedLLM{}
	rt, err := agent.NewRuntime(context.Background(), cfg, agent.Options{LLM: fakeLLM})
	if err != nil {
		t.Fatalf("NewRuntime failed: %v", err)
	}
	defer rt.Close(context.Background())

	httpSrv := httptest.NewServer(server.NewHandler(rt))
	defer httpSrv.Close()

	events := postChatAndReadSSE(t, httpSrv.URL+"/api/v1/agui/chat", agent.ChatRequest{
		ConversationID: "conv-e2e-1",
		UserID:         "sre-user",
		Message:        "请排查故障 INC-20261226-01",
		NewSession:     true,
	})

	assertContainsToolAndText(t, events)
	assertSummarizeEndpoint(t, httpSrv.URL+"/api/v1/workflows/summarize")
}

func TestServerGracefulNoticeWithoutAPIKey(t *testing.T) {
	cfg := config.Default()
	cfg.LLM.APIKey = ""

	rt, err := agent.NewRuntime(context.Background(), cfg, agent.Options{SkipDefaultMCP: true})
	if err != nil {
		t.Fatalf("NewRuntime failed: %v", err)
	}
	defer rt.Close(context.Background())

	httpSrv := httptest.NewServer(server.NewHandler(rt))
	defer httpSrv.Close()

	events := postChatAndReadSSE(t, httpSrv.URL+"/api/v1/agui/chat", agent.ChatRequest{
		ConversationID: "conv-no-key",
		Message:        "你好",
	})
	var text strings.Builder
	for _, ev := range events {
		if ev.Type == agui.TypeTextMessageContent {
			text.WriteString(ev.Delta)
		}
	}
	if !strings.Contains(text.String(), "DEEPSEEK_API_KEY") {
		t.Fatalf("expected setup guidance mentioning DEEPSEEK_API_KEY, got %q", text.String())
	}
}

func TestOpenAIModelChatCompletionsWireIntegration(t *testing.T) {
	deepseekMock := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/v1/chat/completions" {
			http.NotFound(w, r)
			return
		}
		w.Header().Set("Content-Type", "text/event-stream")
		_, _ = w.Write([]byte("data: {\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"choices\":[{\"index\":0,\"delta\":{\"role\":\"assistant\",\"content\":\"DeepSeek ADK 连通正常\"},\"finish_reason\":null}]}\n\n"))
		_, _ = w.Write([]byte("data: {\"id\":\"chatcmpl-1\",\"object\":\"chat.completion.chunk\",\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}\n\n"))
		_, _ = w.Write([]byte("data: [DONE]\n\n"))
	}))
	defer deepseekMock.Close()

	cfg := config.Default()
	cfg.LLM.BaseURL = deepseekMock.URL + "/v1"
	cfg.LLM.APIKey = "test-deepseek-key"
	cfg.LLM.Model = "deepseek-chat"

	rt, err := agent.NewRuntime(context.Background(), cfg, agent.Options{
		LLMHTTPClient:  deepseekMock.Client(),
		SkipDefaultMCP: true,
	})
	if err != nil {
		t.Fatalf("NewRuntime with openaimodel failed: %v", err)
	}
	defer rt.Close(context.Background())

	var got strings.Builder
	err = rt.ChatStream(context.Background(), agent.ChatRequest{
		ConversationID: "conv-openai-wire",
		Message:        "ping",
	}, func(ev agui.Event) error {
		if ev.Type == agui.TypeTextMessageContent {
			got.WriteString(ev.Delta)
		}
		return nil
	})
	if err != nil {
		t.Fatalf("ChatStream with openaimodel failed: %v", err)
	}
	if !strings.Contains(got.String(), "DeepSeek ADK 连通正常") {
		t.Fatalf("unexpected openaimodel reply: %q", got.String())
	}
}

func startFakeMCPServer(t *testing.T) *httptest.Server {
	t.Helper()
	srv := mcp.NewServer(&mcp.Implementation{Name: "omnitracing-query-mcp-test", Version: "1.0.0"}, nil)
	mcp.AddTool(srv, &mcp.Tool{
		Name:        "investigate_incident",
		Description: "Investigate incident by ID",
	}, func(_ context.Context, _ *mcp.CallToolRequest, in incidentInput) (*mcp.CallToolResult, any, error) {
		md := "### ✅ 故障定界简报 (" + in.IncidentID + ")\n- 受影响服务: `checkout-service`\n- 异常链路: `4bf92f3577b34da6a3ce929d0e0e4736`"
		return &mcp.CallToolResult{
			Content: []mcp.Content{&mcp.TextContent{Text: md}},
		}, nil, nil
	})

	handler := mcp.NewStreamableHTTPHandler(func(*http.Request) *mcp.Server {
		return srv
	}, &mcp.StreamableHTTPOptions{Stateless: true})

	mux := http.NewServeMux()
	mux.Handle("/mcp", handler)
	return httptest.NewServer(mux)
}

type scriptedLLM struct {
	step atomic.Int32
}

func (s *scriptedLLM) Name() string { return "deepseek-chat-test" }

func (s *scriptedLLM) Capabilities() model.Capabilities { return model.Capabilities{} }

func (s *scriptedLLM) GenerateContent(_ context.Context, req *model.LLMRequest, stream bool) iter.Seq2[*model.LLMResponse, error] {
	if isSummarizerPrompt(req) {
		jsonReply := `{"confidence":"HIGH","alertDigest":"checkout-service 支付超时","directCause":"下游库存 RPC 超时","keyEvidence":["trace 4bf92f3577b34da6a3ce929d0e0e4736"],"recommendations":["开启库存降级"]}`
		return singleLLMResp(genai.NewContentFromText(jsonReply, genai.RoleModel), false)
	}

	turn := s.step.Add(1)
	switch turn {
	case 1:
		// Step 1: Load built-in incident-rca skill via ADK skilltoolset!
		return singleLLMResp(&genai.Content{
			Role: genai.RoleModel,
			Parts: []*genai.Part{{
				FunctionCall: &genai.FunctionCall{
					ID:   "call-skill-1",
					Name: "load_skill",
					Args: map[string]any{"name": "incident-rca"},
				},
			}},
		}, false)
	case 2:
		// Step 2: Invoke MCP investigate_incident tool!
		return singleLLMResp(&genai.Content{
			Role: genai.RoleModel,
			Parts: []*genai.Part{{
				FunctionCall: &genai.FunctionCall{
					ID:   "call-mcp-1",
					Name: "investigate_incident",
					Args: map[string]any{"incidentId": "INC-20261226-01"},
				},
			}},
		}, false)
	default:
		text := "定位完成：`checkout-service` 故障根因为下游超时，关联链路 `4bf92f3577b34da6a3ce929d0e0e4736`。"
		return singleLLMResp(genai.NewContentFromText(text, genai.RoleModel), stream)
	}
}

func isSummarizerPrompt(req *model.LLMRequest) bool {
	if req == nil || len(req.Contents) == 0 || len(req.Contents[0].Parts) == 0 {
		return false
	}
	return strings.Contains(req.Contents[0].Parts[0].Text, "待提炼的原始诊断报告")
}

func singleLLMResp(c *genai.Content, stream bool) iter.Seq2[*model.LLMResponse, error] {
	return func(yield func(*model.LLMResponse, error) bool) {
		if stream && len(c.Parts) == 1 && c.Parts[0].Text != "" {
			if !yield(&model.LLMResponse{Partial: true, Content: c}, nil) {
				return
			}
		}
		yield(&model.LLMResponse{Partial: false, TurnComplete: true, Content: c}, nil)
	}
}

func postChatAndReadSSE(t *testing.T, url string, payload agent.ChatRequest) []agui.Event {
	t.Helper()
	raw, _ := json.Marshal(payload)
	resp, err := http.Post(url, "application/json", bytes.NewReader(raw))
	if err != nil {
		t.Fatalf("POST %s failed: %v", url, err)
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected HTTP 200, got %d", resp.StatusCode)
	}

	var events []agui.Event
	scanner := bufio.NewScanner(resp.Body)
	for scanner.Scan() {
		line := scanner.Text()
		if !strings.HasPrefix(line, "data: ") {
			continue
		}
		data := strings.TrimPrefix(line, "data: ")
		if data == "[DONE]" {
			break
		}
		var ev agui.Event
		if err := json.Unmarshal([]byte(data), &ev); err != nil {
			t.Fatalf("unmarshal SSE data %q: %v", data, err)
		}
		events = append(events, ev)
	}
	return events
}

func assertContainsToolAndText(t *testing.T, events []agui.Event) {
	t.Helper()
	var sawSkill, sawMCP bool
	var answer strings.Builder
	for _, ev := range events {
		if ev.Type == agui.TypeToolCallStart && ev.ToolCallName == "load_skill" {
			sawSkill = true
		}
		if ev.Type == agui.TypeToolCallStart && ev.ToolCallName == "investigate_incident" {
			sawMCP = true
		}
		if ev.Type == agui.TypeTextMessageContent {
			answer.WriteString(ev.Delta)
		}
	}
	if !sawSkill || !sawMCP {
		t.Fatalf("expected both load_skill and investigate_incident tool calls, sawSkill=%v sawMCP=%v", sawSkill, sawMCP)
	}
	if !strings.Contains(answer.String(), "checkout-service") {
		t.Fatalf("unexpected final markdown answer: %q", answer.String())
	}
}

func assertSummarizeEndpoint(t *testing.T, url string) {
	t.Helper()
	body := []byte(`{"rawReport":"### 诊断结论\ncheckout-service 故障","operator":"sre"}`)
	resp, err := http.Post(url, "application/json", bytes.NewReader(body))
	if err != nil {
		t.Fatalf("POST summarize failed: %v", err)
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		t.Fatalf("expected summarize HTTP 200, got %d", resp.StatusCode)
	}
	var parsed map[string]any
	if err := json.NewDecoder(resp.Body).Decode(&parsed); err != nil {
		t.Fatalf("decode summarize response: %v", err)
	}
	if parsed["status"] != "succeeded" {
		t.Fatalf("expected status=succeeded, got %v", parsed)
	}
}
