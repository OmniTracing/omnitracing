package router

import (
	"encoding/binary"
	"encoding/json"
	"flag"
	"fmt"
	"github.com/ccfos/nightingale/v6/center/trace"
	"github.com/ccfos/nightingale/v6/center/trace/elasticsearch"
	api_v3 "github.com/ccfos/nightingale/v6/center/trace/jaeger"
	api_response "github.com/ccfos/nightingale/v6/models/web"
	"github.com/ccfos/nightingale/v6/storage/es/spanstore"
	"github.com/gin-gonic/gin"
	"github.com/gogo/protobuf/types"
	"github.com/jaegertracing/jaeger/model"
	uiconv "github.com/jaegertracing/jaeger/model/converter/json"
	ui "github.com/jaegertracing/jaeger/model/json"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	conventions "go.opentelemetry.io/collector/semconv/v1.9.0"
	common "go.opentelemetry.io/proto/otlp/common/v1"
	v1_resource "go.opentelemetry.io/proto/otlp/resource/v1"
	v1 "go.opentelemetry.io/proto/otlp/trace/v1"
	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
	"io"
	"net/http"
	"sort"
	"strings"
	"time"

	otel_trace "go.opentelemetry.io/otel/trace"
)

const (
	defaultNumTraces = 10
	sizeOfTraceID    = 16
	encodingTypeBits = 0x0F
)

var (
	addr = flag.String("addr", "jaeger-query:16685", "jaeger-query grpc address")
)

type structuredResponse struct {
	Data   interface{}       `json:"data"`
	Total  int               `json:"total"`
	Limit  int               `json:"limit"`
	Offset int               `json:"offset"`
	Errors []structuredError `json:"errors"`
}

type structuredError struct {
	Code    int        `json:"code,omitempty"`
	Msg     string     `json:"msg"`
	TraceID ui.TraceID `json:"traceID,omitempty"`
}

type traceIdsResponse struct {
	TraceIds []string `json:"trace_ids"`
	Cursor   string   `json:"cursor"`
}

// sort_type 默认desc
// 时间范围默认查询1小时 (全局控件)
// TODO  需要个labelValues接口
// 环境 service.namespace = (全局控件) [uat / pre / grey / prod / uniroute_env? 还是归属在测试环境, 泳道标识扩展在set=abcd]
// 服务名 getServiceNames (这里其实应该也是取全局的服务名选择)
// Span.status_code  [0: ok / 1: error]  tags.error=true
// limit 后台默认 10, 需要支持滚动加载
// OperationName
// SpanKind [client / server] 好像没什么用
// 主调服务名 tags.span.kind = client & tags.rpc.service
// 被调服务名 tags.span.kind = server & tags.rpc.service = xxx
type TraceQueryParameters struct {
	Namespace     string      `json:"namespace"`
	ServiceName   string      `json:"service_name"`
	Region        string      `json:"region"`
	ProjectEnv    string      `json:"project_env"`
	SpanName      string      `json:"span_name"`
	SpanStatus    []int32     `json:"span_status"`
	CallerService []string    `json:"caller_service"`
	CallerMethod  []string    `json:"caller_method"`
	CallerIp      []string    `json:"caller_ip"`
	CalleeService []string    `json:"callee_service"`
	CalleeMethod  []string    `json:"callee_method"`
	CalleeIp      []string    `json:"callee_ip"`
	Tags          []TagValues `json:"tags"`
	StartTime     int64       `json:"start_time"`
	EndTime       int64       `json:"end_time"`
	DurationGte   uint64      `json:"duration_gte"`
	DurationLte   uint64      `json:"duration_lte"`
	Limit         int32       `json:"limit"`
	Cursor        string      `json:"cursor"`
}

type TraceIndexParameters struct {
	TraceIds  []string `json:"trace_ids"`
	StartTime int64    `json:"start_time"`
	EndTime   int64    `json:"end_time"`
}

type TagValues struct {
	Name   string   `json:"name"`
	Values []string `json:"values"`
}

type TagKey struct {
	Name string `json:"name"`
	Desc string `json:"desc"`
}

func (rt Router) listServiceName(c *gin.Context) {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("getTraceTagLabelList query err:%v", err)
		}
	}()
	var parameters elasticsearch.GetTagRequest
	ginx.BindJSON(c, &parameters)

	operateNameList, err := elasticsearch.ObservableEsClient.ListRpcServiceName(c.Request.Context(), parameters)
	if err != nil {
		api_response.Fail(c, err.Error())
		return
	}
	if len(operateNameList) == 0 {
		api_response.Success(c, []string{})
		return
	}

	resultMap := groupByServiceNamePrefix(operateNameList)
	resultList := convertMapToListMap(resultMap)
	api_response.Success(c, &resultList)
}

func (rt Router) getTraceTagKeyList(c *gin.Context) {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("getTraceTagLabelList query err:%v", err)
		}
	}()
	var parameters elasticsearch.GetTagRequest
	ginx.BindJSON(c, &parameters)

	tagKeyNameList, err := elasticsearch.ObservableEsClient.ListTagKey(c.Request.Context(), parameters)
	if err != nil {
		api_response.Fail(c, err.Error())
		return
	}
	if len(tagKeyNameList) == 0 {
		api_response.Success(c, []string{})
		return
	}

	//翻译每个key的含义
	var tagKeyDescMap map[string]string
	json.Unmarshal([]byte(rt.ApolloProperties.OtlpTagKeyMapString), &tagKeyDescMap)

	tagKeyList := make([]TagKey, 0, len(tagKeyNameList))
	for _, tagKey := range tagKeyNameList {
		tagKeyList = append(tagKeyList, TagKey{
			Name: tagKey,
			Desc: tagKeyDescMap[tagKey],
		})
	}
	api_response.Success(c, &tagKeyList)
}

func (rt Router) getTraceTagValueList(c *gin.Context) {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("getTraceTagValueList query err:%v", err)
		}
	}()
	var parameters elasticsearch.GetTagRequest
	ginx.BindJSON(c, &parameters)

	tagValueList, err := elasticsearch.ObservableEsClient.ListTagValues(c.Request.Context(), parameters)
	if err != nil {
		api_response.Fail(c, err.Error())
		return
	}
	if len(tagValueList) == 0 {
		api_response.Success(c, []string{})
		return
	}
	api_response.Success(c, &tagValueList)
}

func (rt Router) findTraceIds(c *gin.Context) {
	var parameters TraceQueryParameters
	ginx.BindJSON(c, &parameters)

	query, err := parseTraceQueryParameter(&parameters)
	if err != nil {
		logger.Errorf("parse query parameter error : %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 400,
			"msg":  "bad request: " + err.Error(),
		})
		return
	}

	cursorTraceId, err := parseTraceId(parameters.Cursor)
	if err != nil {
		c.JSON(http.StatusOK, gin.H{
			"code": 400,
			"msg":  "bad request: " + err.Error(),
		})
		return
	}

	ds, cursor, err := rt.TraceQueryService.FindTraceIDs(c.Request.Context(), query, cursorTraceId)
	if err != nil {
		c.JSON(http.StatusOK, gin.H{
			"code": -1,
			"msg":  err.Error(),
		})
		return
	}
	logger.Infof("find trace ids: %v", len(ds))

	traceIds := make([]string, 0, len(ds))
	for _, id := range ds {
		traceIds = append(traceIds, stringifyTraceIds(id))
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": &traceIdsResponse{
			TraceIds: traceIds,
			Cursor:   cursor,
		},
		"msg": "success",
	})
}

func parseTraceId(id string) (*model.TraceID, error) {
	if "" == id {
		return nil, nil
	}
	traceId, err := model.TraceIDFromString(id)
	if err != nil {
		return nil, fmt.Errorf("making traceID from string '%s' failed: %w", id, err)
	}
	return &traceId, nil
}

func (rt Router) getTraceIndex(c *gin.Context) {
	var parameters TraceIndexParameters
	ginx.BindJSON(c, &parameters)

	traceIds := make([]model.TraceID, 0, len(parameters.TraceIds))
	for _, id := range parameters.TraceIds {
		traceId, err := model.TraceIDFromString(id)
		if err != nil {
			c.JSON(http.StatusOK, gin.H{
				"code": 400,
				"msg":  "bad request: " + err.Error(),
			})
			return
		}
		traceIds = append(traceIds, traceId)
	}

	if len(traceIds) == 0 {
		c.JSON(http.StatusOK, gin.H{
			"code": 200,
			"data": []string{},
			"msg":  "",
		})
		return
	}

	traceData, err := rt.TraceQueryService.FindTraceWithIds(c.Request.Context(), traceIds, time.UnixMilli(parameters.StartTime), time.UnixMilli(parameters.EndTime))
	if err != nil {
		c.JSON(http.StatusOK, gin.H{
			"code": -1,
			"msg":  err.Error(),
		})
		return
	}

	//var pageResult []*TraceIndex
	indexMap := make(map[string]*TraceIndex)
	for _, td := range traceData {
		index, err := toTraceIndex(td)
		if err != nil {
			logger.Errorf("convert trace data to index failed: %v", err)
			continue
		}
		//pageResult = append(pageResult, index)

		indexMap[index.TraceId] = index
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": indexMap,
		"msg":  "success",
	})
}

func (rt Router) getServices(c *gin.Context) {
	conn, err := grpc.NewClient(*addr, grpc.WithTransportCredentials(insecure.NewCredentials()))
	defer func(conn *grpc.ClientConn) {
		err := conn.Close()
		if err != nil {
			logger.Errorf("close conn failed: %v", err)
		}
	}(conn)
	if err != nil {
		logger.Errorf("did not connect: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "server error: could not connect to server",
		})
		return
	}

	client := api_v3.NewQueryServiceClient(conn)
	services, err := client.GetServices(c, &api_v3.GetServicesRequest{})
	if err != nil {
		logger.Error(err)
		c.JSON(http.StatusOK, gin.H{
			"code": 404,
			"msg":  "Internal Server Error: query services failed",
		})
		return
	}

	//service_list := make([]string, 0, len(services.GetServices()))
	//for _, service := range services.GetServices() {
	//
	//}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": services.GetServices(),
		"msg":  "success",
	})
}

func (rt Router) getOperations(c *gin.Context) {
	serviceName := ginx.QueryStr(c, "serviceName", "")
	if len(serviceName) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(serviceName) is empty")
		return
	}

	conn, err := grpc.NewClient(*addr, grpc.WithTransportCredentials(insecure.NewCredentials()))
	defer func(conn *grpc.ClientConn) {
		err := conn.Close()
		if err != nil {
			logger.Errorf("close conn failed: %v", err)
		}
	}(conn)
	if err != nil {
		logger.Errorf("did not connect: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "server error: could not connect to server",
		})
		return
	}

	client := api_v3.NewQueryServiceClient(conn)
	operations, err := client.GetOperations(c, &api_v3.GetOperationsRequest{Service: serviceName})
	if err != nil {
		logger.Error(err)
		c.JSON(http.StatusOK, gin.H{
			"code": 404,
			"msg":  "Internal Server Error: query operations failed",
		})
		return
	}

	operationNames := make([]string, 0, len(operations.GetOperations()))
	for _, operation := range operations.GetOperations() {
		operationNames = append(operationNames, operation.GetName())
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": operationNames,
		"msg":  "success",
	})
}

func (rt Router) findTraceIdsFromRemote(c *gin.Context) {
	var parameters TraceQueryParameters
	ginx.BindJSON(c, &parameters)

	query, err := parseQueryParameter(&parameters)
	if err != nil {
		logger.Errorf("parse query parameter error : %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 400,
			"msg":  "bad request: " + err.Error(),
		})
		return
	} else {
		logger.Infof(query.String())
	}

	conn, err := grpc.NewClient(*addr,
		grpc.WithTransportCredentials(insecure.NewCredentials()),
		grpc.WithDefaultCallOptions(
			grpc.MaxCallRecvMsgSize(8*1024*1024),
			grpc.MaxCallSendMsgSize(8*1024*1024)),
	)
	defer func(conn *grpc.ClientConn) {
		err := conn.Close()
		if err != nil {
			logger.Errorf("close conn failed: %v", err)
		}
	}(conn)

	if err != nil {
		logger.Errorf("did not connect: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "server error: could not connect to server",
		})
		return
	}

	client := api_v3.NewQueryServiceClient(conn)
	traces, err := client.FindTraces(c, &api_v3.FindTracesRequest{Query: query})
	if err != nil {
		logger.Error(err)
		c.JSON(http.StatusOK, gin.H{
			"code": 404,
			"msg":  "server error: query trace failed",
		})
		return
	}

	var pageResult []*TraceIndex
	for {
		td, err := traces.Recv()
		if err == io.EOF {
			break
		}
		if err != nil {
			logger.Error(err)
			break
		}

		pageResult = append(pageResult, convertOtelToTraceEntity(td))
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": pageResult,
		"msg":  "success",
	})
}

// 主调/被调; Http / Dubbo-RPC / Grpc
type TraceIndex struct {
	TraceId string `json:"traceId"`
	API     string `json:"api"`
	//Protocol     string            `json:"protocol"`
	//Kind         string            `json:"kind"`
	Duration     int64            `json:"duration"` // TODO  duration 计算不准确
	StartTime    int64            `json:"startTime"`
	Depth        int64            `json:"depth"`
	Success      bool             `json:"success"`
	ServiceCount map[string]int64 `json:"serviceCount"`
}

func toTraceIndex(td *model.Trace) (*TraceIndex, error) {
	spans := td.GetSpans()
	if len(spans) == 0 {
		return nil, nil
	}

	result := &TraceIndex{
		Success:      true,
		Depth:        1,
		ServiceCount: make(map[string]int64),
	}

	var firstSpanName, serverSpanName, clientSpanName string
	var minStartTime time.Time
	var maxEndTime time.Time

	for i, span := range spans {
		if i == 0 {
			result.TraceId = span.TraceID.String()
			result.StartTime = span.GetStartTime().UnixMilli()
			firstSpanName = span.GetOperationName()
		}
		startTime := span.StartTime
		endTime := span.StartTime.Add(span.Duration)
		if minStartTime.IsZero() || startTime.Before(minStartTime) {
			minStartTime = startTime
		}
		if maxEndTime.IsZero() || endTime.After(maxEndTime) {
			maxEndTime = endTime
		}

		isSpanError := errorSpan(span)
		if isSpanError {
			result.Success = false
		}
		if serverSpanName == "" {
			if kind, ok := span.GetSpanKind(); ok && kind == otel_trace.SpanKindServer {
				serverSpanName = span.GetOperationName()
			}
		}
		if clientSpanName == "" {
			if kind, ok := span.GetSpanKind(); ok && kind == otel_trace.SpanKindClient {
				clientSpanName = span.GetOperationName()
			}
		}

		result.ServiceCount[span.GetProcess().GetServiceName()]++
	}
	if result.API == "" {
		result.API = firstNonEmptyString(serverSpanName, clientSpanName, firstSpanName)
	}
	result.Duration = maxEndTime.Sub(minStartTime).Milliseconds()

	return result, nil
}

func errorSpan(s *model.Span) bool {
	if tag, ok := model.KeyValues(s.Tags).FindByKey("error"); ok {
		return tag.GetVBool()
	}
	return false
}

func convertOtelToTraceEntity(td *v1.TracesData) *TraceIndex {
	resourceSpans := td.GetResourceSpans()
	if len(resourceSpans) == 0 {
		return nil
	}

	result := &TraceIndex{
		Success: true,
		Depth:   1, // 统计 parent_span_id 个数 (不准)
	}

	spansView := make([]*v1.Span, 0)
	serviceSpanCount := make(map[string]int64)

	for i := 0; i < len(resourceSpans); i++ {
		rs := resourceSpans[i]
		// serviceName from resource attributes
		serviceName := resourceSpansToTraceEntity(rs.GetResource())

		scopeSpans := rs.GetScopeSpans()
		if len(scopeSpans) == 0 {
			continue
		}
		if count, ok := serviceSpanCount[serviceName]; !ok {
			serviceSpanCount[serviceName] = int64(len(scopeSpans))
		} else {
			serviceSpanCount[serviceName] = count + int64(len(scopeSpans))
		}
		for j := 0; j < len(scopeSpans); j++ {
			spans := scopeSpans[j].GetSpans()
			for k := 0; k < len(spans); k++ {
				span := spans[k]
				spansView = append(spansView, span)
			}
		}
	}
	result.ServiceCount = serviceSpanCount

	var durationCount time.Duration
	var firstSpanName, serverSpanName, clientSpanName string

	// Sort spans in each trace by StartTime in ascending order
	sort.Slice(spansView, func(i, j int) bool {
		return spansView[i].GetStartTimeUnixNano() < spansView[j].GetStartTimeUnixNano()
	})
	for i, span := range spansView {
		if i == 0 {
			result.TraceId = stringifyTraceId(span.GetTraceId())
			result.StartTime = nanoTime(span.GetStartTimeUnixNano()).UnixMilli()
			firstSpanName = span.GetName()
		}
		if span.GetStatus().GetCode() == v1.Status_STATUS_CODE_ERROR {
			result.Success = false
		}
		if serverSpanName == "" && span.GetKind() == v1.Span_SPAN_KIND_SERVER {
			serverSpanName = span.GetName()
		}
		if clientSpanName == "" && span.GetKind() == v1.Span_SPAN_KIND_CLIENT {
			clientSpanName = span.GetName()
		}
		startTime := nanoTime(span.GetStartTimeUnixNano())
		durationCount += nanoTime(span.GetEndTimeUnixNano()).Sub(startTime)
	}
	if result.API == "" {
		result.API = firstNonEmptyString(serverSpanName, clientSpanName, firstSpanName)
	}
	result.Duration = durationCount.Milliseconds()

	return result
}

func nanoTime(ts uint64) time.Time {
	return time.Unix(0, int64(ts)).UTC()
}

func firstNonEmptyString(a, b, c string) string {
	if a != "" {
		return a
	}
	if b != "" {
		return b
	}
	return c
}

func stringifyTraceIds(t model.TraceID) string {
	if t.High == 0 {
		return fmt.Sprintf("%016x", t.Low)
	}
	return fmt.Sprintf("%016x%016x", t.High, t.Low)
}

func stringifyTraceId(traceID []byte) string {
	// hi uint64, lo uint64
	hi, lo := binary.BigEndian.Uint64(traceID[:8]), binary.BigEndian.Uint64(traceID[8:])
	if hi == 0 {
		return fmt.Sprintf("%016x", lo)
	}
	return fmt.Sprintf("%016x%016x", hi, lo)
}

func resourceSpansToTraceEntity(res *v1_resource.Resource) string {
	attrs := res.GetAttributes()
	if len(attrs) == 0 {
		return trace.ResourceNoServiceName
	}
	if serviceName, ok := getServiceName(attrs); ok {
		return serviceName.GetStringValue()
	}
	return trace.ResourceNoServiceName
}

func getServiceName(attrs []*common.KeyValue) (*common.AnyValue, bool) {
	for i := range attrs {
		if attrs[i].GetKey() == conventions.AttributeServiceName {
			return attrs[i].GetValue(), true
		}
	}
	return nil, false
}

func parseTraceQueryParameter(parameters *TraceQueryParameters) (*spanstore.TraceQueryParameters, error) {
	query := &spanstore.TraceQueryParameters{
		ServiceName:   parameters.ServiceName,
		OperationName: parameters.SpanName,
		Tags:          map[string]string{},
		NumTraces:     int(parameters.Limit),
	}
	if query.NumTraces <= 0 {
		query.NumTraces = defaultNumTraces
	}
	query.StartTimeMin = time.Now().Add(-time.Hour)
	query.StartTimeMax = time.Now()

	if parameters.StartTime > 0 {
		query.StartTimeMin = time.UnixMilli(parameters.StartTime)
	}
	if parameters.EndTime > 0 {
		query.StartTimeMax = time.UnixMilli(parameters.EndTime)
	}
	if parameters.DurationGte != 0 {
		query.DurationMin = time.Duration(parameters.DurationGte) * time.Millisecond
	}
	if parameters.DurationLte != 0 {
		query.DurationMax = time.Duration(parameters.DurationLte) * time.Millisecond
	}

	for _, tag := range parameters.Tags {
		if len(tag.Name) == 0 || len(tag.Values) == 0 {
			continue
		}
		query.Tags[tag.Name] = strings.Join(tag.Values, "|")
	}
	if parameters.Namespace != "" {
		query.Tags["service.namespace"] = parameters.Namespace
	}
	if parameters.Region != "" {
		query.Tags["region"] = parameters.Region
	}
	if parameters.ProjectEnv != "" {
		query.Tags["project_env"] = parameters.ProjectEnv
	}
	if len(parameters.SpanStatus) > 0 {
		// TODO 目前做不到只查询成功链路
		query.Tags["error"] = "true"
	}

	// TODO 在jaeger的查询逻辑中, 感觉主调和被调的条件是无法组合的, 实际检索的是具体的某个符合全部条件的span,
	//  所以主调和被调条件是互斥的导致查不到数据???
	kinds := make([]string, 0, 2)
	rpcServices := make([]string, 0, 2)
	if len(parameters.CallerService) > 0 {
		//kinds = append(kinds, "client")
		rpcServices = append(rpcServices, parameters.CallerService...)
	}
	if len(parameters.CalleeService) > 0 {
		kinds = append(kinds, "server")
		rpcServices = append(rpcServices, parameters.CalleeService...)
	}
	if len(rpcServices) > 0 {
		query.Tags["rpc.service"] = strings.Join(removeDuplicates(rpcServices), "|")
	}

	rpcMethods := make([]string, 0, 2)
	if len(parameters.CallerMethod) > 0 {
		//kinds = append(kinds, "client")
		rpcMethods = append(rpcMethods, parameters.CallerMethod...)
	}
	if len(parameters.CalleeMethod) > 0 {
		kinds = append(kinds, "server")
		rpcMethods = append(rpcMethods, parameters.CalleeMethod...)
	}
	if len(rpcMethods) > 0 {
		query.Tags["rpc.method"] = strings.Join(removeDuplicates(rpcMethods), "|")
	}
	if len(kinds) > 0 {
		query.Tags["span.kind"] = strings.Join(removeDuplicates(kinds), "|")
	}
	if len(parameters.CallerIp) > 0 {
		query.Tags["service.instance.id"] = strings.Join(removeDuplicates(parameters.CallerIp), "|")
	}
	if len(parameters.CalleeIp) > 0 {
		query.Tags["net.peer.name"] = strings.Join(removeDuplicates(parameters.CalleeIp), "|")
	}

	return query, nil
}

func parseQueryParameter(parameters *TraceQueryParameters) (*api_v3.TraceQueryParameters, error) {
	query := &api_v3.TraceQueryParameters{
		ServiceName:   parameters.ServiceName,
		OperationName: parameters.SpanName,
		NumTraces:     parameters.Limit,
		Attributes:    make(map[string]string),
	}
	setQueryDefaults(query)
	for _, tag := range parameters.Tags {
		if len(tag.Name) == 0 || len(tag.Values) == 0 {
			continue
		}
		query.Attributes[tag.Name] = strings.Join(tag.Values, "|")
	}

	if parameters.StartTime > 0 {
		startTimeMin, err := types.TimestampProto(time.UnixMilli(parameters.StartTime))
		if err != nil {
			return nil, err
		}
		query.StartTimeMin = startTimeMin
	}
	if parameters.EndTime > 0 {
		startTimeMax, err := types.TimestampProto(time.UnixMilli(parameters.EndTime))
		if err != nil {
			return nil, err
		}
		query.StartTimeMax = startTimeMax
	}
	if parameters.DurationGte != 0 {
		query.DurationMin = types.DurationProto(time.Duration(parameters.DurationGte) * time.Millisecond)
	}
	if parameters.DurationLte != 0 {
		query.DurationMax = types.DurationProto(time.Duration(parameters.DurationLte) * time.Millisecond)
	}

	if parameters.Namespace != "" {
		query.Attributes["service.namespace"] = parameters.Namespace
	}
	if parameters.Region != "" {
		query.Attributes["region"] = parameters.Region
	}
	if parameters.ProjectEnv != "" {
		query.Attributes["project_env"] = parameters.ProjectEnv
	}
	if len(parameters.SpanStatus) > 0 {
		// TODO 目前做不到只查询成功链路
		query.Attributes["error"] = "true"
	}

	// TODO 在jaeger的查询逻辑中, 感觉主调和被调的条件是无法组合的, 实际检索的是具体的某个符合全部条件的span,
	//  所以主调和被调条件是互斥的导致查不到数据???
	kinds := make([]string, 0, 2)
	rpcServices := make([]string, 0, 2)
	if len(parameters.CallerService) > 0 {
		//kinds = append(kinds, "client")
		rpcServices = append(rpcServices, parameters.CallerService...)
	}
	if len(parameters.CalleeService) > 0 {
		kinds = append(kinds, "server")
		rpcServices = append(rpcServices, parameters.CalleeService...)
	}
	if len(rpcServices) > 0 {
		query.Attributes["rpc.service"] = strings.Join(removeDuplicates(rpcServices), "|")
	}

	rpcMethods := make([]string, 0, 2)
	if len(parameters.CallerMethod) > 0 {
		//kinds = append(kinds, "client")
		rpcMethods = append(rpcMethods, parameters.CallerMethod...)
	}
	if len(parameters.CalleeMethod) > 0 {
		kinds = append(kinds, "server")
		rpcMethods = append(rpcMethods, parameters.CalleeMethod...)
	}
	if len(rpcMethods) > 0 {
		query.Attributes["rpc.method"] = strings.Join(removeDuplicates(rpcMethods), "|")
	}
	if len(kinds) > 0 {
		query.Attributes["span.kind"] = strings.Join(removeDuplicates(kinds), "|")
	}
	if len(parameters.CallerIp) > 0 {
		query.Attributes["service.instance.id"] = strings.Join(removeDuplicates(parameters.CallerIp), "|")
	}
	if len(parameters.CalleeIp) > 0 {
		query.Attributes["net.peer.name"] = strings.Join(removeDuplicates(parameters.CalleeIp), "|")
	}

	return query, nil
}

func removeDuplicates(slice []string) []string {
	seen := make(map[string]bool)
	result := make([]string, 0, len(slice))

	for _, v := range slice {
		if !seen[v] {
			seen[v] = true
			result = append(result, v)
		}
	}
	return result
}

func (rt *Router) getTraceData(c *gin.Context) {
	traceId := ginx.QueryStr(c, "traceId", "")
	tid, err := model.TraceIDFromString(traceId)
	if err != nil {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(traceId) is invalid")
		return
	}
	now := time.Now()
	traces, err := rt.TraceQueryService.FindTraceWithIds(c.Request.Context(), []model.TraceID{tid}, now.Add(-7*24*time.Hour), now.Add(time.Minute))
	if err != nil || len(traces) == 0 {
		if err != nil {
			logger.Error(err)
		}
		c.JSON(http.StatusOK, gin.H{"code": 404, "msg": "Trace not found"})
		return
	}
	c.JSON(http.StatusOK, gin.H{"code": 0, "data": convertModelToUI(traces[0]), "msg": "success"})
}

func setQueryDefaults(query *api_v3.TraceQueryParameters) {
	if query.NumTraces <= 0 {
		query.NumTraces = defaultNumTraces
	}
	startTimeMin, _ := types.TimestampProto(time.Now().Add(-time.Hour))
	query.StartTimeMin = startTimeMin

	startTimeMax, _ := types.TimestampProto(time.Now())
	query.StartTimeMax = startTimeMax
}

func tracesToResponse(traces []*model.Trace, uiErrors []structuredError) *structuredResponse {
	uiTraces := make([]*ui.Trace, len(traces))
	for i, v := range traces {
		uiTraces[i] = convertModelToUI(v)
	}

	return &structuredResponse{
		Data:   uiTraces,
		Errors: uiErrors,
	}
}

func convertModelToUI(trace *model.Trace) *ui.Trace {
	return uiconv.FromDomain(trace)
}

// GroupByPrefix 按 '/' 前的前缀分组，返回 map[string][]string
// 入参：原始字符串切片
// 出参：key=前缀，value=该前缀下的完整字符串列表
func groupByServiceNamePrefix(strList []string) map[string][]string {
	// 初始化结果map
	result := make(map[string][]string)

	// 遍历所有字符串，逐个拆分分组
	for _, s := range strList {
		// 按 '/' 拆分，取第一个部分作为前缀
		parts := strings.SplitN(s, "/", 2) // SplitN 确保最多拆2部分，避免多个/的情况
		if len(parts) < 2 {
			// 无 '/' 的字符串跳过（或按业务需求处理）
			continue
		}
		prefix := parts[0]
		suffix := parts[1]
		// 将当前字符串追加到对应前缀的切片中
		result[prefix] = append(result[prefix], suffix)
	}
	return result
}

func convertMapToListMap(m map[string][]string) []map[string]interface{} {
	// 初始化结果切片（容量与原map长度一致，避免扩容）
	listMap := make([]map[string]interface{}, 0, len(m))
	// 遍历原map的每个键值对
	for prefix, suffixList := range m {
		// 每个键值对对应一个独立的map
		item := make(map[string]interface{})
		// 自定义 key 名称（可根据业务修改，如 "servicePrefix"、"suffixes"）
		item["prefix"] = prefix
		item["suffixList"] = suffixList
		listMap = append(listMap, item)
	}

	return listMap
}
