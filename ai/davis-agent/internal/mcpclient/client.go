package mcpclient

import (
	"fmt"
	"net/http"
	"strings"

	"github.com/modelcontextprotocol/go-sdk/mcp"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"google.golang.org/adk/v2/tool"
	"google.golang.org/adk/v2/tool/mcptoolset"
)

// NewToolset connects an ADK MCP Toolset to OmniTracing data-api-server Streamable HTTP /mcp.
func NewToolset(cfg config.MCPConfig) (tool.Toolset, error) {
	endpoint := strings.TrimSpace(cfg.Endpoint)
	if endpoint == "" {
		return nil, fmt.Errorf("mcp endpoint must not be empty")
	}

	var rt http.RoundTripper = http.DefaultTransport
	if apiKey := strings.TrimSpace(cfg.APIKey); apiKey != "" {
		rt = &apiKeyRoundTripper{base: http.DefaultTransport, apiKey: apiKey}
	}

	httpClient := &http.Client{
		Transport: rt,
		Timeout:   config.MCPTimeout(cfg),
	}

	transport := &mcp.StreamableClientTransport{
		Endpoint:             endpoint,
		HTTPClient:           httpClient,
		DisableStandaloneSSE: cfg.DisableStandaloneSSE,
		MaxRetries:           3,
	}

	ts, err := mcptoolset.New(mcptoolset.Config{Transport: transport})
	if err != nil {
		return nil, fmt.Errorf("create MCP toolset for %q: %w", endpoint, err)
	}
	return ts, nil
}

type apiKeyRoundTripper struct {
	base   http.RoundTripper
	apiKey string
}

func (a *apiKeyRoundTripper) RoundTrip(req *http.Request) (*http.Response, error) {
	cloned := req.Clone(req.Context())
	if cloned.Header.Get("X-API-Key") == "" {
		cloned.Header.Set("X-API-Key", a.apiKey)
	}
	if cloned.Header.Get("Authorization") == "" {
		cloned.Header.Set("Authorization", "Bearer "+a.apiKey)
	}
	return a.base.RoundTrip(cloned)
}
