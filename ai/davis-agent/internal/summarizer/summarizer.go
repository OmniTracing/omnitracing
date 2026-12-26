package summarizer

import (
	"context"
	"encoding/json"
	"fmt"
	"strings"

	"google.golang.org/adk/v2/model"
	"google.golang.org/genai"
)

// SimplificationSummary aligns strictly with AlertHub AnalysisSummaryVO.SimplificationSummary
// and web/console ISimplificationSummary.
type SimplificationSummary struct {
	Confidence      string   `json:"confidence"`
	AlertDigest     string   `json:"alertDigest"`
	DirectCause     string   `json:"directCause"`
	KeyEvidence     []string `json:"keyEvidence"`
	Recommendations []string `json:"recommendations"`
}

const summarizeSystemPrompt = `你是 OmniTracing 的 SRE 诊断报告结构化提炼引擎。
请将输入的完整故障诊断 Markdown 报告提炼为严格的 JSON 对象，不得输出任何额外解释或 Markdown 代码块包裹。

JSON Schema 字段定义如下：
{
  "confidence": "HIGH" | "MEDIUM" | "LOW",
  "alertDigest": "一句话概括受影响服务、时间与核心异常现象（不超过80字）",
  "directCause": "最核心的直接故障根因结论（不超过140字）",
  "keyEvidence": ["按证据优先级提炼 2~5 条包含具体指标数值、异常堆栈或 32 位 trace_id 的关键证据"],
  "recommendations": ["提炼 2~4 条可立即执行的止损或修复建议"]
}`

// Service extracts validated SimplificationSummary JSON from a raw diagnosis report.
type Service struct {
	llm model.LLM
}

func NewService(llm model.LLM) *Service {
	return &Service{llm: llm}
}

// Summarize invokes the configured LLM in non-streaming mode and returns both the
// parsed struct and canonical compact JSON string.
func (s *Service) Summarize(ctx context.Context, rawReport string) (SimplificationSummary, string, error) {
	trimmed := strings.TrimSpace(rawReport)
	if trimmed == "" {
		return SimplificationSummary{}, "", fmt.Errorf("rawReport is required")
	}
	if s == nil || s.llm == nil {
		return SimplificationSummary{}, "", fmt.Errorf("summarizer LLM is not configured")
	}

	temp := float32(0.1)
	req := &model.LLMRequest{
		Contents: []*genai.Content{
			genai.NewContentFromText("待提炼的原始诊断报告：\n\n"+trimmed, genai.RoleUser),
		},
		Config: &genai.GenerateContentConfig{
			SystemInstruction: genai.NewContentFromText(summarizeSystemPrompt, genai.RoleUser),
			Temperature:       &temp,
		},
	}

	rawOutput, err := collectLLMText(ctx, s.llm, req)
	if err != nil {
		return SimplificationSummary{}, "", err
	}
	return ParseAndValidate(rawOutput)
}

func collectLLMText(ctx context.Context, llm model.LLM, req *model.LLMRequest) (string, error) {
	var sb strings.Builder
	for resp, err := range llm.GenerateContent(ctx, req, false) {
		if err != nil {
			return "", fmt.Errorf("summarize generate content: %w", err)
		}
		if resp == nil || resp.Content == nil {
			continue
		}
		for _, part := range resp.Content.Parts {
			if part != nil && !part.Thought && part.Text != "" {
				sb.WriteString(part.Text)
			}
		}
	}
	return sb.String(), nil
}

// ParseAndValidate cleans optional code fences, parses JSON, normalizes confidence,
// and ensures non-empty actionable fields.
func ParseAndValidate(raw string) (SimplificationSummary, string, error) {
	cleaned := extractJSONObject(raw)
	if cleaned == "" {
		return SimplificationSummary{}, "", fmt.Errorf("summarizer returned empty JSON")
	}

	var out SimplificationSummary
	if err := json.Unmarshal([]byte(cleaned), &out); err != nil {
		return SimplificationSummary{}, "", fmt.Errorf("invalid summary json: %w", err)
	}

	out.Confidence = normalizeConfidence(out.Confidence)
	out.AlertDigest = strings.TrimSpace(out.AlertDigest)
	out.DirectCause = strings.TrimSpace(out.DirectCause)
	out.KeyEvidence = cleanStringList(out.KeyEvidence)
	out.Recommendations = cleanStringList(out.Recommendations)

	if out.DirectCause == "" && out.AlertDigest == "" {
		return SimplificationSummary{}, "", fmt.Errorf("summary missing both directCause and alertDigest")
	}

	canonical, err := json.Marshal(out)
	if err != nil {
		return SimplificationSummary{}, "", fmt.Errorf("marshal canonical summary: %w", err)
	}
	return out, string(canonical), nil
}

func extractJSONObject(raw string) string {
	s := strings.TrimSpace(raw)
	s = strings.TrimPrefix(s, "```json")
	s = strings.TrimPrefix(s, "```JSON")
	s = strings.TrimPrefix(s, "```")
	s = strings.TrimSuffix(s, "```")
	s = strings.TrimSpace(s)

	start := strings.IndexByte(s, '{')
	end := strings.LastIndexByte(s, '}')
	if start >= 0 && end > start {
		return s[start : end+1]
	}
	return s
}

func normalizeConfidence(raw string) string {
	v := strings.ToUpper(strings.TrimSpace(raw))
	switch v {
	case "HIGH", "高":
		return "HIGH"
	case "LOW", "低":
		return "LOW"
	case "MEDIUM", "MID", "中":
		return "MEDIUM"
	default:
		return "MEDIUM"
	}
}

func cleanStringList(items []string) []string {
	out := make([]string, 0, len(items))
	for _, item := range items {
		t := strings.TrimSpace(item)
		if t != "" {
			out = append(out, t)
		}
	}
	return out
}
