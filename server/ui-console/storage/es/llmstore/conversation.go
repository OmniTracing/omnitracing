package llmstore

import (
	"sort"
	"strconv"
	"strings"
	"unicode/utf8"

	"github.com/jaegertracing/jaeger/model"
)

// MaxContentBytes 单条消息内容的最大返回字节数，超出截断并标记。
const MaxContentBytes = 64 * 1024

const (
	RoleUser  = "user"
	RoleAgent = "agent"

	operationInvokeAgent = "invoke_agent"
	operationChat        = "chat"
)

type Message struct {
	Role      string `json:"role"`
	RoleName  string `json:"role_name"`
	Content   string `json:"content"`
	Truncated bool   `json:"truncated,omitempty"`
}

// ConversationTrace 会话 Trace 的展示视图。时间为微秒字符串，duration 为 Go duration 格式。
type ConversationTrace struct {
	ID                  string            `json:"id"`
	Duration            string            `json:"duration"`
	StartTime           string            `json:"start_time"`
	EndTime             string            `json:"end_time"`
	UserID              string            `json:"user_id"`
	Msgs                []Message         `json:"msgs"`
	InputTokens         string            `json:"input_tokens"`
	OutputTokens        string            `json:"output_tokens"`
	AgentID             string            `json:"agent_id"`
	AgentName           string            `json:"agent_name"`
	Tags                map[string]string `json:"tags"`
	CacheReadTokens     string            `json:"cache_read_tokens"`
	CacheCreationTokens string            `json:"cache_creation_tokens"`
	CachedInputTokens   string            `json:"cached_input_tokens"`

	startUs int64
	endUs   int64
}

type Conversation struct {
	ID        string              `json:"id"`
	StartTime string              `json:"start_time"`
	EndTime   string              `json:"end_time"`
	Traces    []ConversationTrace `json:"traces"`
	Truncated bool                `json:"truncated,omitempty"`
}

// BuildConversations 按 conversationIDs 的顺序组装会话详情；时间窗口内没有会话 Trace 的会话不返回。
func BuildConversations(conversationIDs []string, traceIDs map[string]ConversationTraceIDs, traces []*model.Trace) []Conversation {
	byID := make(map[string]*model.Trace, len(traces))
	for _, t := range traces {
		if t == nil || len(t.Spans) == 0 {
			continue
		}
		byID[t.Spans[0].TraceID.String()] = t
	}

	conversations := make([]Conversation, 0, len(conversationIDs))
	for _, convID := range conversationIDs {
		ids, ok := traceIDs[convID]
		if !ok {
			continue
		}
		conv := Conversation{ID: convID, Truncated: ids.Truncated, Traces: make([]ConversationTrace, 0, len(ids.TraceIDs))}
		for _, rawID := range ids.TraceIDs {
			tid, err := model.TraceIDFromString(rawID)
			if err != nil {
				continue
			}
			if t, ok := byID[tid.String()]; ok {
				conv.Traces = append(conv.Traces, buildConversationTrace(t))
			}
		}
		if len(conv.Traces) == 0 {
			continue
		}
		sort.SliceStable(conv.Traces, func(i, j int) bool { return conv.Traces[i].startUs < conv.Traces[j].startUs })
		startUs, endUs := conv.Traces[0].startUs, conv.Traces[0].endUs
		for _, t := range conv.Traces[1:] {
			if t.endUs > endUs {
				endUs = t.endUs
			}
		}
		conv.StartTime = formatInt(startUs)
		conv.EndTime = formatInt(endUs)
		conversations = append(conversations, conv)
	}
	return conversations
}

// rootSpan 返回 references 为空的 Span；缺失时（上报丢失）退化为最早开始的 Span，仅用于取时间和元信息。
func rootSpan(spans []*model.Span) *model.Span {
	var earliest *model.Span
	for _, s := range spans {
		if s == nil {
			continue
		}
		if len(s.References) == 0 {
			return s
		}
		if earliest == nil || s.StartTime.Before(earliest.StartTime) {
			earliest = s
		}
	}
	return earliest
}

func buildConversationTrace(t *model.Trace) ConversationTrace {
	root := rootSpan(t.Spans)
	startUs := root.StartTime.UnixMicro()
	endUs := root.StartTime.Add(root.Duration).UnixMicro()

	rootTags := model.KeyValues(root.Tags)
	userID := tagString(rootTags, TagUserID)
	agentName := tagString(rootTags, TagAgentName)

	var inputTokens, outputTokens, cachedInputTokens int64
	for _, s := range t.Spans {
		if s == nil {
			continue
		}
		tags := model.KeyValues(s.Tags)
		if tagString(tags, TagOperationName) != operationChat {
			continue
		}
		inputTokens += tagInt(tags, TagInputTokens)
		outputTokens += tagInt(tags, TagOutputTokens)
		cachedInputTokens += tagInt(tags, TagCachedInputTokens)
	}

	return ConversationTrace{
		ID:                  root.TraceID.String(),
		Duration:            root.Duration.String(),
		StartTime:           formatInt(startUs),
		EndTime:             formatInt(endUs),
		UserID:              userID,
		Msgs:                buildMessages(t.Spans, root, userID, agentName),
		InputTokens:         formatInt(inputTokens),
		OutputTokens:        formatInt(outputTokens),
		AgentID:             tagString(rootTags, TagAgentID),
		AgentName:           agentName,
		Tags:                mergeTags(t.Spans, root),
		CacheReadTokens:     "0",
		CacheCreationTokens: "0",
		CachedInputTokens:   formatInt(cachedInputTokens),
		startUs:             startUs,
		endUs:               endUs,
	}
}

// orderedSpans 将 root 置于首位，其余 Span 按开始时间升序排列。
func orderedSpans(spans []*model.Span, root *model.Span) []*model.Span {
	out := make([]*model.Span, 0, len(spans))
	if root != nil {
		out = append(out, root)
	}
	rest := make([]*model.Span, 0, len(spans))
	for _, s := range spans {
		if s != nil && s != root {
			rest = append(rest, s)
		}
	}
	sort.SliceStable(rest, func(i, j int) bool { return rest[i].StartTime.Before(rest[j].StartTime) })
	return append(out, rest...)
}

// buildMessages 提取会话轮次的请求与响应消息：
// 1. 第一优先级：从 root 开始顺序往下读取连续的 invoke_agent Span（遇到非 invoke_agent 立即短路，避免误取 Team 模式下子 Agent 的内部消息）；
// 2. 第二优先级：若入口 invoke_agent 链未记录请求/响应事件，则兜底从 chat Span 提取本轮 gen_ai.user.message 与最终 gen_ai.choice.message。
func buildMessages(spans []*model.Span, root *model.Span, userID, agentName string) []Message {
	sorted := orderedSpans(spans, root)

	var reqDetail, respDetail string
	for _, s := range sorted {
		if s != root && tagString(model.KeyValues(s.Tags), TagOperationName) != operationInvokeAgent {
			break
		}
		for _, l := range s.Logs {
			fields := model.KeyValues(l.Fields)
			switch tagString(fields, logEventKey) {
			case EventAgentRequest:
				if reqDetail == "" {
					reqDetail = tagString(fields, logDetailKey)
				}
			case EventAgentResponse:
				if respDetail == "" {
					respDetail = tagString(fields, logDetailKey)
				}
			}
		}
		if reqDetail != "" && respDetail != "" {
			break
		}
	}

	if reqDetail == "" {
		reqDetail = firstChatUserMessage(sorted)
	}
	if respDetail == "" {
		respDetail = lastChatChoiceMessage(sorted)
	}

	msgs := make([]Message, 0, 2)
	if reqDetail != "" {
		content, truncated := truncateContent(reqDetail)
		msgs = append(msgs, Message{Role: RoleUser, RoleName: userID, Content: content, Truncated: truncated})
	}
	if respDetail != "" {
		content, truncated := truncateContent(respDetail)
		msgs = append(msgs, Message{Role: RoleAgent, RoleName: agentName, Content: content, Truncated: truncated})
	}
	return msgs
}

// firstChatUserMessage 从首个包含用户消息的 chat Span 中取最后一个非工具回执的 gen_ai.user.message（对应本轮用户输入，排除前置历史轮次）。
func firstChatUserMessage(sorted []*model.Span) string {
	for _, s := range sorted {
		if tagString(model.KeyValues(s.Tags), TagOperationName) != operationChat {
			continue
		}
		var candidate string
		for _, l := range s.Logs {
			fields := model.KeyValues(l.Fields)
			if tagString(fields, logEventKey) != EventUserMessage {
				continue
			}
			detail := strings.TrimSpace(tagString(fields, logDetailKey))
			if detail == "" || strings.Contains(detail, `"function_response"`) {
				continue
			}
			candidate = detail
		}
		if candidate != "" {
			return candidate
		}
	}
	return ""
}

// lastChatChoiceMessage 从最后一个包含模型输出的 chat Span 中提取 gen_ai.choice.message。
func lastChatChoiceMessage(sorted []*model.Span) string {
	for i := len(sorted) - 1; i >= 0; i-- {
		s := sorted[i]
		if tagString(model.KeyValues(s.Tags), TagOperationName) != operationChat {
			continue
		}
		for j := len(s.Logs) - 1; j >= 0; j-- {
			fields := model.KeyValues(s.Logs[j].Fields)
			if tagString(fields, logEventKey) != EventChoiceMessage {
				continue
			}
			if detail := strings.TrimSpace(tagString(fields, logDetailKey)); detail != "" {
				return detail
			}
		}
	}
	return ""
}

// mergeTags 合并 trace 内所有 Span 的标签与根 Span 的进程标签，根 Span 优先；剔除 Agent 状态快照等超大字段。
func mergeTags(spans []*model.Span, root *model.Span) map[string]string {
	tags := map[string]string{}
	put := func(kvs []model.KeyValue) {
		for _, kv := range kvs {
			if kv.Key == "" || strings.Contains(kv.Key, ".agent.state.") {
				continue
			}
			tags[kv.Key] = kv.AsString()
		}
	}
	if root.Process != nil {
		put(root.Process.Tags)
	}
	for _, s := range spans {
		if s != nil && s != root {
			put(s.Tags)
		}
	}
	put(root.Tags)
	return tags
}

func truncateContent(s string) (string, bool) {
	if len(s) <= MaxContentBytes {
		return s, false
	}
	n := MaxContentBytes
	for n > 0 && !utf8.RuneStart(s[n]) {
		n--
	}
	return s[:n], true
}

func tagString(kvs model.KeyValues, key string) string {
	if kv, ok := kvs.FindByKey(key); ok {
		return kv.AsString()
	}
	return ""
}

func tagInt(kvs model.KeyValues, key string) int64 {
	kv, ok := kvs.FindByKey(key)
	if !ok {
		return 0
	}
	switch kv.VType {
	case model.Int64Type:
		return kv.Int64()
	case model.Float64Type:
		return int64(kv.Float64())
	default:
		v, err := strconv.ParseInt(kv.AsString(), 10, 64)
		if err != nil {
			return 0
		}
		return v
	}
}

func formatInt(v int64) string {
	return strconv.FormatInt(v, 10)
}
