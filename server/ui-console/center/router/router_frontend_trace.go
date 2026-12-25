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

// FrontendLogItem 前端日志条目的结构化表示
type FrontendLogItem struct {
	SpanId      string `json:"span_id"`
	Time        string `json:"_time"`
	Msg         string `json:"_msg"`
	ScopeName   string `json:"scope.name"`
	ServiceName string `json:"service.name"`
	Severity    string `json:"severity"`

	// tags 字段（使用map存储动态tag）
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
		query = fmt.Sprintf("%s | tags.session_type:=\"%s\"", query, parameters.SessionType)
	}
	if parameters.TraceId != "" {
		query = fmt.Sprintf("%s | trace_id:=\"%s\"", query, parameters.TraceId)
	}
	if parameters.Url != "" {
		query = fmt.Sprintf("%s | tags.url:\"%s\"", query, parameters.Url)
	}
	if parameters.Uid != "" {
		query = fmt.Sprintf("%s | tags.uid:=\"%s\"", query, parameters.Uid)
	}
	if parameters.DurationGte > 0 {
		query = fmt.Sprintf("%s | tags.duration:>=%d", query, parameters.DurationGte)
	}
	if parameters.DurationLte > 0 {
		query = fmt.Sprintf("%s | tags.duration:<=%d", query, parameters.DurationLte)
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

	formParams := netUrl.Values{}
	formParams.Add("query", query)
	formParams.Add("field", "tags.session.id")
	formParams.Add("limit", fmt.Sprintf("%d", fieldValuesLimit))
	formParams.Add("start", fmt.Sprintf("%d", parameters.StartTime))
	formParams.Add("end", fmt.Sprintf("%d", parameters.EndTime))

	logger.Infof("frontendSessionIds query conditions: %v", formParams)

	api := "/v1/api_server/log/field_values"

	fieldValuesData, err := rt.ObservDataServerClient.GetLogFieldValues(api, formParams)
	if err != nil {
		logger.Errorf("sessionIds GetLogFieldValues error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	// 从field_values返回结果中提取全部session id列表（已由服务端去重）
	allSessionIds := make([]string, 0, len(fieldValuesData.Values))
	for _, item := range fieldValuesData.Values {
		if item.Value != "" {
			allSessionIds = append(allSessionIds, item.Value)
		}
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

	// 构建日志查询语句，通过session id过滤
	var query string
	if q.ServiceName != "" {
		query = fmt.Sprintf("{service.namespace=\"%s\",service.name=\"%s\"} | tags.session.id:=\"%s\"", q.Namespace, q.ServiceName, q.SessionId)
	} else {
		query = fmt.Sprintf("{service.namespace=\"%s\"} | tags.session.id:=\"%s\"", q.Namespace, q.SessionId)
	}

	// 过滤掉scope.name=pv的数据
	query = fmt.Sprintf("%s | not scope.name:=\"pv\"", query)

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


	// 使用 field_values 接口获取 tags.aid 的去重值列表，len(Values) 即为 UV 数
	// 比 stats_vector_query 更轻量：每个 item 只有 {value, hits}，不含完整 metric labels
	query := fmt.Sprintf("{service.namespace=\"%s\"}", req.Namespace)
	if req.ServiceName != "" {
		query = fmt.Sprintf("{service.namespace=\"%s\",service.name=\"%s\"}", req.Namespace, req.ServiceName)
	}
	query = fmt.Sprintf("%s | tags.type:=\"pv\"", query)

	formParams := netUrl.Values{}
	formParams.Add("query", query)
	formParams.Add("field", "tags.aid")
	formParams.Add("limit", "10000")
	formParams.Add("start", fmt.Sprintf("%d", req.StartTime))
	formParams.Add("end", fmt.Sprintf("%d", req.EndTime))

	//logger.Infof("frontendUvStats query conditions: %v", formParams)

	api := "/v1/api_server/log/field_values"

	fieldValuesData, err := rt.ObservDataServerClient.GetLogFieldValues(api, formParams)
	if err != nil {
		logger.Errorf("frontendUvStats GetLogFieldValues error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	// Values 已去重，长度即为 UV 数
	uvCount := int64(len(fieldValuesData.Values))

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": uvCount,
		"msg": "success",
	})
}

// ===== 内部私有方法 =====

// UnmarshalJSON 自定义反序列化，将 tags.* 前缀的字段提取到 Tags map 中
func (item *FrontendLogItem) UnmarshalJSON(data []byte) error {
	item.rawJSON = string(data)

	var raw map[string]interface{}
	if err := json.Unmarshal(data, &raw); err != nil {
		return err
	}

	if v, ok := raw["span_id"]; ok {
		item.SpanId = fmt.Sprintf("%v", v)
	}
	if v, ok := raw["_time"]; ok {
		item.Time = fmt.Sprintf("%v", v)
	}
	if v, ok := raw["_msg"]; ok {
		item.Msg = fmt.Sprintf("%v", v)
	}
	if v, ok := raw["scope.name"]; ok {
		item.ScopeName = fmt.Sprintf("%v", v)
	}
	if v, ok := raw["service.name"]; ok {
		item.ServiceName = fmt.Sprintf("%v", v)
	}
	if v, ok := raw["severity"]; ok {
		item.Severity = fmt.Sprintf("%v", v)
	}

	// 提取所有 tags.* 前缀字段
	item.Tags = make(map[string]interface{})
	for k, v := range raw {
		if strings.HasPrefix(k, "tags.") {
			tagKey := strings.TrimPrefix(k, "tags.")
			item.Tags[tagKey] = v
		}
	}

	return nil
}

// tagString 从 Tags map 中获取字符串值
func (item *FrontendLogItem) tagString(key string) string {
	if v, ok := item.Tags[key]; ok {
		return fmt.Sprintf("%v", v)
	}
	return ""
}

// tagInt64 从 Tags map 中获取int64值
func (item *FrontendLogItem) tagInt64(key string) int64 {
	if v, ok := item.Tags[key]; ok {
		if n, err := strconv.ParseInt(fmt.Sprintf("%v", v), 10, 64); err == nil {
			return n
		}
	}
	return 0
}

// parseTagJSON 解析 tags 中指定key的JSON字符串，返回解析后的map
func (item *FrontendLogItem) parseTagJSON(tagKey string) map[string]interface{} {
	raw := item.tagString(tagKey)
	if raw == "" {
		return nil
	}
	var result map[string]interface{}
	if err := json.Unmarshal([]byte(raw), &result); err != nil {
		return nil
	}
	return result
}

// getViewId 从 tags.view 中提取 view id
func (item *FrontendLogItem) getViewId() string {
	if view := item.parseTagJSON("view"); view != nil {
		if id, ok := view["id"]; ok {
			return fmt.Sprintf("%v", id)
		}
	}
	return ""
}

// getViewUrl 从 tags.view 中提取 view_url
func (item *FrontendLogItem) getViewUrl() string {
	if view := item.parseTagJSON("view"); view != nil {
		if u, ok := view["view_url"]; ok {
			return fmt.Sprintf("%v", u)
		}
	}
	return ""
}

// getViewName 从 tags.view 中提取 view_name
func (item *FrontendLogItem) getViewName() string {
	if view := item.parseTagJSON("view"); view != nil {
		if name, ok := view["view_name"]; ok {
			return fmt.Sprintf("%v", name)
		}
	}
	return ""
}

// getActionField 从 tags.action 中提取指定字段
func (item *FrontendLogItem) getActionField(field string) string {
	if action := item.parseTagJSON("action"); action != nil {
		if v, ok := action[field]; ok {
			return fmt.Sprintf("%v", v)
		}
	}
	return ""
}

// getActionId 从 tags.action 中提取 action id
func (item *FrontendLogItem) getActionId() string {
	return item.getActionField("id")
}

// getActionName 从 tags.action 中提取 action_name
func (item *FrontendLogItem) getActionName() string {
	return item.getActionField("action_name")
}

// getActionType 从 tags.action 中提取 action_type
func (item *FrontendLogItem) getActionType() string {
	return item.getActionField("action_type")
}

// getActionTargetName 从 tags.action 中提取 action_target_name
func (item *FrontendLogItem) getActionTargetName() string {
	return item.getActionField("action_target_name")
}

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

	// 3. 分类收集session、view、action日志条目
	var sessionItems, viewItems, actionItems, otherItems []*FrontendLogItem
	for _, item := range logItems {
		if item.ScopeName == "session" {
			switch item.tagString("session_type") {
			case "session":
				sessionItems = append(sessionItems, item)
			case "view":
				viewItems = append(viewItems, item)
			case "action":
				actionItems = append(actionItems, item)
			default:
				otherItems = append(otherItems, item)
			}
		} else {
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
	duration := uint64(item.tagInt64("duration")) * 1000
	if duration == 0 {
		duration = 1000
	}

	parentSpanID := determineParentSpanID(item, sessionId, viewMap, actionMap)
	operationName := fmt.Sprintf("%s: %s", item.ScopeName, item.Msg)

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
		sessionType := item.tagString("session_type")
		if uid := item.tagString("uid"); uid != "" && index.Uid == "" {
			index.Uid = uid
		}

		switch item.ScopeName {
		case "session":
			switch sessionType {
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
			}
		case "api":
			index.CountResource++
		}

		if strings.Contains(item.tagString("level"), "error") {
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

// buildSessionFilterForStats 构建多值OR查询条件用于 stats_vector_query
func buildSessionFilterForStats(sessionIds []string) string {
	var conditions []string
	for _, id := range sessionIds {
		conditions = append(conditions, fmt.Sprintf(`tags.session.id:="%s"`, id))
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
		{fieldName: "count_view", extraCond: `scope.name:="session" tags.session_type:="view"`},
		{fieldName: "count_action", extraCond: `scope.name:="session" tags.session_type:="action"`},
		{fieldName: "count_resource", extraCond: `scope.name:="api"`},
		{fieldName: "count_error", extraCond: `tags.level:~"error"`},
	}

	for _, q := range queries {
		fullQuery := fmt.Sprintf(`%s %s (%s) | stats by (tags.session.id) count() as hitlogs`, baseFilter, q.extraCond, sessionFilter)

		val, err := rt.ObservDataServerClient.FetchLogStat(fullQuery)
		if err != nil {
			logger.Errorf("frontendTraceIndex FetchLogStat [%s] error: %v", q.fieldName, err)
			continue
		}

		vector, ok := val.(model.Vector)
		if !ok {
			logger.Errorf("frontendTraceIndex FetchLogStat [%s] unexpected result type", q.fieldName)
			continue
		}

		for _, sample := range vector {
			sessionId := string(sample.Metric[model.LabelName("tags.session.id")])
			if sessionId == "" {
				continue
			}
			if idx, exists := sessions[sessionId]; exists {
				count := int(sample.Value)
				switch q.fieldName {
				case "count_view":
					idx.CountView = count
				case "count_action":
					idx.CountAction = count
				case "count_resource":
					idx.CountResource = count
				case "count_error":
					idx.CountError = count
				}
			}
		}
	}
}

// fillSessionTimeViews 使用少量日志查询填充 duration、start_time、uid、start_view、end_view
func (rt *Router) fillSessionTimeViews(c *gin.Context, sessions map[string]*FrontendSessionIndex, sessionIds []string, req FrontendTraceIndexRequest, startMs, endMs int64) {
	var conditions []string
	for _, id := range sessionIds {
		conditions = append(conditions, fmt.Sprintf(`tags.session.id:="%s"`, id))
	}
	sessionFilter := strings.Join(conditions, " or ")

	// 查询 view 条目
	viewQuery := fmt.Sprintf(`{service.namespace="%s"} | (%s) | scope.name:="session" tags.session_type:="view"`, req.Namespace, sessionFilter)
	if req.ServiceName != "" {
		viewQuery = fmt.Sprintf(`%s service.name:="%s"`, viewQuery, req.ServiceName)
	}
	viewParams := netUrl.Values{}
	viewParams.Add("query", viewQuery)
	viewParams.Add("offset", "0")
	viewParams.Add("limit", "1000")
	viewParams.Add("start", fmt.Sprintf("%d", startMs))
	viewParams.Add("end", fmt.Sprintf("%d", endMs))
	viewParams.Add("sortType", "0")

	logger.Infof("frontendTraceIndex view query conditions: %v", viewParams)

	viewData, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", viewParams, c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceIndex FetchWebFluxLogStream for views error: %v", err)
		return
	}

	// 查询 session 元数据条目
	sessionQuery := fmt.Sprintf(`{service.namespace="%s"} | (%s) | scope.name:="session" tags.session_type:="session"`, req.Namespace, sessionFilter)
	sessionParams := netUrl.Values{}
	sessionParams.Add("query", sessionQuery)
	sessionParams.Add("offset", "0")
	sessionParams.Add("limit", "500")
	sessionParams.Add("start", fmt.Sprintf("%d", startMs))
	sessionParams.Add("end", fmt.Sprintf("%d", endMs))
	sessionParams.Add("sortType", "0")

	logger.Infof("frontendTraceIndex session metadata query conditions: %v", sessionParams)

	sessionMetaData, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", sessionParams, c.Request.Context())
	if err != nil {
		logger.Errorf("frontendTraceIndex FetchWebFluxLogStream for session metadata error: %v", err)
		return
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

	for _, ld := range sessionMetaData {
		logBytes, err := json.Marshal(ld.Log)
		if err != nil {
			continue
		}
		var item FrontendLogItem
		if err := json.Unmarshal(logBytes, &item); err != nil {
			continue
		}
		if sid := item.tagString("session.id"); sid != "" {
			allEntries = append(allEntries, sessionLogEntry{
				sessionId: sid,
				time:      item.Time,
				uid:       item.tagString("uid"),
				isSession: true,
			})
		}
	}

	for _, ld := range viewData {
		logBytes, err := json.Marshal(ld.Log)
		if err != nil {
			continue
		}
		var item FrontendLogItem
		if err := json.Unmarshal(logBytes, &item); err != nil {
			continue
		}
		if sid := item.tagString("session.id"); sid != "" {
			allEntries = append(allEntries, sessionLogEntry{
				sessionId: sid,
				time:      item.Time,
				viewId:    item.getViewId(),
				viewName:  item.getViewName(),
				isView:    true,
			})
		}
	}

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