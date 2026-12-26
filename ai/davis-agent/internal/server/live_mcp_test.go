package server_test

import (
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"sync/atomic"
	"testing"

	"github.com/modelcontextprotocol/go-sdk/mcp"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agent"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/server"
)

type listMetricsInput struct {
	ServiceName string `json:"serviceName,omitempty"`
}

type queryMetricSeriesInput struct {
	ServiceName    string `json:"serviceName"`
	Namespace      string `json:"namespace"`
	MetricGroupKey string `json:"metricGroupKey"`
	MetricName     string `json:"metricName"`
	Duration       string `json:"duration,omitempty"`
}

// TestLiveClusterMCPAndSkillChain exercises the full ADK openaimodel + skilltoolset + mcptoolset
// pipeline. When DAVIS_LIVE_MCP_URL is set (e.g. http://localhost/mcp), it connects directly to
// the live Kubernetes data-api-server /mcp; otherwise it runs against an in-process MCP server.
func TestLiveClusterMCPAndSkillChain(t *testing.T) {
	mcpEndpoint := strings.TrimSpace(os.Getenv("DAVIS_LIVE_MCP_URL"))
	if mcpEndpoint == "" {
		localMCP := startMetricMetadataMCPServer(t)
		defer localMCP.Close()
		mcpEndpoint = localMCP.URL + "/mcp"
	}

	var turn atomic.Int32
	deepseekStub := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		step := turn.Add(1)
		w.Header().Set("Content-Type", "text/event-stream")
		writeScriptedDeepSeekSSE(w, step)
	}))
	defer deepseekStub.Close()

	cfg := config.Default()
	cfg.LLM.BaseURL = deepseekStub.URL + "/v1"
	cfg.LLM.APIKey = "test-live-mcp-key"
	cfg.LLM.Model = "deepseek-chat"
	cfg.MCP.Endpoint = mcpEndpoint
	cfg.MCP.DisableStandaloneSSE = true

	rt, err := agent.NewRuntime(context.Background(), cfg, agent.Options{
		LLMHTTPClient: deepseekStub.Client(),
	})
	if err != nil {
		t.Fatalf("NewRuntime failed: %v", err)
	}
	defer rt.Close(context.Background())

	srv := httptest.NewServer(server.NewHandler(rt))
	defer srv.Close()

	events := postChatAndReadSSE(t, srv.URL+"/api/v1/agui/chat", agent.ChatRequest{
		ConversationID: "live-cluster-verify-1",
		UserID:         "sre-tester",
		Message:        "请结合指标元数据能力查询系统可用指标组并巡检 observe-data-server 服务",
		NewSession:     true,
	})

	verifyLiveToolResults(t, events)
}

func startMetricMetadataMCPServer(t *testing.T) *httptest.Server {
	t.Helper()
	srv := mcp.NewServer(&mcp.Implementation{Name: "omnitracing-metric-mcp-test", Version: "1.0.0"}, nil)
	mcp.AddTool(srv, &mcp.Tool{Name: "list_available_metrics", Description: "List metric groups"},
		func(_ context.Context, _ *mcp.CallToolRequest, _ listMetricsInput) (*mcp.CallToolResult, any, error) {
			return &mcp.CallToolResult{
				Content: []mcp.Content{&mcp.TextContent{Text: "### 系统指标组\n- `apm_http_server`: HTTP请求QPS, HTTP错误率\n- `apm_jvm`: JVM内存使用量"}},
			}, nil, nil
		})
	mcp.AddTool(srv, &mcp.Tool{Name: "query_metric_series", Description: "Query metric series"},
		func(_ context.Context, _ *mcp.CallToolRequest, in queryMetricSeriesInput) (*mcp.CallToolResult, any, error) {
			msg := "### ✅ 指标时序 (" + in.ServiceName + " / " + in.MetricGroupKey + " / " + in.MetricName + ") avg=128MB"
			return &mcp.CallToolResult{
				Content: []mcp.Content{&mcp.TextContent{Text: msg}},
			}, nil, nil
		})
	handler := mcp.NewStreamableHTTPHandler(func(*http.Request) *mcp.Server { return srv }, &mcp.StreamableHTTPOptions{Stateless: true})
	mux := http.NewServeMux()
	mux.Handle("/mcp", handler)
	return httptest.NewServer(mux)
}

func writeScriptedDeepSeekSSE(w http.ResponseWriter, step int32) {
	switch step {
	case 1:
		writeToolCallChunk(w, "call_live_1", "load_skill", `{"name":"metric-metadata-analysis"}`)
	case 2:
		writeToolCallChunk(w, "call_live_2", "list_available_metrics", `{"serviceName":"observe-data-server"}`)
	case 3:
		writeToolCallChunk(w, "call_live_3", "query_metric_series", `{"serviceName":"observe-data-server","namespace":"demo","metricGroupKey":"apm_jvm","metricName":"JVM内存使用量","duration":"30m"}`)
	default:
		chunk := map[string]any{
			"id":     "chatcmpl-final",
			"object": "chat.completion.chunk",
			"choices": []map[string]any{{
				"index":         0,
				"delta":         map[string]any{"role": "assistant", "content": "已完成真实集群 MCP 指标元数据发现与 JVM 时序查询验证。"},
				"finish_reason": "stop",
			}},
		}
		raw, _ := json.Marshal(chunk)
		_, _ = w.Write([]byte("data: " + string(raw) + "\n\n"))
		_, _ = w.Write([]byte("data: [DONE]\n\n"))
	}
}

func writeToolCallChunk(w http.ResponseWriter, callID, fnName, argsJSON string) {
	chunk := map[string]any{
		"id":     "chatcmpl-" + callID,
		"object": "chat.completion.chunk",
		"choices": []map[string]any{{
			"index": 0,
			"delta": map[string]any{
				"role": "assistant",
				"tool_calls": []map[string]any{{
					"index": 0,
					"id":    callID,
					"type":  "function",
					"function": map[string]any{
						"name":      fnName,
						"arguments": argsJSON,
					},
				}},
			},
			"finish_reason": "tool_calls",
		}},
	}
	raw, _ := json.Marshal(chunk)
	_, _ = w.Write([]byte("data: " + string(raw) + "\n\n"))
	_, _ = w.Write([]byte("data: [DONE]\n\n"))
}

func verifyLiveToolResults(t *testing.T, events []agui.Event) {
	t.Helper()
	results := make(map[string]string)
	for _, ev := range events {
		if ev.Type == agui.TypeToolCallResult {
			results[ev.ToolCallName] = ev.Content
			t.Logf("LIVE TOOL RESULT [%s] (%dms): %.180s", ev.ToolCallName, ev.DurationMs, strings.ReplaceAll(ev.Content, "\n", " "))
		}
	}
	for _, required := range []string{"load_skill", "list_available_metrics", "query_metric_series"} {
		out, ok := results[required]
		if !ok || strings.TrimSpace(out) == "" {
			t.Fatalf("missing live tool result for %q; got keys=%v", required, results)
		}
	}
	if !strings.Contains(results["list_available_metrics"], "apm_http_server") {
		t.Fatalf("expected list_available_metrics to include built-in SYSTEM group apm_http_server, got:\n%s", results["list_available_metrics"])
	}
}
