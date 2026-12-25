package llmstore

import (
	"context"
	"errors"
	"fmt"
	"sort"
	"strings"
	"time"

	"github.com/olivere/elastic"

	"github.com/ccfos/nightingale/v6/pkg/es"
)

const (
	spanReadIndex = "jaeger-span-read"

	TagConversationID    = "gen_ai.conversation.id"
	TagAgentID           = "gen_ai.agent.id"
	TagAgentName         = "gen_ai.agent.name"
	TagUserID            = "gen_ai.user.id"
	TagOperationName     = "gen_ai.operation.name"
	TagInputTokens       = "gen_ai.usage.input_tokens"
	TagOutputTokens      = "gen_ai.usage.output_tokens"
	TagCachedInputTokens = "gen_ai.usage.input_tokens.cached"

	EventAgentRequest  = "gen_ai.invoke_agent.request"
	EventAgentResponse = "gen_ai.invoke_agent.response"
	EventUserMessage   = "gen_ai.user.message"
	EventChoiceMessage = "gen_ai.choice.message"
	logEventKey        = "event"
	logDetailKey       = "message.detail"

	// MaxConversationBuckets 单个时间窗口内参与会话检索的会话数上限，见 docs/adr/0001。
	MaxConversationBuckets = 5000
	// MaxTracesPerConversation 会话详情中每个会话最多返回的会话 Trace 数。
	MaxTracesPerConversation = 200
	DefaultLimit             = 20
	MaxLimit                 = 50
	MaxTimeWindow            = 7 * 24 * time.Hour

	aggTags    = "tags"
	aggConvTag = "conv_tag"
	aggConv    = "conv"
	aggSpan    = "span"
	aggStartUs = "start_us"
	aggErr     = "err"
	aggTraces  = "traces"
	// 同级 pipeline 聚合按声明顺序执行，而 SDK 用 map 序列化（key 字典序），
	// 前缀保证 bucket_selector 先于 bucket_sort，否则会先截断再过滤。
	aggSelector   = "p1_select"
	aggBucketSort = "p2_sort"
)

type Status string

const (
	StatusAll     Status = "all"
	StatusSuccess Status = "success"
	StatusError   Status = "error"
)

type Order string

const (
	OrderAsc  Order = "asc"
	OrderDesc Order = "desc"
)

var (
	ErrNamespaceNotSet   = errors.New("namespace must be set")
	ErrServiceNameNotSet = errors.New("service_name must be set")
	ErrTimeRangeNotSet   = errors.New("start_time and end_time must be set")
	ErrTimeRangeInvalid  = errors.New("start_time is after end_time")
	ErrTimeRangeTooLarge = fmt.Errorf("time range must not exceed %s", MaxTimeWindow)
	ErrDurationInvalid   = errors.New("duration_gte is greater than duration_lte")
	ErrStatusInvalid     = errors.New("status must be one of all|success|error")
	ErrOrderInvalid      = errors.New("order must be one of asc|desc")
	ErrTooManyIDs        = fmt.Errorf("conversation_ids must not exceed %d", MaxLimit)
)

// Scope 是会话检索与会话详情共用的必填范围。
type Scope struct {
	Namespace   string
	ServiceName string
	StartTime   time.Time
	EndTime     time.Time
}

func (s Scope) Validate() error {
	if s.Namespace == "" {
		return ErrNamespaceNotSet
	}
	if s.ServiceName == "" {
		return ErrServiceNameNotSet
	}
	if s.StartTime.IsZero() || s.EndTime.IsZero() {
		return ErrTimeRangeNotSet
	}
	if s.EndTime.Before(s.StartTime) {
		return ErrTimeRangeInvalid
	}
	if s.EndTime.Sub(s.StartTime) > MaxTimeWindow {
		return ErrTimeRangeTooLarge
	}
	return nil
}

// TagFilter 自定义标签过滤：同一标签的多个值为 OR（正则），多个标签之间为 AND。
type TagFilter struct {
	Name   string
	Values []string
}

// ConversationQuery 会话检索条件。每个条件只要会话内任一 Span 满足即命中，条件之间为 AND。
type ConversationQuery struct {
	Scope
	ConversationID string
	TraceID        string
	AgentID        string
	AgentName      string // 模糊匹配
	UserID         string
	Input          string // 输入内容子串匹配
	Tags           []TagFilter
	Status         Status
	DurationMin    time.Duration // 链路耗时（根 Span duration）
	DurationMax    time.Duration
	Order          Order
	Limit          int
	Cursor         *Cursor
}

func (q *ConversationQuery) Normalize() error {
	if err := q.Scope.Validate(); err != nil {
		return err
	}
	switch q.Status {
	case "":
		q.Status = StatusAll
	case StatusAll, StatusSuccess, StatusError:
	default:
		return ErrStatusInvalid
	}
	switch q.Order {
	case "":
		q.Order = OrderDesc
	case OrderAsc, OrderDesc:
	default:
		return ErrOrderInvalid
	}
	if q.DurationMin > 0 && q.DurationMax > 0 && q.DurationMin > q.DurationMax {
		return ErrDurationInvalid
	}
	if q.Limit <= 0 {
		q.Limit = DefaultLimit
	}
	if q.Limit > MaxLimit {
		q.Limit = MaxLimit
	}
	return nil
}

// ConversationPage 会话检索结果。Truncated 表示时间窗口内会话数超过 MaxConversationBuckets。
type ConversationPage struct {
	ConversationIDs []string
	Next            *Cursor
	Truncated       bool
}

// ConversationTraceIDs 会话下的会话 Trace id（按开始时间升序）。
type ConversationTraceIDs struct {
	TraceIDs  []string
	Truncated bool
}

type Store struct {
	client es.Client
}

func New(client es.Client) *Store {
	return &Store{client: client}
}

// FindConversationIDs 会话检索。
func (s *Store) FindConversationIDs(ctx context.Context, q *ConversationQuery) (*ConversationPage, error) {
	if err := q.Normalize(); err != nil {
		return nil, err
	}
	res, err := s.client.Search(spanReadIndex).
		Size(0).
		IgnoreUnavailable(true).
		Query(buildConversationQuery(q)).
		Aggregation(aggTags, buildConversationAggregation(q)).
		Do(ctx)
	if err != nil {
		return nil, fmt.Errorf("search conversations failed: %w", es.DetailedError(err))
	}
	starts, truncated, err := parseConversationStarts(res)
	if err != nil {
		return nil, err
	}
	ids, next := paginate(starts, q.Order, q.Cursor, q.Limit)
	return &ConversationPage{ConversationIDs: ids, Next: next, Truncated: truncated}, nil
}

// FindConversationTraceIDs 查询给定会话在时间窗口内的会话 Trace id。
func (s *Store) FindConversationTraceIDs(ctx context.Context, scope Scope, conversationIDs []string) (map[string]ConversationTraceIDs, error) {
	if err := scope.Validate(); err != nil {
		return nil, err
	}
	if len(conversationIDs) > MaxLimit {
		return nil, ErrTooManyIDs
	}
	if len(conversationIDs) == 0 {
		return map[string]ConversationTraceIDs{}, nil
	}
	query := scopeQuery(scope).Filter(nestedKV(nestedTags, TagConversationID, elastic.NewTermsQuery(nestedTags+".value", toInterfaces(conversationIDs)...)))
	res, err := s.client.Search(spanReadIndex).
		Size(0).
		IgnoreUnavailable(true).
		Query(query).
		Aggregation(aggTags, buildTraceIDAggregation(conversationIDs)).
		Do(ctx)
	if err != nil {
		return nil, fmt.Errorf("search conversation traces failed: %w", es.DetailedError(err))
	}
	return parseConversationTraceIDs(res)
}

// ---------- query building ----------

const (
	nestedTags        = "tags"
	nestedProcessTags = "process.tags"
	nestedLogs        = "logs"
	nestedLogFields   = "logs.fields"
)

type namedFilter struct {
	name  string
	query elastic.Query
}

func nestedKV(path, key string, value elastic.Query) elastic.Query {
	q := elastic.NewBoolQuery().Must(elastic.NewTermQuery(path+".key", key))
	if value != nil {
		q.Must(value)
	}
	return elastic.NewNestedQuery(path, q)
}

func spanTagEquals(key, value string) elastic.Query {
	return nestedKV(nestedTags, key, elastic.NewTermQuery(nestedTags+".value", value))
}

func rootSpanQuery() *elastic.BoolQuery {
	return elastic.NewBoolQuery().MustNot(elastic.NewNestedQuery("references", elastic.NewMatchAllQuery()))
}

func errorSpanQuery() elastic.Query {
	return elastic.NewBoolQuery().
		Should(spanTagEquals("error", "true"), spanTagEquals("otel.status_code", "ERROR")).
		MinimumNumberShouldMatch(1)
}

func escapeWildcard(s string) string {
	return strings.NewReplacer(`\`, `\\`, `*`, `\*`, `?`, `\?`).Replace(s)
}

func containsPattern(s string) string {
	return "*" + escapeWildcard(s) + "*"
}

func scopeQuery(s Scope) *elastic.BoolQuery {
	return elastic.NewBoolQuery().Filter(
		elastic.NewRangeQuery("startTimeMillis").Gte(s.StartTime.UnixMilli()).Lte(s.EndTime.UnixMilli()),
		elastic.NewTermQuery("process.serviceName", s.ServiceName),
		nestedKV(nestedProcessTags, "service.namespace", elastic.NewTermQuery(nestedProcessTags+".value", s.Namespace)),
	)
}

// buildConversationQuery 只放会过滤掉“会话内全部 Span”的条件，避免影响会话 start_time 的计算。
func buildConversationQuery(q *ConversationQuery) elastic.Query {
	bq := scopeQuery(q.Scope)
	if q.ConversationID != "" {
		bq.Filter(spanTagEquals(TagConversationID, q.ConversationID))
	} else {
		bq.Filter(nestedKV(nestedTags, TagConversationID, nil))
	}
	return bq
}

// conversationFilters 每个条件对应会话桶下的一个 filter 子聚合，命中数 > 0 即会话满足该条件。
func conversationFilters(q *ConversationQuery) []namedFilter {
	var queries []elastic.Query
	if q.TraceID != "" {
		queries = append(queries, elastic.NewTermQuery("traceID", q.TraceID))
	}
	if q.AgentID != "" {
		queries = append(queries, spanTagEquals(TagAgentID, q.AgentID))
	}
	if q.AgentName != "" {
		queries = append(queries, nestedKV(nestedTags, TagAgentName, elastic.NewWildcardQuery(nestedTags+".value", containsPattern(q.AgentName))))
	}
	if q.UserID != "" {
		queries = append(queries, spanTagEquals(TagUserID, q.UserID))
	}
	if q.Input != "" {
		// 两个条件落在同一条 log 上：event 为 Agent 请求或用户消息，且 message.detail 包含关键词。
		queries = append(queries, elastic.NewNestedQuery(nestedLogs, elastic.NewBoolQuery().Must(
			nestedKV(nestedLogFields, logEventKey, elastic.NewTermsQuery(nestedLogFields+".value", EventAgentRequest, EventUserMessage)),
			nestedKV(nestedLogFields, logDetailKey, elastic.NewWildcardQuery(nestedLogFields+".value", containsPattern(q.Input))),
		)))
	}
	for _, tag := range q.Tags {
		if tag.Name == "" || len(tag.Values) == 0 {
			continue
		}
		pattern := strings.Join(tag.Values, "|")
		queries = append(queries, elastic.NewBoolQuery().Should(
			nestedKV(nestedTags, tag.Name, elastic.NewRegexpQuery(nestedTags+".value", pattern)),
			nestedKV(nestedProcessTags, tag.Name, elastic.NewRegexpQuery(nestedProcessTags+".value", pattern)),
		).MinimumNumberShouldMatch(1))
	}
	if q.DurationMin > 0 || q.DurationMax > 0 {
		r := elastic.NewRangeQuery("duration")
		if q.DurationMin > 0 {
			r.Gte(q.DurationMin.Microseconds())
		}
		if q.DurationMax > 0 {
			r.Lte(q.DurationMax.Microseconds())
		}
		queries = append(queries, rootSpanQuery().Filter(r))
	}

	filters := make([]namedFilter, 0, len(queries))
	for i, query := range queries {
		filters = append(filters, namedFilter{name: fmt.Sprintf("f%d", i), query: query})
	}
	return filters
}

// buildConversationAggregation
// nested(tags) → filter(key=gen_ai.conversation.id) → terms(value) → reverse_nested
// → min(startTime) + 各条件 filter 计数；再由 bucket_selector 做会话级 AND / 状态 / 游标过滤，bucket_sort 排序截断。
func buildConversationAggregation(q *ConversationQuery) elastic.Aggregation {
	asc := q.Order == OrderAsc
	startPath := aggSpan + ">" + aggStartUs
	span := elastic.NewReverseNestedAggregation().
		SubAggregation(aggStartUs, elastic.NewMinAggregation().Field("startTime"))

	paths := map[string]string{}
	var conds []string
	for _, f := range conversationFilters(q) {
		span.SubAggregation(f.name, elastic.NewFilterAggregation().Filter(f.query))
		paths[f.name] = aggSpan + ">" + f.name + ">_count"
		conds = append(conds, fmt.Sprintf("params.%s > 0", f.name))
	}
	if q.Status != StatusAll {
		span.SubAggregation(aggErr, elastic.NewFilterAggregation().Filter(errorSpanQuery()))
		paths[aggErr] = aggSpan + ">" + aggErr + ">_count"
		if q.Status == StatusError {
			conds = append(conds, "params.err > 0")
		} else {
			conds = append(conds, "params.err == 0")
		}
	}

	conv := elastic.NewTermsAggregation().
		Field(nestedTags+".value").
		Size(MaxConversationBuckets).
		OrderByAggregation(startPath, asc).
		SubAggregation(aggSpan, span)

	script := elastic.NewScript("")
	if q.Cursor != nil {
		paths["start"] = startPath
		op := "<="
		if asc {
			op = ">="
		}
		conds = append(conds, "params.start "+op+" params.cursor")
		script.Param("cursor", float64(q.Cursor.StartUs))
	}
	if len(conds) > 0 {
		script.Script(strings.Join(conds, " && "))
		conv.SubAggregation(aggSelector, elastic.NewBucketSelectorAggregation().
			BucketsPathsMap(paths).
			Script(script))
	}
	// 多取一些，用于在内存中处理同一 start_time 的并列会话以及判断是否还有下一页。
	conv.SubAggregation(aggBucketSort, elastic.NewBucketSortAggregation().
		Sort(startPath, asc).
		Size(q.Limit*2+1))

	return elastic.NewNestedAggregation().Path(nestedTags).
		SubAggregation(aggConvTag, elastic.NewFilterAggregation().
			Filter(elastic.NewTermQuery(nestedTags+".key", TagConversationID)).
			SubAggregation(aggConv, conv))
}

func buildTraceIDAggregation(conversationIDs []string) elastic.Aggregation {
	traces := elastic.NewTermsAggregation().
		Field("traceID").
		Size(MaxTracesPerConversation).
		OrderByAggregation(aggStartUs, true).
		SubAggregation(aggStartUs, elastic.NewMinAggregation().Field("startTime"))

	conv := elastic.NewTermsAggregation().
		Field(nestedTags+".value").
		Size(len(conversationIDs)).
		SubAggregation(aggSpan, elastic.NewReverseNestedAggregation().SubAggregation(aggTraces, traces))

	return elastic.NewNestedAggregation().Path(nestedTags).
		SubAggregation(aggConvTag, elastic.NewFilterAggregation().
			Filter(elastic.NewBoolQuery().Filter(
				elastic.NewTermQuery(nestedTags+".key", TagConversationID),
				elastic.NewTermsQuery(nestedTags+".value", toInterfaces(conversationIDs)...),
			)).
			SubAggregation(aggConv, conv))
}

// ---------- response parsing ----------

type conversationStart struct {
	id      string
	startUs int64
}

func conversationBuckets(res *elastic.SearchResult) (*elastic.AggregationBucketKeyItems, error) {
	if res == nil || res.Aggregations == nil {
		return nil, nil
	}
	tags, ok := res.Aggregations.Nested(aggTags)
	if !ok {
		return nil, nil
	}
	convTag, ok := tags.Aggregations.Filter(aggConvTag)
	if !ok {
		return nil, errors.New("conversation aggregation not found")
	}
	conv, ok := convTag.Aggregations.Terms(aggConv)
	if !ok {
		return nil, errors.New("conversation aggregation not found")
	}
	return conv, nil
}

func parseConversationStarts(res *elastic.SearchResult) ([]conversationStart, bool, error) {
	conv, err := conversationBuckets(res)
	if err != nil || conv == nil {
		return nil, false, err
	}
	starts := make([]conversationStart, 0, len(conv.Buckets))
	for _, b := range conv.Buckets {
		id, ok := b.Key.(string)
		if !ok || id == "" {
			continue
		}
		span, ok := b.Aggregations.ReverseNested(aggSpan)
		if !ok {
			continue
		}
		start, ok := span.Aggregations.Min(aggStartUs)
		if !ok || start.Value == nil {
			continue
		}
		starts = append(starts, conversationStart{id: id, startUs: int64(*start.Value)})
	}
	return starts, conv.SumOfOtherDocCount > 0, nil
}

func parseConversationTraceIDs(res *elastic.SearchResult) (map[string]ConversationTraceIDs, error) {
	result := map[string]ConversationTraceIDs{}
	conv, err := conversationBuckets(res)
	if err != nil || conv == nil {
		return result, err
	}
	for _, b := range conv.Buckets {
		id, ok := b.Key.(string)
		if !ok || id == "" {
			continue
		}
		span, ok := b.Aggregations.ReverseNested(aggSpan)
		if !ok {
			continue
		}
		traces, ok := span.Aggregations.Terms(aggTraces)
		if !ok {
			continue
		}
		item := ConversationTraceIDs{Truncated: traces.SumOfOtherDocCount > 0}
		for _, t := range traces.Buckets {
			if traceID, ok := t.Key.(string); ok && traceID != "" {
				item.TraceIDs = append(item.TraceIDs, traceID)
			}
		}
		result[id] = item
	}
	return result, nil
}

// paginate 按 (start_time, id) 排序，跳过游标之前（含游标）的会话，取 limit 条。
func paginate(starts []conversationStart, order Order, cursor *Cursor, limit int) ([]string, *Cursor) {
	asc := order == OrderAsc
	less := func(a, b conversationStart) bool {
		if a.startUs != b.startUs {
			return a.startUs < b.startUs
		}
		return a.id < b.id
	}
	sort.Slice(starts, func(i, j int) bool {
		if asc {
			return less(starts[i], starts[j])
		}
		return less(starts[j], starts[i])
	})

	var c conversationStart
	if cursor != nil {
		c = conversationStart{id: cursor.ConversationID, startUs: cursor.StartUs}
	}
	ids := make([]string, 0, limit)
	var last conversationStart
	hasMore := false
	for _, s := range starts {
		if cursor != nil && ((asc && !less(c, s)) || (!asc && !less(s, c))) {
			continue
		}
		if len(ids) == limit {
			hasMore = true
			break
		}
		ids = append(ids, s.id)
		last = s
	}
	if !hasMore {
		return ids, nil
	}
	return ids, &Cursor{StartUs: last.startUs, ConversationID: last.id}
}

func toInterfaces(values []string) []interface{} {
	out := make([]interface{}, len(values))
	for i, v := range values {
		out[i] = v
	}
	return out
}
