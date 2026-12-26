package router

import (
	"encoding/json"
	"fmt"
	"net/http"
	netUrl "net/url"
	"sort"
	"strconv"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/pkg/observe"
	"github.com/gin-gonic/gin"
	ui "github.com/jaegertracing/jaeger/model/json"
	"github.com/prometheus/common/model"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

// ===== 变量/常量定义 =====

// ===== struct 定义 =====

// frontendViewInfo 记录一个页面视图的时间范围信息
type frontendViewInfo struct {
	id        string
	name      string
	url       string
	raw       string // 原始日志JSON字符串
	created   bool   // 标记该view的span是否已创建
	startTime uint64
	endTime   uint64
}

// frontendActionInfo 记录一个用户操作的时间范围信息
type frontendActionInfo struct {
	id         string
	name       string
	actionType string
	targetName string
	viewId     string // action归属的view id
	raw        string // 原始日志JSON字符串
	startTime  uint64
	endTime    uint64
}

// FrontendTraceLogQuery 前端日志查询参数
type FrontendTraceLogQuery struct {
	Namespace   string `form:"namespace"`
	ServiceName string `form:"service_name"`
	SessionId   string `form:"trace_id"`
	StartTime   int64  `form:"start_time"`
	EndTime     int64  `form:"end_time"`
}

	// FrontendLogItem 前端日志条目的结构化表示（同时兼容标准 OTel Event 与历史 tags.* 字段）
type FrontendLogItem struct {
	SpanId      string `json:"span_id"`
	Time        string `json:"_time"`
	Msg         string `json:"_msg"`
	ScopeName   string `json:"scope.name"`
	ServiceName string `json:"service.name"`
	Severity    string `json:"severity"`
	EventName   string `json:"event.name"`

	// tags 字段（使用map存储动态tag及标准 OTel 属性）
	Tags    map[string]interface{} `json:"-"`
	rawJSON string                 // 原始日志JSON字符串
}

type FrontendTraceQueryParameters struct {
	Namespace   string      `json:"namespace"`
	ServiceName string      `json:"service_name"`
	Tags        []TagValues `json:"tags"`
	StartTime   int64       `json:"start_time"`
	EndTime     int64       `json:"end_time"`
	DurationGte uint64      `json:"duration_gte"`
	DurationLte uint64      `json:"duration_lte"`
	Limit       int32       `json:"limit"`
	Cursor      string      `json:"cursor"`
	Url         string      `json:"url"`
	SessionType string      `json:"session_type"`
	Uid         string      `json:"uid"`
	TraceId     string      `json:"trace_id"`
}

// FrontendTraceIndexRequest 前端trace索引查询请求参数
type FrontendTraceIndexRequest struct {
	TraceIds    []string `json:"trace_ids"`
	Namespace   string   `json:"namespace"`
	ServiceName string   `json:"service_name"`
	StartTime   int64    `json:"start_time"`
	EndTime     int64    `json:"end_time"`
}

// FrontendSessionIndex 前端session索引信息
type FrontendSessionIndex struct {
	Id            string `json:"id"`
	Duration      string `json:"duration"`
	CountView     int    `json:"count_view"`
	CountError    int    `json:"count_error"`
	CountAction   int    `json:"count_action"`
	StartView     string `json:"start_view"`
	EndView       string `json:"end_view"`
	StartTime     string `json:"start_time"`
	CountResource int    `json:"count_resource"`
	Uid           string `json:"uid"`
}

// FrontendUvStatsRequest 前端UV统计请求参数
type FrontendUvStatsRequest struct {
	Namespace   string `form:"namespace"`
	ServiceName string `form:"service_name"`
	StartTime   int64  `form:"start_time"`
	EndTime     int64  `form:"end_time"`
}

// ===== 公有方法定义 =====

func (rt *Router) frontendSessionIds(c *gin.Context) {
	var parameters FrontendTraceQueryParameters
	ginx.BindJSON(c, &parameters)

	if parameters.Namespace == "" {
		parameters.Namespace = "prod"
	}
	logger.Infof("frontendSessionIds request params: %+v", parameters)

	if parameters.Limit == 0 {
		parameters.Limit = 100
	}

	if parameters.StartTime == 0 || parameters.EndTime == 0 {
		parameters.StartTime, parameters.EndTime = defaultTimeRange(parameters.StartTime, parameters.EndTime)
	}

	// 构建日志查询语句：根据session_type过滤日志条目来获取session id列表
	query := fmt.Sprintf("{service.namespace=\"%s\"}", parameters.Namespace)
	if parameters.ServiceName != "" {
		query = fmt.Sprintf("{service.namespace=\"%s\",service.name=\"%s\"}", parameters.Namespace, parameters.ServiceName)
	}

	if parameters.SessionType != "" {
		query = fmt.Sprintf("%s | %s", query, buildSessionTypeFilter(parameters.SessionType))
	}
	if parameters.TraceId != "" {
		query = fmt.Sprintf("%s | trace_id:=\"%s\"", query, parameters.TraceId)
	}
	if parameters.Url != "" {
		query = fmt.Sprintf(`%s | (url.path:"%s" or tags.url:"%s")`, query, parameters.Url, parameters.Url)
	}
	if parameters.Uid != "" {
		query = fmt.Sprintf(`%s | (user.id:="%s" or tags.uid:="%s")`, query, parameters.Uid, parameters.Uid)
	}
	if parameters.DurationGte > 0 {
		query = fmt.Sprintf(`%s | (duration_ms:>=%d or tags.duration:>=%d)`, query, parameters.DurationGte, parameters.DurationGte)
	}
	if parameters.DurationLte > 0 {
		query = fmt.Sprintf(`%s | (duration_ms:<=%d or tags.duration:<=%d)`, query, parameters.DurationLte, parameters.DurationLte)
	}

	// 过滤pv类型
	query = fmt.Sprintf("%s | not scope.name:=\"pv\"", query)

	// tags过滤：遍历tags数组，将每个tag的name和values拼接为过滤条件
	for _, tag := range parameters.Tags {
		if tag.Name == "" || len(tag.Values) == 0 {
			continue
		}
		var conditions []string
		for _, v := range tag.Values {
			conditions = append(conditions, fmt.Sprintf("%s:=\"%s\"", tag.Name, v))
		}
		tagFilter := strings.Join(conditions, " or ")
		query = fmt.Sprintf("%s | %s", query, tagFilter)
	}

	// field_values 接口不支持 offset 分页，一次性拉取去重值，在客户端做分页截断
	// Configured via frontend.trace.field.values.limit, default 200
	fieldValuesLimit := rt.ApolloProperties.FrontendTraceSessionIdLimit
	if fieldValuesLimit <= 0 {
		fieldValuesLimit = 200
	}

	// 优先读取标准 OTel 字段 session.id，兼容历史 tags.session.id
	allSessionIds, err := rt.fetchFrontendFieldValuesMerged(query, []string{"session.id", "tags.session.id"}, fieldValuesLimit, parameters.StartTime, parameters.EndTime)
	if err != nil {
		logger.Errorf("sessionIds GetLogFieldValues error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	// 解析cursor为offset，在客户端对去重后的列表做分页截断
	offset := 0
	if parameters.Cursor != "" {
		if parsedOffset, err := strconv.Atoi(parameters.Cursor); err == nil && parsedOffset > 0 {
			offset = parsedOffset
		}
	}

	// 客户端分页：从 offset 位置截取 limit 条
	end := offset + int(parameters.Limit)
	if end > len(allSessionIds) {
		end = len(allSessionIds)
	}
	if offset > len(allSessionIds) {
		offset = len(allSessionIds)
	}
	sessionIds := allSessionIds[offset:end]

	// cursor：如果截取后还有剩余数据，返回下一页的offset
	cursor := ""
	if end < len(allSessionIds) {
		cursor = fmt.Sprintf("%d", end)
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": gin.H{
			"trace_ids": sessionIds,
			"cursor":    cursor,
		},
		"msg": "success",
	})
}

func (rt *Router) frontendTraceData(c *gin.Context) {
	var q FrontendTraceLogQuery
	if err := c.ShouldBindQuery(&q); err != nil {
		sendClientErrorResponse(c, 400, err.Error())
		return
	}
	if q.Namespace == "" {
		q.Namespace = "prod"
	}
	logger.Infof("frontendTraceData request params: %v", q)

	start := q.StartTime
	end := q.EndTime
	if q.StartTime == 0 || q.EndTime == 0 {
		start, end = defaultTimeRange(q.StartTime, q.EndTime)
	}

	// 构建日志查询语句，同时兼容标准 OTel session.id 与历史 tags.session.id
	streamSel := fmt.Sprintf(`{service.namespace="%s"}`, q.Namespace)
	if q.ServiceName != "" {
		streamSel = fmt.Sprintf(`{service.namespace="%s",service.name="%s"}`, q.Namespace, q.ServiceName)
	}
	query := fmt.Sprintf(`%s (session.id:="%s" or tags.session.id:="%s") not scope.name:="pv"`, streamSel, q.SessionId, q.SessionId)

	formParams := netUrl.Values{}
	formParams.Add("query", query)
	formParams.Add("limit", "1000")
	formParams.Add("start", fmt.Sprintf("%d", start))
	formParams.Add("end", fmt.Sprintf("%d", end))

	logger.Infof("frontendTraceData formParams: %v", formParams)

	api := "/v1/api_server/log/query"

	// 使用FetchWebFluxLogStream获取解析后的日志数据
	logData, err := rt.ObservDataServerClient.FetchWebFluxLogStream(api, formParams, c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceData FetchWebFluxLogStream error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	// 将日志数据转换为ui.Trace调用链时序格式
	traceData := convertFrontendLogsToTrace(logData, q.SessionId)

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": traceData,
		"msg":  "success",
	})
}

func (rt *Router) frontendTraceIndex(c *gin.Context) {
	var req FrontendTraceIndexRequest
	ginx.BindJSON(c, &req)

	if len(req.TraceIds) == 0 {
		c.JSON(http.StatusOK, gin.H{
			"code":     0,
			"msg":      "success",
			"sessions": map[string]*FrontendSessionIndex{},
		})
		return
	}

	if req.Namespace == "" {
		req.Namespace = "prod"
	}

	start := req.StartTime
	end := req.EndTime
	if start == 0 || end == 0 {
		start, end = defaultTimeRange(start, end)
	}

	// 过滤空值
	var validIds []string
	for _, id := range req.TraceIds {
		if id != "" {
			validIds = append(validIds, id)
		}
	}
	if len(validIds) == 0 {
		c.JSON(http.StatusOK, gin.H{
			"code":     0,
			"msg":      "success",
			"sessions": map[string]*FrontendSessionIndex{},
		})
		return
	}

	// 初始化所有session的默认索引
	sessions := make(map[string]*FrontendSessionIndex)
	for _, id := range validIds {
		sessions[id] = &FrontendSessionIndex{Id: id, Duration: "0", CountView: 0, CountError: 0, CountAction: 0, CountResource: 0}
	}

	// 使用 stats_vector_query 批量获取各维度的 count 统计（服务端聚合，性能更优）
	rt.fillSessionCountsByStats(c, sessions, validIds, req, start, end)
	// 少量日志查询：仅拉取 session 类型的 view 和 session 元数据条目
	// 用于获取 duration、start_time、uid、start_view、end_view
	rt.fillSessionTimeViews(c, sessions, validIds, req, start, end)

	c.JSON(http.StatusOK, gin.H{
		"code":     0,
		"msg":      "success",
		"sessions": sessions,
	})
}



func (rt *Router) frontendUvStats(c *gin.Context) {
	var req FrontendUvStatsRequest
	if err := c.ShouldBindQuery(&req); err != nil {
		sendClientErrorResponse(c, 400, err.Error())
		return
	}

	if req.Namespace == "" {
		req.Namespace = "prod"
	}

	if req.StartTime == 0 || req.EndTime == 0 {
		req.StartTime, req.EndTime = defaultTimeRange(req.StartTime, req.EndTime)
	}

	//logger.Infof("frontendUvStats request params: %+v", req)


	// 优先按标准 OTel browser.page_view + client.id 统计 UV，兼容历史 tags.type=pv + tags.aid
	streamSel := fmt.Sprintf(`{service.namespace="%s"}`, req.Namespace)
	if req.ServiceName != "" {
		streamSel = fmt.Sprintf(`{service.namespace="%s",service.name="%s"}`, req.Namespace, req.ServiceName)
	}
	otelValues, err := rt.fetchFrontendFieldValues(fmt.Sprintf(`%s event.name:="browser.page_view"`, streamSel), "client.id", 10000, req.StartTime, req.EndTime)
	if err != nil {
		logger.Errorf("frontendUvStats GetLogFieldValues(otel) error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
	uvCount := int64(len(otelValues))
	if uvCount == 0 {
		legacyValues, legacyErr := rt.fetchFrontendFieldValues(fmt.Sprintf(`%s tags.type:="pv"`, streamSel), "tags.aid", 10000, req.StartTime, req.EndTime)
		if legacyErr == nil {
			uvCount = int64(len(legacyValues))
		}
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": uvCount,
		"msg": "success",
	})
}

// ===== 内部私有方法（OTel 字段解析辅助方法位于 router_frontend_trace_otel.go） =====

// convertFrontendLogsToTrace 将前端日志数据转换为ui.Trace调用链时序格式
// 调用链路层级关系：
// - session span: 根span，代表整个session会话
// - view span: session的子span，代表页面视图，通过tags.session.id关联session，按时间从先到后排序
// - action span: view的子span，代表用户操作，通过tags.view中的id字段与view关联，按时间从先到后排序
// - resource/error等其他span: 根据其tags.view中的id归属到对应的view下（有action则归属action，否则归属view）
func convertFrontendLogsToTrace(logData []observe.LogDataResp, sessionId string) *ui.Trace {
	emptyTrace := &ui.Trace{
		TraceID:   ui.TraceID(sessionId),
		Spans:     []ui.Span{},
		Processes: map[ui.ProcessID]ui.Process{},
		Warnings:  []string{},
	}

	if len(logData) == 0 {
		return emptyTrace
	}

	// 1. 解析日志条目
	logItems := parseLogItems(logData)
	if len(logItems) == 0 {
		return emptyTrace
	}

	// 2. 按时间排序日志条目
	sort.Slice(logItems, func(i, j int) bool {
		return logItems[i].Time < logItems[j].Time
	})

	// 3. 分类收集session、view、action日志条目（同时兼容标准 OTel Event 与历史格式）
	var sessionItems, viewItems, actionItems, otherItems []*FrontendLogItem
	for _, item := range logItems {
		switch item.classifyFrontendEvent() {
		case "session":
			sessionItems = append(sessionItems, item)
		case "view":
			viewItems = append(viewItems, item)
		case "action":
			actionItems = append(actionItems, item)
		default:
			otherItems = append(otherItems, item)
		}
	}

	// 4. 计算session的时间范围
	firstTimeMs := parseTimeToMicros(logItems[0].Time)
	lastTimeMs := parseTimeToMicros(logItems[len(logItems)-1].Time)

	// 5. 构建spans
	var spans []ui.Span

	// 5.1 创建session根span
	sessionRawJSON := ""
	if len(sessionItems) > 0 {
		sessionRawJSON = sessionItems[0].rawJSON
	}
	sessionDuration := lastTimeMs - firstTimeMs
	if sessionDuration == 0 {
		sessionDuration = 1000
	}
	sessionSpan := ui.Span{
		TraceID:       ui.TraceID(sessionId),
		SpanID:        ui.SpanID(sessionId),
		OperationName: "SESSION",
		StartTime:     firstTimeMs,
		Duration:      sessionDuration,
		Tags:          rawJSONToKeyValues(sessionRawJSON),
		ProcessID:     "p1",
	}
	spans = append(spans, sessionSpan)

	// 5.2 创建view spans
	viewMap := buildViewMapAndSpans(viewItems, sessionId, lastTimeMs, &spans)

	// 5.3 创建action spans
	actionMap := buildActionMap(actionItems)

	sortedActions := make([]*frontendActionInfo, 0, len(actionMap))
	for _, ai := range actionMap {
		sortedActions = append(sortedActions, ai)
	}
	sort.Slice(sortedActions, func(i, j int) bool {
		return sortedActions[i].startTime < sortedActions[j].startTime
	})

	for _, ai := range sortedActions {
		actionDuration := ai.endTime - ai.startTime
		if actionDuration == 0 {
			actionDuration = 1000
		}
		parentSpanID := ui.SpanID(sessionId)
		if ai.viewId != "" {
			if _, viewExists := viewMap[ai.viewId]; viewExists {
				parentSpanID = ui.SpanID(ai.viewId)
			}
		}
		actionSpan := ui.Span{
			TraceID: ui.TraceID(sessionId),
			SpanID:  ui.SpanID(ai.id),
			References: []ui.Reference{
				{
					RefType: ui.ChildOf,
					TraceID: ui.TraceID(sessionId),
					SpanID:  parentSpanID,
				},
			},
			OperationName: fmt.Sprintf("ACTION: %s %s", ai.actionType, ai.name),
			StartTime:     ai.startTime,
			Duration:      actionDuration,
			Tags:          rawJSONToKeyValues(ai.raw),
			ProcessID:     "p1",
		}
		spans = append(spans, actionSpan)
	}

	// 5.4 为非session类型的日志条目（api、error、pagePerformance等）创建span
	for _, item := range otherItems {
		span := buildSpanFromLogItem(item, sessionId, viewMap, actionMap)
		if span != nil {
			spans = append(spans, *span)
		}
	}

	// 6. 构建process信息
	serviceName := logItems[0].ServiceName
	if serviceName == "" {
		serviceName = "unknown-frontend"
	}
	processes := map[ui.ProcessID]ui.Process{
		"p1": {
			ServiceName: serviceName,
			Tags:        []ui.KeyValue{},
		},
	}

	return &ui.Trace{
		TraceID:   ui.TraceID(sessionId),
		Spans:     spans,
		Processes: processes,
		Warnings:  []string{},
	}
}

// buildViewMapAndSpans 构建view映射并创建view spans
func buildViewMapAndSpans(viewItems []*FrontendLogItem, sessionId string, lastTimeMs uint64, spans *[]ui.Span) map[string]*frontendViewInfo {
	viewMap := make(map[string]*frontendViewInfo)
	for i, item := range viewItems {
		viewId := item.getViewId()
		if viewId == "" {
			continue
		}
		if _, exists := viewMap[viewId]; exists {
			continue
		}

		viewStart := parseTimeToMicros(item.Time)
		var viewEnd uint64
		if i+1 < len(viewItems) {
			viewEnd = parseTimeToMicros(viewItems[i+1].Time)
		} else {
			viewEnd = lastTimeMs
		}
		if viewEnd <= viewStart {
			viewEnd = viewStart + 1000
		}

		viewMap[viewId] = &frontendViewInfo{
			id:        viewId,
			name:      item.getViewName(),
			url:       item.getViewUrl(),
			raw:       item.rawJSON,
			startTime: viewStart,
			endTime:   viewEnd,
		}
	}

	// 按时间顺序创建view spans
	for _, item := range viewItems {
		viewId := item.getViewId()
		if viewId == "" {
			continue
		}
		vi, ok := viewMap[viewId]
		if !ok || vi.created {
			continue
		}

		viewDuration := vi.endTime - vi.startTime
		if viewDuration == 0 {
			viewDuration = 1000
		}
		viewSpan := ui.Span{
			TraceID: ui.TraceID(sessionId),
			SpanID:  ui.SpanID(viewId),
			References: []ui.Reference{
				{
					RefType: ui.ChildOf,
					TraceID: ui.TraceID(sessionId),
					SpanID:  ui.SpanID(sessionId),
				},
			},
			OperationName: fmt.Sprintf("VIEW: %s %s", vi.name, vi.url),
			StartTime:     vi.startTime,
			Duration:      viewDuration,
			Tags:          rawJSONToKeyValues(vi.raw),
			ProcessID:     "p1",
		}
		*spans = append(*spans, viewSpan)
		vi.created = true
	}

	return viewMap
}

// buildActionMap 构建action映射
func buildActionMap(actionItems []*FrontendLogItem) map[string]*frontendActionInfo {
	actionMap := make(map[string]*frontendActionInfo)
	for _, item := range actionItems {
		actionId := item.getActionId()
		if actionId == "" {
			continue
		}
		timeMicros := parseTimeToMicros(item.Time)
		actionViewId := item.getViewId()

		if ai, exists := actionMap[actionId]; exists {
			if timeMicros < ai.startTime {
				ai.startTime = timeMicros
			}
			if timeMicros > ai.endTime {
				ai.endTime = timeMicros
			}
			continue
		}
		actionMap[actionId] = &frontendActionInfo{
			id:         actionId,
			name:       item.getActionName(),
			actionType: item.getActionType(),
			targetName: item.getActionTargetName(),
			viewId:     actionViewId,
			raw:        item.rawJSON,
			startTime:  timeMicros,
			endTime:    timeMicros,
		}
	}
	return actionMap
}

// buildSpanFromLogItem 根据日志条目类型构建对应的span
// 归属规则：通过tags.view.id归属到对应的view下
func buildSpanFromLogItem(item *FrontendLogItem, sessionId string, viewMap map[string]*frontendViewInfo, actionMap map[string]*frontendActionInfo) *ui.Span {
	traceID := ui.TraceID(sessionId)
	spanID := ui.SpanID(item.SpanId)
	startTime := parseTimeToMicros(item.Time)
	duration := uint64(item.getDurationMs()) * 1000
	if duration == 0 {
		duration = 1000
	}

	parentSpanID := determineParentSpanID(item, sessionId, viewMap, actionMap)
	operationName := item.spanOperationName()

	return &ui.Span{
		TraceID: traceID,
		SpanID:  spanID,
		References: []ui.Reference{
			{
				RefType: ui.ChildOf,
				TraceID: traceID,
				SpanID:  parentSpanID,
			},
		},
		OperationName: operationName,
		StartTime:     startTime,
		Duration:      duration,
		Tags:          rawJSONToKeyValues(item.rawJSON),
		ProcessID:     "p1",
	}
}

// determineParentSpanID 根据tags.view.id确定span的父级
// 规则：1. 优先action归属 2. 其次view归属 3. 兜底session
func determineParentSpanID(item *FrontendLogItem, sessionId string, viewMap map[string]*frontendViewInfo, actionMap map[string]*frontendActionInfo) ui.SpanID {
	if actionId := item.getActionId(); actionId != "" {
		if _, ok := actionMap[actionId]; ok {
			return ui.SpanID(actionId)
		}
	}
	if viewId := item.getViewId(); viewId != "" {
		if _, ok := viewMap[viewId]; ok {
			return ui.SpanID(viewId)
		}
	}
	return ui.SpanID(sessionId)
}

// parseLogItems 将日志数据解析为FrontendLogItem列表
func parseLogItems(logData []observe.LogDataResp) []*FrontendLogItem {
	logItems := make([]*FrontendLogItem, 0, len(logData))
	for _, ld := range logData {
		logBytes, err := json.Marshal(ld.Log)
		if err != nil {
			logger.Errorf("marshal log data error: %v", err)
			continue
		}
		var item FrontendLogItem
		if err := json.Unmarshal(logBytes, &item); err != nil {
			logger.Errorf("unmarshal log item error: %v", err)
			continue
		}
		logItems = append(logItems, &item)
	}
	return logItems
}

// rawJSONToKeyValues 将原始日志JSON字符串展开为[]ui.KeyValue
func rawJSONToKeyValues(rawJSON string) []ui.KeyValue {
	var raw map[string]interface{}
	if err := json.Unmarshal([]byte(rawJSON), &raw); err != nil {
		return []ui.KeyValue{}
	}
	tags := make([]ui.KeyValue, 0, len(raw))
	for k, v := range raw {
		var strVal string
		switch val := v.(type) {
		case string:
			strVal = val
		case nil:
			strVal = ""
		default:
			if b, err := json.Marshal(val); err == nil {
				strVal = string(b)
			} else {
				strVal = fmt.Sprintf("%v", val)
			}
		}
		tags = append(tags, ui.KeyValue{Key: k, Type: ui.StringType, Value: strVal})
	}
	return tags
}

// parseTimeToMicros 将时间字符串（毫秒）解析为微秒时间戳
func parseTimeToMicros(timeStr string) uint64 {
	if ms, err := strconv.ParseUint(timeStr, 10, 64); err == nil {
		return ms * 1000
	}
	return 0
}

func defaultTimeRange(start, end int64) (int64, int64) {
	now := time.Now().Unix()
	if start == 0 {
		start = now - 1800*6
	}
	if end == 0 {
		end = now
	}
	return start * 1000, end * 1000
}

// buildSessionIndexes 从日志数据中按sessionId分组构建session索引信息
func buildSessionIndexes(logData []observe.LogDataResp, sessionIds []string) map[string]*FrontendSessionIndex {
	sessions := make(map[string]*FrontendSessionIndex)
	for _, sessionId := range sessionIds {
		sessions[sessionId] = &FrontendSessionIndex{Id: sessionId}
	}

	if len(logData) == 0 {
		return sessions
	}

	logItems := parseLogItems(logData)
	if len(logItems) == 0 {
		return sessions
	}

	// 按sessionId分组
	groupedItems := make(map[string][]*FrontendLogItem)
	for _, item := range logItems {
		if sid := item.tagString("session.id"); sid != "" {
			groupedItems[sid] = append(groupedItems[sid], item)
		}
	}

	for _, sessionId := range sessionIds {
		items, ok := groupedItems[sessionId]
		if !ok || len(items) == 0 {
			continue
		}
		sort.Slice(items, func(i, j int) bool {
			return items[i].Time < items[j].Time
		})
		if index := buildSessionIndexFromItems(items, sessionId); index != nil {
			sessions[sessionId] = index
		}
	}

	return sessions
}

// buildSessionIndexFromItems 从已解析和排序的日志条目中构建session索引信息
func buildSessionIndexFromItems(logItems []*FrontendLogItem, sessionId string) *FrontendSessionIndex {
	if len(logItems) == 0 {
		return nil
	}

	index := &FrontendSessionIndex{Id: sessionId}

	firstTimeMicros := parseTimeToMicros(logItems[0].Time)
	lastTimeMicros := parseTimeToMicros(logItems[len(logItems)-1].Time)
	index.Duration = fmt.Sprintf("%d", (lastTimeMicros-firstTimeMicros)/1000)
	index.StartTime = fmt.Sprintf("%d", firstTimeMicros/1000)

	var viewOrder []string
	viewNameMap := make(map[string]string)

	for _, item := range logItems {
		if uid := item.getUid(); uid != "" && index.Uid == "" {
			index.Uid = uid
		}

		switch item.classifyFrontendEvent() {
		case "view":
			index.CountView++
			if viewId := item.getViewId(); viewId != "" {
				if _, exists := viewNameMap[viewId]; !exists {
					viewOrder = append(viewOrder, viewId)
					viewNameMap[viewId] = item.getViewName()
				}
			}
		case "action":
			index.CountAction++
		default:
			if item.isResourceOrApiEvent() {
				index.CountResource++
			}
		}

		if item.isErrorEvent() {
			index.CountError++
		}
	}

	if len(viewOrder) > 0 {
		index.StartView = viewNameMap[viewOrder[0]]
		index.EndView = viewNameMap[viewOrder[len(viewOrder)-1]]
	}

	return index
}

// buildTimeRangeForStats 构建 stats_vector_query 所需的 _time 条件
func buildTimeRangeForStats(startMs, endMs int64) string {
	startUTC := time.UnixMilli(startMs).UTC().Format("2006-01-02T15:04:05.000Z")
	endUTC := time.UnixMilli(endMs).UTC().Format("2006-01-02T15:04:05.000Z")
	return fmt.Sprintf("_time:[%s,%s]", startUTC, endUTC)
}

// buildSessionFilterForStats 构建多值OR查询条件用于 stats_vector_query（同时兼容标准 OTel session.id 与历史 tags.session.id）
func buildSessionFilterForStats(sessionIds []string) string {
	conditions := make([]string, 0, len(sessionIds)*2)
	for _, id := range sessionIds {
		conditions = append(conditions, fmt.Sprintf(`session.id:="%s"`, id), fmt.Sprintf(`tags.session.id:="%s"`, id))
	}
	return strings.Join(conditions, " or ")
}

// fillSessionCountsByStats 使用 stats_vector_query 批量获取各维度的 count 统计
func (rt *Router) fillSessionCountsByStats(c *gin.Context, sessions map[string]*FrontendSessionIndex, sessionIds []string, req FrontendTraceIndexRequest, startMs, endMs int64) {
	timeRange := buildTimeRangeForStats(startMs, endMs)
	sessionFilter := buildSessionFilterForStats(sessionIds)
	baseFilter := fmt.Sprintf(`%s service.namespace:="%s"`, timeRange, req.Namespace)
	if req.ServiceName != "" {
		baseFilter = fmt.Sprintf(`%s service.name:="%s"`, baseFilter, req.ServiceName)
	} else {
		baseFilter = fmt.Sprintf(`%s service.name:~".*"`, baseFilter)
	}

	type countQuery struct {
		fieldName string
		extraCond string
	}

	queries := []countQuery{
		{fieldName: "count_view", extraCond: `(event.name:="browser.page_view" or (scope.name:="session" tags.session_type:="view"))`},
		{fieldName: "count_action", extraCond: `(event.name:="browser.user_interaction" or (scope.name:="session" tags.session_type:="action"))`},
		{fieldName: "count_resource", extraCond: `(event.name:="browser.http" or event.name:="browser.resource" or scope.name:="api")`},
		{fieldName: "count_error", extraCond: `(event.name:="exception" or severity:="ERROR" or severity_text:="ERROR" or tags.level:~"error")`},
	}

	for _, q := range queries {
		for _, groupField := range []string{"session.id", "tags.session.id"} {
			fullQuery := fmt.Sprintf(`%s %s (%s) | stats by (%s) count() as hitlogs`, baseFilter, q.extraCond, sessionFilter, groupField)
			val, err := rt.ObservDataServerClient.FetchLogStat(fullQuery)
			if err != nil {
				logger.Errorf("frontendTraceIndex FetchLogStat [%s/%s] error: %v", q.fieldName, groupField, err)
				continue
			}
			vector, ok := val.(model.Vector)
			if !ok {
				continue
			}
			applySessionStatsVector(sessions, q.fieldName, vector, groupField)
		}
	}
}

// fillSessionTimeViews 使用少量日志查询填充 duration、start_time、uid、start_view、end_view
func (rt *Router) fillSessionTimeViews(c *gin.Context, sessions map[string]*FrontendSessionIndex, sessionIds []string, req FrontendTraceIndexRequest, startMs, endMs int64) {
	sessionFilter := buildSessionFilterForStats(sessionIds)
	streamSelector := fmt.Sprintf(`{service.namespace="%s"}`, req.Namespace)
	if req.ServiceName != "" {
		streamSelector = fmt.Sprintf(`{service.namespace="%s",service.name="%s"}`, req.Namespace, req.ServiceName)
	}

	buildQueryParams := func(query string, limit string, sortType string) netUrl.Values {
		p := netUrl.Values{}
		p.Add("query", query)
		p.Add("offset", "0")
		p.Add("limit", limit)
		p.Add("start", fmt.Sprintf("%d", startMs))
		p.Add("end", fmt.Sprintf("%d", endMs))
		p.Add("sortType", sortType)
		return p
	}

	// 查询 view 条目（兼容标准 OTel browser.page_view 与历史 session/view）
	viewQuery := fmt.Sprintf(`%s (%s) (event.name:="browser.page_view" or (scope.name:="session" tags.session_type:="view"))`, streamSelector, sessionFilter)
	viewData, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", buildQueryParams(viewQuery, "1000", "0"), c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceIndex FetchWebFluxLogStream for views error: %v", err)
	}

	// 查询 session 元数据条目
	sessionQuery := fmt.Sprintf(`%s (%s) (event.name:="session.start" or (scope.name:="session" tags.session_type:="session"))`, streamSelector, sessionFilter)
	sessionMetaData, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", buildQueryParams(sessionQuery, "500", "0"), c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceIndex FetchWebFluxLogStream for session metadata error: %v", err)
	}

	// 查询最新非 pv 事件条目，确保最后一个 API/Action 时间戳纳入总耗时，与详情抽屉一致
	latestQuery := fmt.Sprintf(`%s (%s) not scope.name:="pv"`, streamSelector, sessionFilter)
	latestData, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", buildQueryParams(latestQuery, "200", "1"), c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceIndex FetchWebFluxLogStream for latest events error: %v", err)
	}

	// 解析日志条目
	type sessionLogEntry struct {
		sessionId string
		time      string
		uid       string
		viewId    string
		viewName  string
		isView    bool
		isSession bool
	}

	var allEntries []sessionLogEntry
	appendLogEntries := func(rows []observe.LogDataResp, isView, isSession bool) {
		for _, ld := range rows {
			logBytes, mErr := json.Marshal(ld.Log)
			if mErr != nil {
				continue
			}
			var item FrontendLogItem
			if uErr := json.Unmarshal(logBytes, &item); uErr != nil {
				continue
			}
			if sid := item.getSessionId(); sid != "" {
				allEntries = append(allEntries, sessionLogEntry{
					sessionId: sid,
					time:      item.Time,
					uid:       item.getUid(),
					viewId:    item.getViewId(),
					viewName:  item.getViewName(),
					isView:    isView,
					isSession: isSession,
				})
			}
		}
	}
	appendLogEntries(sessionMetaData, false, true)
	appendLogEntries(viewData, true, false)
	appendLogEntries(latestData, false, false)

	// 按 sessionId 分组处理
	type sessionAggregate struct {
		uid       string
		firstTime uint64
		lastTime  uint64
		viewOrder []string
		viewNames map[string]string
	}

	aggregates := make(map[string]*sessionAggregate)
	for _, entry := range allEntries {
		agg, exists := aggregates[entry.sessionId]
		if !exists {
			agg = &sessionAggregate{viewNames: make(map[string]string)}
			aggregates[entry.sessionId] = agg
		}

		if entry.uid != "" && agg.uid == "" {
			agg.uid = entry.uid
		}

		if timeMicros := parseTimeToMicros(entry.time); timeMicros > 0 {
			if agg.firstTime == 0 || timeMicros < agg.firstTime {
				agg.firstTime = timeMicros
			}
			if timeMicros > agg.lastTime {
				agg.lastTime = timeMicros
			}
		}

		if entry.isView && entry.viewId != "" {
			if _, exists := agg.viewNames[entry.viewId]; !exists {
				agg.viewOrder = append(agg.viewOrder, entry.viewId)
				agg.viewNames[entry.viewId] = entry.viewName
			}
		}
	}

	for sessionId, agg := range aggregates {
		idx, exists := sessions[sessionId]
		if !exists {
			continue
		}

		if agg.uid != "" {
			idx.Uid = agg.uid
		}

		if agg.firstTime > 0 {
			idx.StartTime = fmt.Sprintf("%d", agg.firstTime/1000)
			if agg.lastTime > agg.firstTime {
				idx.Duration = fmt.Sprintf("%d", (agg.lastTime-agg.firstTime)/1000)
			}
		}

		if len(agg.viewOrder) > 0 {
			idx.StartView = agg.viewNames[agg.viewOrder[0]]
			idx.EndView = agg.viewNames[agg.viewOrder[len(agg.viewOrder)-1]]
		}
	}
}