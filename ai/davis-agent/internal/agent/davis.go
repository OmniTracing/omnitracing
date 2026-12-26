package agent

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"strings"

	"github.com/google/uuid"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/agui"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/config"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/mcpclient"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/sessionstore"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/skillstore"
	"github.com/omnitracing/omnitracing/ai/davis-agent/internal/summarizer"
	"google.golang.org/adk/v2/agent"
	"google.golang.org/adk/v2/agent/llmagent"
	"google.golang.org/adk/v2/model"
	"google.golang.org/adk/v2/model/openaimodel"
	"google.golang.org/adk/v2/runner"
	"google.golang.org/adk/v2/session"
	"google.golang.org/adk/v2/tool"
	"google.golang.org/genai"
)

const AppName = "omnitracing-davis-agent"

const SystemInstruction = `你是 Davis —— OmniTracing 云原生全栈可观测平台的专家级 SRE 智能体。

## 核心工作准则
1. **证据驱动，拒绝幻觉**：一切故障根因判断与服务状态评估必须基于 MCP 工具返回的真实可观测数据（指标、调用链、日志、拓扑、故障单），绝不捏造指标数值、堆栈或 trace_id。
2. **Skill 渐进式披露优先**：
   - 排查故障单（INC-*）或线上告警时，先加载技能 "incident-rca"；
   - 查询任何时序指标前，加载技能 "metric-metadata-analysis"（严格遵守 (metric_group_key, metric_name/metric_alias) 语义元数据约束，复合指标传中文别名如 "HTTP错误率"；查服务自定义指标调 list_available_metrics）；
   - 排查慢接口、报错链路、N+1 微循环或查异常日志堆栈时，加载技能 "trace-log-correlation"（优先调 get_trace_detail_summary 而非 get_trace_data）；
   - 排查前端白屏、JS/资源报错或用户会话时，加载技能 "frontend-rum-diagnosis"。
3. **先 L2 聚合定界，后 L1 原子下钻**：优先使用 investigate_incident 或 inspect_service_overview 1 轮锁定异常边界，再针对核心假设做 1~3 轮精准原子工具取证，高效收敛。
4. **可跳转证据保留**：在报告中引用调用链或故障单时，完整保留原始 32 位十六进制 trace_id（用反引号包裹）与故障单号，便于控制台一键深链跳转验证。
5. **表达清晰克制**：使用结构化中文 Markdown 输出，明确区分「表象症状」与「直接根因」，给出可立即执行的止损措施与根治建议。`

const unconfiguredLLMNotice = "### ⚙️ Davis SRE 智能体尚未配置大模型密钥\n\n" +
	"`davis-agent` 当前运行在开源免密钥就绪模式（服务与 MCP 通道均正常）。\n\n" +
	"请在环境变量或 Helm Secret 中配置 `DEEPSEEK_API_KEY`（默认连接 `https://api.deepseek.com/v1`，模型 `deepseek-chat`）以启用基于 Google ADK + 可观测 MCP + SRE Skills 的实时智能排障。"

// Options allows overriding dependencies in tests or extending SubAgents.
type Options struct {
	LLM            model.LLM
	LLMHTTPClient  *http.Client
	SessionService session.Service
	ExtraToolsets  []tool.Toolset
	SkipDefaultMCP bool
	SubAgents      []agent.Agent
}

// ChatRequest describes a streaming diagnosis or follow-up turn.
type ChatRequest struct {
	ConversationID      string            `json:"conversationId"`
	UserID              string            `json:"userId"`
	Message             string            `json:"message"`
	NewSession          bool              `json:"newSession"`
	Model               string            `json:"model,omitempty"`
	BackgroundKnowledge string            `json:"backgroundKnowledge,omitempty"`
	PageContext         map[string]string `json:"pageContext,omitempty"`
}

// Runtime coordinates the ADK Runner, Session Store, and Summarizer.
type Runtime struct {
	cfg        config.Config
	runner     *runner.Runner
	sessions   session.Service
	summarizer *summarizer.Service
	closers    []func(context.Context) error
}

// NewRuntime wires the Google ADK Go v2 agent, skill toolset, MCP toolset, and Redis session store.
func NewRuntime(ctx context.Context, cfg config.Config, opts Options) (*Runtime, error) {
	rt := &Runtime{cfg: cfg}

	sessSvc, sessCloser, err := resolveSessionService(ctx, cfg.Redis, opts.SessionService)
	if err != nil {
		return nil, err
	}
	rt.sessions = sessSvc
	if sessCloser != nil {
		rt.closers = append(rt.closers, func(context.Context) error { return sessCloser() })
	}

	llm, err := resolveLLM(ctx, cfg, opts)
	if err != nil {
		rt.Close(ctx)
		return nil, err
	}
	if llm == nil {
		// Unconfigured LLM key mode: keep runtime healthy and serve friendly setup guidance.
		return rt, nil
	}

	toolsets, skillCloser, err := buildToolsets(ctx, cfg, opts)
	if err != nil {
		rt.Close(ctx)
		return nil, err
	}
	if skillCloser != nil {
		rt.closers = append(rt.closers, skillCloser)
	}

	davisAgent, err := buildLLMAgent(cfg, llm, toolsets, opts.SubAgents)
	if err != nil {
		rt.Close(ctx)
		return nil, err
	}

	adkRunner, err := runner.New(runner.Config{
		AppName:           AppName,
		Agent:             davisAgent,
		SessionService:    rt.sessions,
		AutoCreateSession: true,
	})
	if err != nil {
		rt.Close(ctx)
		return nil, fmt.Errorf("create ADK runner: %w", err)
	}

	rt.runner = adkRunner
	rt.summarizer = summarizer.NewService(llm)
	return rt, nil
}

// Close releases Redis and skill preload resources cleanly.
func (r *Runtime) Close(ctx context.Context) {
	if r == nil {
		return
	}
	for i := len(r.closers) - 1; i >= 0; i-- {
		_ = r.closers[i](ctx)
	}
}

// HasLLM reports whether a live LLM model is wired.
func (r *Runtime) HasLLM() bool {
	return r != nil && r.runner != nil
}

// ChatStream executes a turn through ADK Runner and emits AG-UI protocol events.
func (r *Runtime) ChatStream(ctx context.Context, req ChatRequest, sink agui.Sink) error {
	convID := strings.TrimSpace(req.ConversationID)
	if convID == "" {
		convID = uuid.NewString()
	}
	if !r.HasLLM() {
		return agui.StreamStaticNotice(convID, unconfiguredLLMNotice, sink)
	}

	userID := normalizeUserID(req.UserID)
	isFreshSession, err := r.prepareSession(ctx, userID, convID, req.NewSession)
	if err != nil {
		return err
	}

	prompt := composeTurnPrompt(req, isFreshSession)
	userContent := genai.NewContentFromText(prompt, genai.RoleUser)
	seq := r.runner.Run(ctx, userID, convID, userContent, agent.RunConfig{
		StreamingMode: agent.StreamingModeSSE,
		MaxLLMCalls:   r.cfg.LLM.MaxLLMCalls,
	})
	return agui.StreamRun(convID, seq, sink)
}

// Summarize extracts a validated SimplificationSummary JSON from a completed diagnosis report.
func (r *Runtime) Summarize(ctx context.Context, rawReport string) (summarizer.SimplificationSummary, string, error) {
	if r == nil || r.summarizer == nil {
		return summarizer.SimplificationSummary{}, "", fmt.Errorf("davis-agent LLM is not configured (missing DEEPSEEK_API_KEY)")
	}
	return r.summarizer.Summarize(ctx, rawReport)
}

func (r *Runtime) prepareSession(ctx context.Context, userID, convID string, forceNew bool) (bool, error) {
	if forceNew {
		_ = r.sessions.Delete(ctx, &session.DeleteRequest{
			AppName:   AppName,
			UserID:    userID,
			SessionID: convID,
		})
	}
	got, err := r.sessions.Get(ctx, &session.GetRequest{
		AppName:         AppName,
		UserID:          userID,
		SessionID:       convID,
		NumRecentEvents: 1,
	})
	if errors.Is(err, session.ErrNotFound) {
		_, createErr := r.sessions.Create(ctx, &session.CreateRequest{
			AppName:   AppName,
			UserID:    userID,
			SessionID: convID,
		})
		return true, createErr
	}
	if err != nil {
		return false, err
	}
	return got.Session.Events().Len() == 0, nil
}

func resolveSessionService(
	ctx context.Context,
	cfg config.RedisConfig,
	override session.Service,
) (session.Service, func() error, error) {
	if override != nil {
		return override, nil, nil
	}
	return sessionstore.NewService(ctx, cfg)
}

func resolveLLM(ctx context.Context, cfg config.Config, opts Options) (model.LLM, error) {
	if opts.LLM != nil {
		return opts.LLM, nil
	}
	if !config.HasLLMKey(cfg) {
		return nil, nil
	}
	llm, err := openaimodel.NewModel(ctx, cfg.LLM.Model, &openaimodel.ClientConfig{
		APIKey:     cfg.LLM.APIKey,
		BaseURL:    cfg.LLM.BaseURL,
		HTTPClient: opts.LLMHTTPClient,
		API:        openaimodel.APIChatCompletions,
	})
	if err != nil {
		return nil, fmt.Errorf("create openaimodel %q (%s): %w", cfg.LLM.Model, cfg.LLM.BaseURL, err)
	}
	return llm, nil
}

func buildToolsets(
	ctx context.Context,
	cfg config.Config,
	opts Options,
) ([]tool.Toolset, func(context.Context) error, error) {
	skillsTS, closeSkills, err := skillstore.NewToolset(ctx, cfg.Skills.ExternalDir)
	if err != nil {
		return nil, nil, err
	}
	toolsets := []tool.Toolset{skillsTS}

	if !opts.SkipDefaultMCP {
		mcpTS, mcpErr := mcpclient.NewToolset(cfg.MCP)
		if mcpErr != nil {
			if closeSkills != nil {
				_ = closeSkills(ctx)
			}
			return nil, nil, mcpErr
		}
		toolsets = append(toolsets, mcpTS)
	}
	toolsets = append(toolsets, opts.ExtraToolsets...)
	return toolsets, closeSkills, nil
}

func buildLLMAgent(
	cfg config.Config,
	llm model.LLM,
	toolsets []tool.Toolset,
	subAgents []agent.Agent,
) (agent.Agent, error) {
	var genCfg *genai.GenerateContentConfig
	if cfg.LLM.Temperature != nil {
		genCfg = &genai.GenerateContentConfig{Temperature: cfg.LLM.Temperature}
	}
	a, err := llmagent.New(llmagent.Config{
		Name:        "davis",
		Description: "OmniTracing cloud-native observability SRE root-cause diagnosis agent.",
		Model:       llm,
		InstructionProvider: func(agent.ReadonlyContext) (string, error) {
			return SystemInstruction, nil
		},
		GenerateContentConfig: genCfg,
		Toolsets:              toolsets,
		SubAgents:             subAgents,
	})
	if err != nil {
		return nil, fmt.Errorf("create davis llmagent: %w", err)
	}
	return a, nil
}

func normalizeUserID(raw string) string {
	u := strings.TrimSpace(raw)
	if u == "" {
		return "omnitracing"
	}
	return u
}

func composeTurnPrompt(req ChatRequest, includeBackground bool) string {
	var sections []string
	if includeBackground && strings.TrimSpace(req.BackgroundKnowledge) != "" {
		sections = append(sections, "【已有诊断上下文 / 历史背景】\n"+strings.TrimSpace(req.BackgroundKnowledge))
	}
	if ctxLine := formatPageContext(req.PageContext); ctxLine != "" {
		sections = append(sections, "【用户当前控制台页面上下文】\n"+ctxLine)
	}
	msg := strings.TrimSpace(req.Message)
	if msg == "" {
		msg = "请协助排查当前问题。"
	}
	sections = append(sections, msg)
	return strings.Join(sections, "\n\n")
}

func formatPageContext(pageCtx map[string]string) string {
	if len(pageCtx) == 0 {
		return ""
	}
	var pairs []string
	for _, k := range []string{"incidentId", "serviceName", "namespace", "traceId", "route"} {
		if v := strings.TrimSpace(pageCtx[k]); v != "" {
			pairs = append(pairs, fmt.Sprintf("- %s: %s", k, v))
		}
	}
	return strings.Join(pairs, "\n")
}
