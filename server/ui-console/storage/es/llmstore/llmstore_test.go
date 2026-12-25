package llmstore

import (
	"encoding/json"
	"strings"
	"testing"
	"time"

	"github.com/jaegertracing/jaeger/model"
	"github.com/olivere/elastic"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

func validScope() Scope {
	end := time.UnixMilli(1792497149856)
	return Scope{Namespace: "prod", ServiceName: "musicbuddy-agent-core", StartTime: end.Add(-12 * time.Hour), EndTime: end}
}

func TestCursorRoundTrip(t *testing.T) {
	c := Cursor{StartUs: 1792485935701803, ConversationID: "fff88d62:with-colon"}
	got, err := DecodeCursor(c.Encode())
	require.NoError(t, err)
	assert.Equal(t, c, *got)

	got, err = DecodeCursor("")
	require.NoError(t, err)
	assert.Nil(t, got)

	_, err = DecodeCursor("not-base64!!")
	assert.Error(t, err)
	_, err = DecodeCursor("YWJj") // "abc"
	assert.Error(t, err)
}

func TestScopeValidate(t *testing.T) {
	s := validScope()
	assert.NoError(t, s.Validate())

	cases := map[error]func(*Scope){
		ErrNamespaceNotSet:   func(s *Scope) { s.Namespace = "" },
		ErrServiceNameNotSet: func(s *Scope) { s.ServiceName = "" },
		ErrTimeRangeNotSet:   func(s *Scope) { s.StartTime = time.Time{} },
		ErrTimeRangeInvalid:  func(s *Scope) { s.StartTime = s.EndTime.Add(time.Second) },
		ErrTimeRangeTooLarge: func(s *Scope) { s.StartTime = s.EndTime.Add(-8 * 24 * time.Hour) },
	}
	for want, mutate := range cases {
		sc := validScope()
		mutate(&sc)
		assert.ErrorIs(t, sc.Validate(), want)
	}
}

func TestNormalizeDefaults(t *testing.T) {
	q := &ConversationQuery{Scope: validScope(), Limit: 500}
	require.NoError(t, q.Normalize())
	assert.Equal(t, StatusAll, q.Status)
	assert.Equal(t, OrderDesc, q.Order)
	assert.Equal(t, MaxLimit, q.Limit)

	q = &ConversationQuery{Scope: validScope(), Status: "bad"}
	assert.ErrorIs(t, q.Normalize(), ErrStatusInvalid)
	q = &ConversationQuery{Scope: validScope(), Order: "up"}
	assert.ErrorIs(t, q.Normalize(), ErrOrderInvalid)
	q = &ConversationQuery{Scope: validScope(), DurationMin: 2 * time.Second, DurationMax: time.Second}
	assert.ErrorIs(t, q.Normalize(), ErrDurationInvalid)
}

func TestPaginate(t *testing.T) {
	starts := func() []conversationStart {
		return []conversationStart{{"c", 300}, {"a", 100}, {"b2", 200}, {"b1", 200}, {"d", 400}}
	}

	ids, next := paginate(starts(), OrderAsc, nil, 2)
	assert.Equal(t, []string{"a", "b1"}, ids)
	require.NotNil(t, next)
	assert.Equal(t, Cursor{StartUs: 200, ConversationID: "b1"}, *next)

	// 同一 start_time 的并列会话不重复、不遗漏
	ids, next = paginate(starts(), OrderAsc, next, 2)
	assert.Equal(t, []string{"b2", "c"}, ids)
	ids, next = paginate(starts(), OrderAsc, next, 2)
	assert.Equal(t, []string{"d"}, ids)
	assert.Nil(t, next)

	ids, next = paginate(starts(), OrderDesc, nil, 2)
	assert.Equal(t, []string{"d", "c"}, ids)
	ids, next = paginate(starts(), OrderDesc, next, 2)
	assert.Equal(t, []string{"b2", "b1"}, ids)
	ids, next = paginate(starts(), OrderDesc, next, 2)
	assert.Equal(t, []string{"a"}, ids)
	assert.Nil(t, next)
}

func aggJSON(t *testing.T, agg elastic.Aggregation) string {
	src, err := agg.Source()
	require.NoError(t, err)
	b, err := json.Marshal(src)
	require.NoError(t, err)
	return string(b)
}

func TestBuildConversationAggregation(t *testing.T) {
	q := &ConversationQuery{
		Scope:     validScope(),
		AgentName: "story*",
		Input:     "作歌",
		Status:    StatusSuccess,
		Order:     OrderAsc,
		Limit:     20,
		Cursor:    &Cursor{StartUs: 100, ConversationID: "x"},
	}
	require.NoError(t, q.Normalize())
	s := aggJSON(t, buildConversationAggregation(q))

	assert.Contains(t, s, `"path":"tags"`)
	assert.Contains(t, s, `"reverse_nested":{}`)
	assert.Contains(t, s, `"size":5000`)
	assert.Contains(t, s, `"span\u003estart_us":"asc"`)
	assert.Contains(t, s, `*story\\**`, "agent name 通配符需转义并做包含匹配")
	assert.Contains(t, s, `gen_ai.invoke_agent.request`)
	assert.Contains(t, s, `gen_ai.user.message`)
	assert.Contains(t, s, `params.f0 \u003e 0 \u0026\u0026 params.f1 \u003e 0 \u0026\u0026 params.err == 0 \u0026\u0026 params.start \u003e= params.cursor`)
	assert.Contains(t, s, `"bucket_sort"`)
	assert.Contains(t, s, `"size":41`)

	plain := &ConversationQuery{Scope: validScope()}
	require.NoError(t, plain.Normalize())
	s = aggJSON(t, buildConversationAggregation(plain))
	assert.NotContains(t, s, "bucket_selector")
	assert.Contains(t, s, `"span\u003estart_us":"desc"`)
}

func searchResult(t *testing.T, raw string) *elastic.SearchResult {
	var res elastic.SearchResult
	require.NoError(t, json.Unmarshal([]byte(raw), &res))
	return &res
}

func TestParseConversationStarts(t *testing.T) {
	res := searchResult(t, `{"aggregations":{"tags":{"doc_count":10,"conv_tag":{"doc_count":4,"conv":{
		"sum_other_doc_count":3,
		"buckets":[
			{"key":"c1","doc_count":2,"span":{"doc_count":2,"start_us":{"value":1792485935701803.0}}},
			{"key":"c2","doc_count":2,"span":{"doc_count":2,"start_us":{"value":null}}}
		]}}}}}`)
	starts, truncated, err := parseConversationStarts(res)
	require.NoError(t, err)
	assert.True(t, truncated)
	assert.Equal(t, []conversationStart{{id: "c1", startUs: 1792485935701803}}, starts)

	starts, truncated, err = parseConversationStarts(searchResult(t, `{}`))
	require.NoError(t, err)
	assert.False(t, truncated)
	assert.Empty(t, starts)
}

func TestParseConversationTraceIDs(t *testing.T) {
	res := searchResult(t, `{"aggregations":{"tags":{"doc_count":10,"conv_tag":{"doc_count":4,"conv":{
		"buckets":[{"key":"c1","doc_count":2,"span":{"doc_count":2,"traces":{
			"sum_other_doc_count":5,
			"buckets":[{"key":"test-key-001","doc_count":1},{"key":"test-key-002","doc_count":1}]
		}}}]}}}}}`)
	got, err := parseConversationTraceIDs(res)
	require.NoError(t, err)
	assert.Equal(t, map[string]ConversationTraceIDs{
		"c1": {TraceIDs: []string{"test-key-001", "test-key-002"}, Truncated: true},
	}, got)
}

func mustTraceID(t *testing.T, s string) model.TraceID {
	id, err := model.TraceIDFromString(s)
	require.NoError(t, err)
	return id
}

func TestBuildConversations(t *testing.T) {
	tid1 := mustTraceID(t, "test-key-001")
	tid2 := mustTraceID(t, "test-key-002")
	t0 := time.UnixMicro(1792485935701803)

	root1 := &model.Span{
		TraceID:   tid1,
		SpanID:    1,
		StartTime: t0,
		Duration:  14*time.Minute + 58824119*time.Microsecond,
		Tags: []model.KeyValue{
			model.String(TagOperationName, "invoke_agent"),
			model.String(TagAgentID, "story-fetch-agent"),
			model.String(TagAgentName, "story-fetch-agent"),
			model.String(TagUserID, "shikuizhang"),
			model.String(TagConversationID, "conv-1"),
			model.String("trpc.python.agent.state.begin", "{huge}"),
		},
		Logs: []model.Log{
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentRequest), model.String(logDetailKey, "hello")}},
			{Fields: []model.KeyValue{model.String(logEventKey, "gen_ai.other")}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentResponse), model.String(logDetailKey, strings.Repeat("好", MaxContentBytes))}},
		},
		Process: model.NewProcess("musicbuddy-agent-core", []model.KeyValue{model.String("telemetry.sdk.name", "galileo")}),
	}
	chat1 := &model.Span{
		TraceID:    tid1,
		SpanID:     2,
		References: []model.SpanRef{model.NewChildOfRef(tid1, 1)},
		StartTime:  t0.Add(time.Second),
		Tags: []model.KeyValue{
			model.String(TagOperationName, "chat"),
			model.Int64(TagInputTokens, 100),
			model.String(TagOutputTokens, "20"),
			model.Int64(TagCachedInputTokens, 8),
			model.String(TagAgentName, "child-agent"),
			model.String("gen_ai.request.model", "kimi-k2.6"),
		},
	}
	chat2 := &model.Span{
		TraceID:    tid1,
		SpanID:     3,
		References: []model.SpanRef{model.NewChildOfRef(tid1, 1)},
		StartTime:  t0.Add(2 * time.Second),
		Tags:       []model.KeyValue{model.String(TagOperationName, "chat"), model.Int64(TagInputTokens, 50)},
	}
	tool := &model.Span{
		TraceID:    tid1,
		SpanID:     4,
		References: []model.SpanRef{model.NewChildOfRef(tid1, 1)},
		StartTime:  t0.Add(3 * time.Second),
		Tags:       []model.KeyValue{model.String(TagOperationName, "execute_tool"), model.Int64(TagInputTokens, 999)},
	}
	// 第二条 trace 先开始但排在 id 列表后面，用于验证会话内按开始时间升序
	root2 := &model.Span{
		TraceID:   tid2,
		SpanID:    10,
		StartTime: t0.Add(-time.Minute),
		Duration:  time.Second,
		Tags:      []model.KeyValue{model.String(TagOperationName, "chat"), model.Int64(TagInputTokens, 7)},
	}

	traces := []*model.Trace{
		{Spans: []*model.Span{chat1, root1, chat2, tool}},
		{Spans: []*model.Span{root2}},
	}
	ids := map[string]ConversationTraceIDs{
		"conv-1": {TraceIDs: []string{tid1.String(), tid2.String(), "ffffffffffffffffffffffffffffffff"}, Truncated: true},
	}

	convs := BuildConversations([]string{"missing", "conv-1"}, ids, traces)
	require.Len(t, convs, 1)
	conv := convs[0]
	assert.Equal(t, "conv-1", conv.ID)
	assert.True(t, conv.Truncated)
	require.Len(t, conv.Traces, 2)
	assert.Equal(t, tid2.String(), conv.Traces[0].ID)
	assert.Equal(t, formatInt(root2.StartTime.UnixMicro()), conv.StartTime)
	assert.Equal(t, formatInt(t0.Add(root1.Duration).UnixMicro()), conv.EndTime)

	tr := conv.Traces[1]
	assert.Equal(t, "test-key-001", tr.ID)
	assert.Equal(t, "14m58.824119s", tr.Duration)
	assert.Equal(t, "1792485935701803", tr.StartTime)
	assert.Equal(t, "shikuizhang", tr.UserID)
	assert.Equal(t, "story-fetch-agent", tr.AgentID)
	assert.Equal(t, "story-fetch-agent", tr.AgentName)
	assert.Equal(t, "150", tr.InputTokens)
	assert.Equal(t, "20", tr.OutputTokens)
	assert.Equal(t, "8", tr.CachedInputTokens)
	assert.Equal(t, "0", tr.CacheReadTokens)
	assert.Equal(t, "0", tr.CacheCreationTokens)

	require.Len(t, tr.Msgs, 2)
	assert.Equal(t, Message{Role: RoleUser, RoleName: "shikuizhang", Content: "hello"}, tr.Msgs[0])
	assert.Equal(t, RoleAgent, tr.Msgs[1].Role)
	assert.Equal(t, "story-fetch-agent", tr.Msgs[1].RoleName)
	assert.True(t, tr.Msgs[1].Truncated)
	assert.LessOrEqual(t, len(tr.Msgs[1].Content), MaxContentBytes)
	assert.True(t, strings.HasSuffix(tr.Msgs[1].Content, "好"), "截断需落在 UTF-8 字符边界")

	assert.Equal(t, "story-fetch-agent", tr.Tags[TagAgentName], "根 Span 标签优先")
	assert.Equal(t, "kimi-k2.6", tr.Tags["gen_ai.request.model"])
	assert.Equal(t, "galileo", tr.Tags["telemetry.sdk.name"])
	assert.NotContains(t, tr.Tags, "trpc.python.agent.state.begin")
}

func TestRootSpanFallback(t *testing.T) {
	tid := model.NewTraceID(0, 1)
	early := &model.Span{TraceID: tid, SpanID: 2, StartTime: time.UnixMicro(100), References: []model.SpanRef{model.NewChildOfRef(tid, 1)}}
	late := &model.Span{TraceID: tid, SpanID: 3, StartTime: time.UnixMicro(200), References: []model.SpanRef{model.NewChildOfRef(tid, 1)}}
	assert.Same(t, early, rootSpan([]*model.Span{late, early}))
}

func TestBuildMessagesShortCircuitAndChatFallback(t *testing.T) {
	tid := model.NewTraceID(0, 2)
	t0 := time.UnixMicro(1792485935701803)

	// 场景 1：入口连续多层 invoke_agent，第 2 层携带 request/response，后续经过 chat 后又出现子 Agent invoke_agent
	root := &model.Span{
		TraceID:   tid,
		SpanID:    1,
		StartTime: t0,
		Tags:      []model.KeyValue{model.String(TagOperationName, "invoke_agent"), model.String(TagUserID, "u1"), model.String(TagAgentName, "main-agent")},
	}
	innerInvoke := &model.Span{
		TraceID:    tid,
		SpanID:     2,
		References: []model.SpanRef{model.NewChildOfRef(tid, 1)},
		StartTime:  t0.Add(time.Millisecond),
		Tags:       []model.KeyValue{model.String(TagOperationName, "invoke_agent")},
		Logs: []model.Log{
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentRequest), model.String(logDetailKey, "entry-user-req")}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentResponse), model.String(logDetailKey, "entry-agent-resp")}},
		},
	}
	firstChat := &model.Span{
		TraceID:    tid,
		SpanID:     3,
		References: []model.SpanRef{model.NewChildOfRef(tid, 2)},
		StartTime:  t0.Add(2 * time.Millisecond),
		Tags:       []model.KeyValue{model.String(TagOperationName, "chat")},
		Logs: []model.Log{
			{Fields: []model.KeyValue{model.String(logEventKey, EventUserMessage), model.String(logDetailKey, `{"role":"user","content":"history-turn-1"}`)}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventUserMessage), model.String(logDetailKey, `{"role":"user","content":"chat-user-turn-2"}`)}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventUserMessage), model.String(logDetailKey, `{"role":"user","content":"{\"function_response\":{\"name\":\"skill_load\"}}"}`)}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventChoiceMessage), model.String(logDetailKey, `{"role":"assistant","content":"thinking"}`)}},
		},
	}
	subAgentInvoke := &model.Span{
		TraceID:    tid,
		SpanID:     4,
		References: []model.SpanRef{model.NewChildOfRef(tid, 2)},
		StartTime:  t0.Add(3 * time.Millisecond),
		Tags:       []model.KeyValue{model.String(TagOperationName, "invoke_agent")},
		Logs: []model.Log{
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentRequest), model.String(logDetailKey, "sub-agent-internal-req")}},
			{Fields: []model.KeyValue{model.String(logEventKey, EventAgentResponse), model.String(logDetailKey, "sub-agent-internal-resp")}},
		},
	}
	lastChat := &model.Span{
		TraceID:    tid,
		SpanID:     5,
		References: []model.SpanRef{model.NewChildOfRef(tid, 2)},
		StartTime:  t0.Add(4 * time.Millisecond),
		Tags:       []model.KeyValue{model.String(TagOperationName, "chat")},
		Logs: []model.Log{
			{Fields: []model.KeyValue{model.String(logEventKey, EventChoiceMessage), model.String(logDetailKey, `{"role":"assistant","content":"final-answer"}`)}},
		},
	}

	msgs := buildMessages([]*model.Span{lastChat, subAgentInvoke, firstChat, innerInvoke, root}, root, "u1", "main-agent")
	require.Len(t, msgs, 2)
	assert.Equal(t, "entry-user-req", msgs[0].Content)
	assert.Equal(t, "entry-agent-resp", msgs[1].Content)

	// 场景 2：入口 invoke_agent 链无日志，遇到 firstChat 短路（忽略后面的 subAgentInvoke），兜底从首尾 chat Span 提取
	innerInvokeEmpty := &model.Span{
		TraceID:    tid,
		SpanID:     2,
		References: []model.SpanRef{model.NewChildOfRef(tid, 1)},
		StartTime:  t0.Add(time.Millisecond),
		Tags:       []model.KeyValue{model.String(TagOperationName, "invoke_agent")},
	}
	msgs = buildMessages([]*model.Span{lastChat, subAgentInvoke, firstChat, innerInvokeEmpty, root}, root, "u1", "main-agent")
	require.Len(t, msgs, 2)
	assert.Equal(t, `{"role":"user","content":"chat-user-turn-2"}`, msgs[0].Content)
	assert.Equal(t, `{"role":"assistant","content":"final-answer"}`, msgs[1].Content)
}
