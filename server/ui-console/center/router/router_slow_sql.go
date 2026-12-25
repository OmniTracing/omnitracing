package router

import (
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/conf"
	"github.com/ccfos/nightingale/v6/models/jaeger"
	"github.com/ccfos/nightingale/v6/pkg/es"
	"github.com/ccfos/nightingale/v6/storage/nebula"
	"github.com/gin-gonic/gin"
	"github.com/olivere/elastic"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	"io"
	"net/http"

	"sort"
	"strconv"
	"strings"
	"time"
)

const (
	JAEGER_SPAN_READ = "jaeger-span-read" // 置顶模板
)

type SearchResult struct {
	Header   http.Header `json:"-"`
	ScrollId string      `json:"_scroll_id,omitempty"` // only used with Scroll and Scan operations
	Hits     *SearchHits `json:"hits,omitempty"`       // the actual search hits
}

type SlowSqlPageResult struct {
	SlowSqlPageList []*jaeger.SlowSqlAgg `json:"slowSqlPageList"`
	//es的composite分页查询使用
	After string `json:"after"`
}

// 慢sql详情 分页接口
type SlowSqlPage struct {
	SlowSqlDetails []*jaeger.SlowSqlDetail `json:"slowSqlDetails"`
	Page           int                     `json:"page"`
	PageSize       int                     `json:"pageSize"`
	HasNext        bool                    `json:"hasNext"`
	Total          int64                   `json:"total"`
}

type SlowSqlExecuteAgg struct {
	ExecuteCount []*jaeger.SlowSqlChatExecuteInfoAgg `json:"executeCount"`
	CpuRate      []*jaeger.DbMonitorRateAgg          `json:"cpuRate"`
}

// SearchHits specifies the list of search hits.
type SearchHits struct {
	TotalHits int64        `json:"total"`               // total number of hits found
	MaxScore  *float64     `json:"max_score,omitempty"` // maximum score of all hits
	Hits      []*SearchHit `json:"hits,omitempty"`      // the actual hits returned
}

type SearchHit struct {
	Source *json.RawMessage `json:"_source,omitempty"` // stored document source
}

// 定义聚合结果结构体
type DbConnectionInfo struct {
	Key   string `json:"key"`
	Value string `json:"value"`
}

var hitDocs []struct {
	Tags []DbConnectionInfo `json:"tags"`
}

type TagDoc struct {
	Key   string `json:"key"`
	Value string `json:"value"`
}

type SlowSqlRequest struct {
	ServiceName        string `json:"serviceName"`
	Database           string `json:"database"`
	SqlTemplate        string `json:"sqlTemplate"`
	StartTime          int64  `json:"startTime"`
	EndTime            int64  `json:"endTime"`
	DbConnectionString string `json:"dbConnectionString"`
	Namespace          string `json:"namespace"`
	SlowSqlCostLimit   int64  `json:"slowSqlCostLimit"`
	After              string `json:"after"`
	AvgTimeLimit       int64  `json:"avgTimeLimit"`
	MaxTimeLimit       int64  `json:"maxTimeLimit"`
	MinTimeLimit       int64  `json:"minTimeLimit"`
	PageSize           int    `json:"pageSize"`
	Page               int    `json:"from"`
	ExecuteTimeGap     string `json:"executeTimeGap"`
	MinDuration        int64  `json:"minDuration"`
	MaxDuration        int64  `json:"maxDuration"`
}

type DatabaseResult struct {
	DisplayName string `json:"displayName"`
	Host        string `json:"host"`
	Port        int    `json:"port"`
	Database    string `json:"database"`
	InstanceId  string `json:"instanceId"`
}

type PaasInstanceQuery struct {
	Type string `json:"type"`
	Ip   string `json:"ip"`
	Port int    `json:"port"`
	Env  string `json:"env"`
}

type PaasInstanceResult struct {
	RequestId string `json:"requestId"`
	Code      string `json:"code"`
	Message   string `json:"message"`
	Data      struct {
		Id              int         `json:"id"`
		GroupId         int         `json:"groupId"`
		Name            string      `json:"name"`
		InstanceId      string      `json:"instanceId"`
		Region          string      `json:"region"`
		RegionCname     interface{} `json:"regionCname"`
		Ip              string      `json:"ip"`
		Port            int         `json:"port"`
		Type            string      `json:"type"`
		Status          string      `json:"status"`
		Env             string      `json:"env"`
		TencentCloudUrl interface{} `json:"tencentCloudUrl"`
		ServiceList     interface{} `json:"serviceList"`
		SecretStatus    string      `json:"secretStatus"`
	} `json:"data"`
	Success bool `json:"success"`
}

// 新版分页查询慢sql列表
func (rt *Router) querySlowSqlList(c *gin.Context) {
	request := SlowSqlRequest{
		ServiceName:        ginx.QueryStr(c, "serviceName"),
		DbConnectionString: ginx.QueryStr(c, "dbConnectString", ""),
		SqlTemplate:        ginx.QueryStr(c, "sqlTemplate", ""),
		StartTime:          ginx.QueryInt64(c, "startTime"),
		EndTime:            ginx.QueryInt64(c, "endTime"),
		Namespace:          ginx.QueryStr(c, "namespace", "uat"),
		SlowSqlCostLimit:   rt.ApolloProperties.SlowSqlTimeCostThreshold,
		After:              ginx.QueryStr(c, "after", ""),
		MinDuration:        ginx.QueryInt64(c, "minDuration", 100),
		MaxDuration:        ginx.QueryInt64(c, "maxDuration", 10000),
		PageSize:           ginx.QueryInt(c, "pageSize", 20),
	}
	requestBody, _ := json.Marshal(request)
	logger.Infof("querySlowSqlList request: %s", requestBody)
	slowSqlPageResult := new(SlowSqlPageResult)
	slowSqlPageResult = rt.querySlowSqlExecute(c, request)
	filledPaasNodeInfo(request, slowSqlPageResult, *rt.ApolloProperties)
	ginx.NewRender(c).Data(slowSqlPageResult, nil)
}

func (rt *Router) querySqlDetail(c *gin.Context) {
	slowSqlRequest := SlowSqlRequest{
		ServiceName: ginx.QueryStr(c, "serviceName"),
		StartTime:   ginx.QueryInt64(c, "startTime"),
		EndTime:     ginx.QueryInt64(c, "endTime"),
		Namespace:   ginx.QueryStr(c, "namespace", "uat"),
		SqlTemplate: ginx.QueryStr(c, "sqlTemplate", ""),
		MinDuration: ginx.QueryInt64(c, "minDuration", 100),
		MaxDuration: ginx.QueryInt64(c, "maxDuration", 10000),
		PageSize:    ginx.QueryInt(c, "pageSize", 10),
		Page:        ginx.QueryInt(c, "page", 1),
	}
	if slowSqlRequest.Page <= 0 {
		slowSqlRequest.Page = 1
	}
	requestBody, _ := json.Marshal(slowSqlRequest)
	logger.Infof("querySqlDetail request: %s", requestBody)
	slowSqlPage := rt.querySlowSqlDetailList(c, slowSqlRequest, *rt.ApolloProperties)
	ginx.NewRender(c).Data(slowSqlPage, nil)
}

// 查询慢sql执行次数
func (rt *Router) querySlowSqlExecuteCount(c *gin.Context) {
	slowSqlRequest := SlowSqlRequest{
		ServiceName:        ginx.QueryStr(c, "serviceName"),
		StartTime:          ginx.QueryInt64(c, "startTime"),
		EndTime:            ginx.QueryInt64(c, "endTime"),
		Namespace:          ginx.QueryStr(c, "namespace", "uat"),
		DbConnectionString: ginx.QueryStr(c, "dbConnectionString", ""),
		SqlTemplate:        ginx.QueryStr(c, "sqlTemplate", ""),
		MinDuration:        ginx.QueryInt64(c, "minDuration", 100),
		MaxDuration:        ginx.QueryInt64(c, "maxDuration", 10000),
		ExecuteTimeGap:     ginx.QueryStr(c, "executeTimeGap", "5m"),
	}
	requestBody, _ := json.Marshal(slowSqlRequest)
	logger.Infof("querySlowSqlExecuteCount request: %s", requestBody)
	var executeCountList []*jaeger.SlowSqlChatExecuteInfoAgg
	slowSqlExecuteAgg := new(SlowSqlExecuteAgg)
	//sql耗时监控
	executeCountList = querySlowSqlExecuteCount(slowSqlRequest, rt.Ctx.ObservableEsClient, c)
	slowSqlExecuteAgg.ExecuteCount = executeCountList

	//对应所有实例的 cpu负载信息查询
	databaseInstanceList := ListDatabaseInstance(slowSqlRequest.ServiceName, slowSqlRequest.Namespace, *rt.ApolloProperties)
	slowSqlExecuteAgg.CpuRate = rt.QueryCpuRate(slowSqlRequest, databaseInstanceList)
	ginx.NewRender(c).Data(slowSqlExecuteAgg, nil)
}

// 查询所有实例的cpu负载情况
func (rt *Router) QueryCpuRate(slowSqlRequest SlowSqlRequest, databaseInstanceList []*DatabaseResult) []*jaeger.DbMonitorRateAgg {
	var cpuRateList []*jaeger.DbMonitorRateAgg
	if len(databaseInstanceList) == 0 {
		return cpuRateList
	}
	for _, instance := range databaseInstanceList {
		logger.Infof("query cpu rate, instance displayName: %v", instance.DisplayName)
	}
	instance := databaseInstanceList[0]
	paasInstanceQuery := PaasMonitorReq{
		StartTime:  slowSqlRequest.StartTime,
		EndTime:    slowSqlRequest.EndTime,
		InstanceId: instance.InstanceId,
		PaasType:   "CDB",
		MetricName: "CpuUseRate",
		Period:     300, //5m 粒度同一
	}
	instanceData := rt.QuerySingleInstanceMonitorData(paasInstanceQuery)
	if instanceData == nil || len(instanceData.Values) == 0 || len(instanceData.Timestamps) == 0 {
		return cpuRateList
	}
	if len(instanceData.Timestamps) != len(instanceData.Values) {
		return cpuRateList
	}
	totalLen := len(instanceData.Values)
	for i := 0; i < totalLen; i++ {
		timestamp := instanceData.Timestamps[i].Time().Unix()
		value := instanceData.Values[i]
		item := jaeger.DbMonitorRateAgg{
			TimeStamp: float64(timestamp) * 1000,
			Value:     float64(value),
		}
		cpuRateList = append(cpuRateList, &item)
	}
	return cpuRateList
}

// 统计慢sql执行次数
func querySlowSqlExecuteCount(slowSqlRequest SlowSqlRequest, esClient es.Client, c *gin.Context) []*jaeger.SlowSqlChatExecuteInfoAgg {
	searchResult, err := esClient.
		Search(JAEGER_SPAN_READ).
		Query(buildSpecialSlowSqlQuery(slowSqlRequest)).
		Aggregation(buildSqlSqlChatAgg(slowSqlRequest)).
		Size(0).Do(c)
	if err != nil {
		logger.Errorf("query search err,%v", err)
		return nil
	}
	slowSqlDateHistogram, found := searchResult.Aggregations.DateHistogram("slow_sql_by_minute")
	if !found {
		logger.Errorf("slow_sql_by_minute not found")
		return nil
	}
	var executeCountAggs []*jaeger.SlowSqlChatExecuteInfoAgg
	for _, bucket := range slowSqlDateHistogram.Buckets {
		slowSqlChatAgg := new(jaeger.SlowSqlChatExecuteInfoAgg)
		slowSqlChatAgg.Value = bucket.DocCount
		slowSqlChatAgg.TimeStamp = bucket.Key
		executeCountAggs = append(executeCountAggs, slowSqlChatAgg)
	}
	return executeCountAggs
}

// 展示sql模版
func (rt *Router) listSqlTemplate(c *gin.Context) {
	request := SlowSqlRequest{
		ServiceName: ginx.QueryStr(c, "serviceName"),
		StartTime:   ginx.QueryInt64(c, "startTime"),
		EndTime:     ginx.QueryInt64(c, "endTime"),
		Namespace:   ginx.QueryStr(c, "namespace", "uat"),
		MinDuration: ginx.QueryInt64(c, "minDuration", 100),
		MaxDuration: ginx.QueryInt64(c, "maxDuration", 10000),
	}
	requestBody, _ := json.Marshal(request)
	logger.Infof("listSqlTemplate request: %s", requestBody)
	esClient := rt.Ctx.ObservableEsClient
	searchResult, err := esClient.
		Search(JAEGER_SPAN_READ).
		Query(buildListSlowSqlTemplateQuery(request)).
		Aggregation("nested_tags", buildListSlowSqlTemplateAgg()).
		Size(0).Do(c)

	if err != nil {
		logger.Errorf("执行 ES 查询失败: %v", err)
		ginx.NewRender(c).Data(nil, err)
		return
	}

	// ES返回结果
	nestedAggResult, found := searchResult.Aggregations.Nested("nested_tags")
	if !found {
		ginx.NewRender(c).Data(nil, "nested_tags not found")
		return
	}
	filterAggResult, found := nestedAggResult.Aggregations.Filter("filter_db_statement")
	if !found {
		ginx.NewRender(c).Data(nil, "filter_db_statement not found")
		return
	}
	termsAggResult, found := filterAggResult.Aggregations.Terms("group_by_db_statement")
	if !found {
		ginx.NewRender(c).Data(nil, "group_by_db_statement not found")
		return
	}

	var slowSqlList []string
	for _, bucket := range termsAggResult.Buckets {
		sqlBodyTemplate := bucket.Key.(string)
		slowSqlList = append(slowSqlList, sqlBodyTemplate)
	}
	ginx.NewRender(c).Data(slowSqlList, nil)
	return
}

// 查询慢sql执行耗时
func (rt *Router) querySlowSqlTimeCost(c *gin.Context) {
	request := SlowSqlRequest{
		ServiceName:        ginx.QueryStr(c, "serviceName"),
		StartTime:          ginx.QueryInt64(c, "startTime"),
		EndTime:            ginx.QueryInt64(c, "endTime"),
		Namespace:          ginx.QueryStr(c, "namespace", "uat"),
		DbConnectionString: ginx.QueryStr(c, "dbConnectString", ""),
		SqlTemplate:        ginx.QueryStr(c, "sqlTemplate", ""),
		MinDuration:        ginx.QueryInt64(c, "minDuration", 100),
		MaxDuration:        ginx.QueryInt64(c, "maxDuration", 10000),
	}
	requestBody, _ := json.Marshal(request)
	logger.Infof("querySlowSqlTimeCost request: %s", requestBody)
	esClient := rt.Ctx.ObservableEsClient
	searchResult, err := esClient.
		Search(JAEGER_SPAN_READ).
		Query(buildSpecialSlowSqlQuery(request)).
		Aggregation(buildSlowSqlTimeCostAgg()).
		Size(0).Do(c)
	if err != nil {
		logger.Errorf("query search err")
		ginx.NewRender(c).Data(nil, err)
		return
	}

	timeCostBucket, found := searchResult.Aggregations.Range("slow_sql_time_cost")
	if !found {
		logger.Errorf("slow_sql_time_cost not found")
		ginx.NewRender(c).Data(nil, nil)
		return
	}
	var slowSqlChatTimeCostAgg []*jaeger.SlowSqlChatTimeCostAgg
	for _, bucket := range timeCostBucket.Buckets {
		sqlTimeCostAgg := new(jaeger.SlowSqlChatTimeCostAgg)
		sqlTimeCostAgg.Key = bucket.Key
		sqlTimeCostAgg.Count = bucket.DocCount
		slowSqlChatTimeCostAgg = append(slowSqlChatTimeCostAgg, sqlTimeCostAgg)
	}
	var keyOrder = map[string]int{
		"0-5s":   3,
		"5-10s":  2,
		"10-15s": 1,
		"15s+":   0,
	}
	// 按自定义顺序排序
	sort.Slice(slowSqlChatTimeCostAgg, func(i, j int) bool {
		// 比较两个元素的key优先级，优先级小的排前面
		return keyOrder[slowSqlChatTimeCostAgg[i].Key] < keyOrder[slowSqlChatTimeCostAgg[j].Key]
	})

	ginx.NewRender(c).Data(slowSqlChatTimeCostAgg, nil)
}

// 查询数据库
func (rt *Router) listDatabase(c *gin.Context) {
	serviceName := ginx.QueryStr(c, "serviceName")
	namespace := ginx.QueryStr(c, "namespace")
	databaseResults := ListDatabaseInstance(serviceName, namespace, *rt.ApolloProperties)
	ginx.NewRender(c).Data(databaseResults, nil)
}

// 查询慢sql执行详情
func (rt *Router) querySlowSqlDetailList(c *gin.Context, request SlowSqlRequest, apolloProperties conf.ApolloProperties) *SlowSqlPage {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("querySlowSqlDetailList query err:%v", err)
		}
	}()

	fromOffset := (request.Page - 1) * request.PageSize
	esClient := rt.Ctx.ObservableEsClient
	searchResult, err := esClient.
		Search(JAEGER_SPAN_READ).
		Query(buildSlowSqlDetailQuery(request)).
		From(fromOffset).
		Size(request.PageSize).Do(c)
	if err != nil {
		logger.Errorf("err:%v", err)
		ginx.NewRender(c).Data(nil, err)
		return nil
	}

	if err != nil {
		logger.Errorf("序列化ES结果为JSON失败: %v", err)
		ginx.NewRender(c).Data(nil, err)
		return nil
	}

	slowSqlDetailList := []*jaeger.SlowSqlDetail{}
	// 1. 初始化结构体

	for _, hit := range searchResult.Hits.Hits {
		source := hit.Source
		var span jaeger.JaegerSpan
		// 2. 解析 JSON 字节数组到结构体（核心步骤）
		err := json.Unmarshal(*source, &span)
		if err != nil {
			logger.Errorf("err:%v", err)
			continue
		}
		detail := new(jaeger.SlowSqlDetail)
		detail.StartTimeMillis = span.StartTimeMillis
		//解析标签内的数据
		for _, tag := range span.Tags {
			if tag.Key == "db.statement" {
				detail.SqlTemplate = tag.Value
			} else if tag.Key == "db.name" {
				detail.DbName = tag.Value
			} else if tag.Key == "db.user" {
				detail.Username = tag.Value
			} else if tag.Key == "thread.name" {
				detail.ExecuteThread = tag.Value
			}
		}

		detail.SpanID = span.SpanID
		for _, tag := range span.Process.Tags {
			if tag.Key == "service.instance.id" {
				detail.RefererHost = tag.Value
			}
		}
		if span.Duration > 0 {
			detail.Duration = fmt.Sprintf("%dms", span.Duration/1000)
		}
		detail.TraceId = span.TraceID
		detail.TraceUrl = fmt.Sprintf(apolloProperties.TraceDetailUrl, request.Namespace, request.ServiceName, request.StartTime, request.EndTime, span.TraceID)
		slowSqlDetailList = append(slowSqlDetailList, detail)
	}

	hasNext := (searchResult.Hits.TotalHits > (int64(fromOffset + request.PageSize)))
	slowSqlPage := new(SlowSqlPage)
	slowSqlPage.PageSize = request.PageSize
	slowSqlPage.Page = request.Page
	slowSqlPage.SlowSqlDetails = slowSqlDetailList
	slowSqlPage.HasNext = hasNext
	slowSqlPage.Total = searchResult.Hits.TotalHits
	return slowSqlPage
}

func (rt *Router) querySlowSqlExecute(c *gin.Context, request SlowSqlRequest) *SlowSqlPageResult {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("querySlowSqlExecuteV2 query err:%v", err)
		}
	}()

	esClient := rt.Ctx.ObservableEsClient
	searchResult, err := esClient.
		Search(JAEGER_SPAN_READ).
		Query(buildSpecialSlowSqlQuery(request)).
		Aggregation(buildSlowSqlExecuteCountAgg(request)).
		Size(0).Do(c)
	if err != nil {
		logger.Errorf("err:%v", err)
		ginx.NewRender(c).Data(nil, err)
		return nil
	}
	// ES返回结果
	nestedAggResult, found := searchResult.Aggregations.Nested("nested_tags")
	if !found {
		return nil
	}
	filterAggResult, found := nestedAggResult.Aggregations.Filter("filter_db_statement")
	if !found {
		return nil
	}
	compositeAggResult, found := filterAggResult.Aggregations.Composite("group_by_db_statement")
	if !found {
		return nil
	}

	var slowSqlAggs []*jaeger.SlowSqlAgg
	for _, bucket := range compositeAggResult.Buckets {
		sqlBodyTemplate := bucket.Key["db_statement"].(string) // 分组 key（tags.value.keyword）
		docCount := bucket.DocCount                            // 分组的文档数量
		slowSqlAgg := new(jaeger.SlowSqlAgg)
		slowSqlAgg.SqlCount = docCount
		slowSqlAgg.SqlTemplate = sqlBodyTemplate
		reverseNestedAggResult, found := bucket.Aggregations.ReverseNested("back_to_root")
		if !found {
			logger.Errorf("未找到 back_to_root 聚合")
			continue
		}

		avgDurationAgg, found := reverseNestedAggResult.Aggregations.Avg("avg_duration")
		if found && avgDurationAgg.Value != nil {
			slowSqlAgg.AvgDuration = formatFloatValue(*avgDurationAgg.Value)
		}

		maxDurationAgg, found := reverseNestedAggResult.Aggregations.Max("max_duration")
		if found && maxDurationAgg.Value != nil {
			slowSqlAgg.MaxDuration = formatFloatValue(*maxDurationAgg.Value)
		}

		minDurationAgg, found := reverseNestedAggResult.Aggregations.Min("min_duration")
		if found && minDurationAgg.Value != nil {
			slowSqlAgg.MinDuration = formatFloatValue(*minDurationAgg.Value)
		}

		// 解析数据库连接信息
		dbConnNestedAggRes, connectFound := reverseNestedAggResult.Aggregations.Nested("dbConn")
		dbNameNestedAggRes, dbNameFound := reverseNestedAggResult.Aggregations.Nested("dbName")
		if connectFound && dbNameFound {
			formatDbConnectionStr(dbConnNestedAggRes, dbNameNestedAggRes, slowSqlAgg)
		}
		slowSqlAggs = append(slowSqlAggs, slowSqlAgg)
	}

	slowSqlPageResult := new(SlowSqlPageResult)
	slowSqlPageResult.SlowSqlPageList = slowSqlAggs
	// 若返回的桶数量 < pageSize，说明已到最后一页
	if len(compositeAggResult.Buckets) >= request.PageSize {
		// 4.5 更新 afterKey（获取当前页最后一个桶的 key 作为下一页游标）
		lastBucket := compositeAggResult.Buckets[len(compositeAggResult.Buckets)-1]
		afterKey := lastBucket.Key["db_statement"].(string)
		slowSqlPageResult.After = afterKey
	}
	return slowSqlPageResult
}

// 查询指定服务在指定环境下的db实例
func ListDatabaseInstance(serviceName string, namespace string, apolloProperties conf.ApolloProperties) []*DatabaseResult {
	jsonObj := nebula.QueryMySQLByServiceName(serviceName, namespace)
	if len(jsonObj.Results) == 0 {
		return nil
	}
	var databaseResults []*DatabaseResult
	for i := 0; i < len(jsonObj.Results); i++ {
		for dataIndex := range jsonObj.Results[i].Data {
			rowArr := jsonObj.Results[i].Data[dataIndex].Row
			databaseResult := new(DatabaseResult)
			attrMap := new(map[string]interface{})
			_ = json.Unmarshal([]byte(rowArr[1].(string)), &attrMap)
			attrMapData := *attrMap
			dbName := attrMapData["db.name"]
			address := rowArr[0].(string)
			if dbName != nil && len(address) > 0 {
				databaseResult.Database = dbName.(string)
				databaseResult.DisplayName = fmt.Sprintf("%s/%s", address, databaseResult.Database)
				addressArr := strings.Split(address, ":")
				if len(addressArr) > 1 {
					databaseResult.Host = addressArr[0]
					databaseResult.Port, _ = strconv.Atoi(addressArr[1])
				}
				instanceQuery := PaasInstanceQuery{
					Type: "MySQL",
					Ip:   databaseResult.Host,
					Port: databaseResult.Port,
					Env:  namespace,
				}
				instanceResult := queryPaasInstance(instanceQuery, apolloProperties)
				if instanceResult != nil && len(instanceResult.Data.InstanceId) > 0 {
					databaseResult.InstanceId = instanceResult.Data.InstanceId
				}
			} else {
				databaseResult.DisplayName = databaseResult.Host
			}
			databaseResults = append(databaseResults, databaseResult)
		}
	}
	return databaseResults
}

func buildSlowSqlExecuteCountAgg(request SlowSqlRequest) (string, elastic.Aggregation) {
	nestedTagsAgg := elastic.NewNestedAggregation().Path("tags")

	// filter_db_statement 过滤聚合（tags.key=db.statement）
	filterDbStmtAgg := elastic.NewFilterAggregation().Filter(elastic.NewTermQuery("tags.key", "db.statement"))
	nestedTagsAgg.SubAggregation("filter_db_statement", filterDbStmtAgg)

	// composite 聚合（分页分组 db.statement）
	compositeSource := elastic.NewCompositeAggregationTermsValuesSource("db_statement").Field("tags.value")
	compositeAgg := elastic.NewCompositeAggregation().
		Size(request.PageSize).
		Sources(compositeSource)
	if len(request.After) > 0 {
		var afterKey = make(map[string]interface{})
		afterKey["db_statement"] = request.After
		compositeAgg.AggregateAfter(afterKey)
	}
	filterDbStmtAgg.SubAggregation("group_by_db_statement", compositeAgg)

	// back_to_root 反向嵌套聚合（回到根文档）
	reverseNestedAgg := elastic.NewReverseNestedAggregation()
	compositeAgg.SubAggregation("back_to_root", reverseNestedAgg)

	// 耗时统计聚合（avg/max/min/count）
	avgDurAgg := elastic.NewAvgAggregation().Field("duration")
	maxDurAgg := elastic.NewMaxAggregation().Field("duration")
	minDurAgg := elastic.NewMinAggregation().Field("duration")
	countAgg := elastic.NewValueCountAggregation().Field("duration")
	reverseNestedAgg.SubAggregation("avg_duration", avgDurAgg)
	reverseNestedAgg.SubAggregation("max_duration", maxDurAgg)
	reverseNestedAgg.SubAggregation("min_duration", minDurAgg)
	reverseNestedAgg.SubAggregation("count", countAgg)

	// db.connection_string 聚合
	dbConnNested := elastic.NewNestedAggregation().Path("tags")
	dbConnFilter := elastic.NewFilterAggregation().Filter(elastic.NewTermQuery("tags.key", "db.connection_string"))
	dbConnTerms := elastic.NewTermsAggregation().Field("tags.value").Size(1)
	dbConnFilter.SubAggregation("db_conn_value", dbConnTerms)
	dbConnNested.SubAggregation("db_conn", dbConnFilter)
	reverseNestedAgg.SubAggregation("dbConn", dbConnNested)

	// db.name 聚合
	dbNameNested := elastic.NewNestedAggregation().Path("tags")
	dbNameFilter := elastic.NewFilterAggregation().Filter(elastic.NewTermQuery("tags.key", "db.name"))
	dbNameTerms := elastic.NewTermsAggregation().Field("tags.value").Size(1)
	dbNameFilter.SubAggregation("db_name_value", dbNameTerms)
	dbNameNested.SubAggregation("db_name", dbNameFilter)
	reverseNestedAgg.SubAggregation("dbName", dbNameNested)

	return "nested_tags", nestedTagsAgg
}

// 慢sql执行耗时统计
func buildSlowSqlTimeCostAgg() (string, elastic.Aggregation) {
	// 1. 构建子聚合：duration_stats（统计 avg/max/min/sum/count）
	statsAgg := elastic.NewStatsAggregation().
		Field("duration")

	durationRangeAggr := elastic.NewRangeAggregation().
		Field("duration").Keyed(false).
		AddRangeWithKey("0-5s", 0, 5000000).
		AddRangeWithKey("5-10s", 5000000, 10000000).
		AddRangeWithKey("10-15s", 10000000, 15000000).
		AddUnboundedToWithKey("15s+", 15000000).
		SubAggregation("duration_stats", statsAgg)
	return "slow_sql_time_cost", durationRangeAggr
}

func buildSlowSqlDetailQuery(request SlowSqlRequest) elastic.Query {
	termQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)
	timeRangeQuery := elastic.NewRangeQuery("startTimeMillis").Gte(request.StartTime * 1000).Lte(request.EndTime * 1000)
	durationQuery := elastic.NewRangeQuery("duration").Gte(request.MinDuration * 1000).Lte(request.MaxDuration * 1000)
	nestedQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", "mysql"))
	boolQuery := elastic.NewBoolQuery().Must(termQuery).Must(durationQuery).Must(timeRangeQuery).Must(nestedQuery)
	if len(request.Namespace) > 0 {
		keyTermQuery := elastic.NewTermQuery("process.tags.key", "service.namespace")
		valueTermQuery := elastic.NewTermQuery("process.tags.value", request.Namespace)
		namespaceQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(keyTermQuery).Must(valueTermQuery))
		boolQuery.Must(namespaceQuery)
	}
	if len(request.SqlTemplate) > 0 {
		sqlTemplateQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", request.SqlTemplate))
		boolQuery.Must(sqlTemplateQuery)
	}
	return boolQuery
}

// 慢sql列表统计
func buildSpecialSlowSqlQuery(request SlowSqlRequest) elastic.Query {
	termQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)
	timeRangeQuery := elastic.NewRangeQuery("startTimeMillis").Gte(request.StartTime * 1000).Lte(request.EndTime * 1000)
	//只统计大于100ms的数据
	durationQuery := elastic.NewRangeQuery("duration").Gte(request.MinDuration * 1000).Lte(request.MaxDuration * 1000)
	nestedQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", "mysql"))
	boolQuery := elastic.NewBoolQuery().Must(termQuery).Must(durationQuery).Must(timeRangeQuery).Must(nestedQuery)
	if len(request.DbConnectionString) > 0 {
		strArr := strings.Split(request.DbConnectionString, "/")
		dbConnectStr := fmt.Sprintf("mysql://%s", strArr[0])
		dbConnectNestedQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", dbConnectStr))
		boolQuery.Must(dbConnectNestedQuery)
	}
	if len(request.SqlTemplate) > 0 {
		sqlTemplateQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", request.SqlTemplate))
		boolQuery.Must(sqlTemplateQuery)
	}
	if len(request.Namespace) > 0 {
		keyTermQuery := elastic.NewTermQuery("process.tags.key", "service.namespace")
		valueTermQuery := elastic.NewTermQuery("process.tags.value", request.Namespace)
		namespaceQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(keyTermQuery).Must(valueTermQuery))
		boolQuery.Must(namespaceQuery)
	}
	return boolQuery
}

// 慢sql模版展示统计
func buildListSlowSqlTemplateQuery(request SlowSqlRequest) elastic.Query {
	termQuery := elastic.NewTermQuery("process.serviceName", request.ServiceName)
	timeRangeQuery := elastic.NewRangeQuery("startTimeMillis").Gte(request.StartTime * 1000).Lte(request.EndTime * 1000)
	durationQuery := elastic.NewRangeQuery("duration").Gte(request.MinDuration * 1000).Lte(request.MaxDuration * 1000)
	nestedQuery := elastic.NewNestedQuery("tags", elastic.NewTermQuery("tags.value", "mysql"))
	namespaceQuery := elastic.NewNestedQuery("process.tags", elastic.NewBoolQuery().Must(elastic.NewTermsQuery("process.tags.key", "service.namespace"),
		elastic.NewTermsQuery("process.tags.value", request.Namespace)))
	boolQuery := elastic.NewBoolQuery().Must(termQuery).Must(durationQuery).Must(timeRangeQuery).Must(namespaceQuery).Must(nestedQuery)
	return boolQuery
}

func buildListSlowSqlTemplateAgg() elastic.Aggregation {
	nestedTagsAgg := elastic.NewNestedAggregation().Path("tags")
	// 3.2 filter_db_statement 过滤聚合（tags.key=db.statement）
	filterDbStmtAgg := elastic.NewFilterAggregation().Filter(elastic.NewTermQuery("tags.key", "db.statement"))
	nestedTagsAgg.SubAggregation("filter_db_statement", filterDbStmtAgg)
	// 3.3 group_by_db_statement 聚合（terms 分组，size=100）
	termsAgg := elastic.NewTermsAggregation().Field("tags.value").Size(100)
	filterDbStmtAgg.SubAggregation("group_by_db_statement", termsAgg)
	return nestedTagsAgg
}

func buildSqlSqlChatAgg(request SlowSqlRequest) (string, elastic.Aggregation) {
	startTimeMillAgg := elastic.NewDateHistogramAggregation()
	startTimeMillAgg.Interval(request.ExecuteTimeGap).Format("yyyy-MM-dd HH:mm").Field("startTimeMillis")
	return "slow_sql_by_minute", startTimeMillAgg
}

// 格式化数值
func formatFloatValue(floatVal float64) string {
	return strconv.FormatFloat(floatVal/1000, 'f', 0, 64) + "ms"
}

// 格式化
func formatDbConnectionStr(dbConnNestedAggRes *elastic.AggregationSingleBucket, dbNameNestedAggRes *elastic.AggregationSingleBucket, slowSqlAgg *jaeger.SlowSqlAgg) {
	var dbConnStr string
	dbConnFilter, found := dbConnNestedAggRes.Aggregations.Filter("db_conn")
	if !found {
		logger.Errorf("dbConnFilter not found")
		return
	}

	// 获取 db_name_value 桶聚合
	dbConnTermsAgg, found := dbConnFilter.Aggregations.Terms("db_conn_value")
	if !found || len(dbConnTermsAgg.Buckets) <= 0 {
		logger.Errorf("dbConnTermsAgg not found")
		return
	}
	dbConnStr = dbConnTermsAgg.Buckets[0].Key.(string)
	var dbNameStr string // 存储数据库名称
	dbNameFilter, found := dbNameNestedAggRes.Aggregations.Filter("db_name")
	if !found {
		logger.Errorf("dbNameFilter not found")
		return
	}

	// 获取 db_name_value 桶聚合
	dbNameTermsAgg, found := dbNameFilter.Aggregations.Terms("db_name_value")
	if !found || len(dbNameTermsAgg.Buckets) <= 0 {
		logger.Errorf("dbNameTermsAgg not found")
		return
	}

	dbNameStr = dbNameTermsAgg.Buckets[0].Key.(string)
	if (len(dbConnStr) <= 0) || (len(dbNameStr) <= 0) {
		return
	}
	slowSqlAgg.DbAddress = strings.ReplaceAll(dbConnStr, "mysql://", "")
	if len(slowSqlAgg.DbAddress) > 0 {
		instanceArr := strings.Split(slowSqlAgg.DbAddress, ":")
		if len(instanceArr) > 1 {
			slowSqlAgg.DbPort, _ = strconv.Atoi(instanceArr[1])
			slowSqlAgg.DbIp = instanceArr[0]
		}
	}
	//slowSqlAgg.DbInstance = fmt.Sprintf("%s/%s", dbConnStr, dbNameStr)
	slowSqlAgg.DbName = dbNameStr
	return
}

// 查询paas实例详情
func queryPaasInstance(instanceQuery PaasInstanceQuery, apollo conf.ApolloProperties) *PaasInstanceResult {
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("queryInstance query err:%v", err)
		}
	}()
	baseURL := strings.TrimRight(apollo.AlertHubUrl, "/")
	if baseURL == "" {
		baseURL = "http://alerthub:8080"
	}
	listInstanceByIpUrl := strings.TrimLeft(apollo.ListInstanceByIpUrl, "/")
	if listInstanceByIpUrl == "" {
		listInstanceByIpUrl = "internal/v1/data-collector/instance/by-ip"
	}
	newProxyUrl := fmt.Sprintf("%s/%s?type=%s&env=%s&ip=%s&port=%d", baseURL, listInstanceByIpUrl, instanceQuery.Type, instanceQuery.Env, instanceQuery.Ip, instanceQuery.Port)
	logger.Infof("queryPaasInstance url:%s", newProxyUrl)

	client := &http.Client{Timeout: 5 * time.Second}
	req, err := http.NewRequest("GET", newProxyUrl, nil)
	if err != nil {
		logger.Errorf("queryPaasInstance build req err:%v", err)
		return nil
	}
	resp, err := client.Do(req)
	if err != nil {
		logger.Errorf("queryPaasInstance request err:%v", err)
		return nil
	}
	defer resp.Body.Close()
	decoder := json.NewDecoder(resp.Body)
	// 5. 检查状态码
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		// 读取错误响应体（可选）
		errBody, _ := io.ReadAll(resp.Body)
		logger.Errorf("error request:%s", errBody)
		return nil
	}
	var paasInstanceResult PaasInstanceResult
	if err := decoder.Decode(&paasInstanceResult); err != nil {
		logger.Errorf("json decode err:%v", err)
		return nil
	}
	jsonBytes, err := json.Marshal(paasInstanceResult)
	if err == nil {
		jsonStr := string(jsonBytes)
		logger.Infof("instance result：%s", jsonStr)
	}

	defer resp.Body.Close()
	return &paasInstanceResult
}

// 按照ip+端口去重
func uniqueIpPorts(slowSqlList []PaasInstanceQuery) []PaasInstanceQuery {
	// 1. 初始化map去重（键：IP:端口，值：空结构体）
	ipPortMap := make(map[string]PaasInstanceQuery)

	// 2. 遍历过滤+去重：首次出现的 IP:端口 保留其 env
	for _, item := range slowSqlList {
		// 过滤有效 IP/Port
		if item.Port > 0 && len(item.Ip) > 0 {
			key := fmt.Sprintf("%s:%d", item.Ip, item.Port)
			// 仅当键不存在时存入（保留首次出现的 env；若需覆盖，去掉 !ok 判断）
			if _, ok := ipPortMap[key]; !ok {
				ipPortMap[key] = item // 存储完整结构体（包含 env）
			}
		}
	}

	// 3. 转换为结构化列表返回
	var uniqueList []PaasInstanceQuery
	for _, val := range ipPortMap { // 遍历 map 值（完整结构体）
		uniqueList = append(uniqueList, val)
	}

	return uniqueList
}

// 格式化秒时间戳成字符串
func secondsToDateTime(seconds int64) string {
	// 东八区：UTC+8，偏移量 8*3600 秒
	cstLoc := time.FixedZone("CST", 8*3600)
	t := time.Unix(seconds, 0).In(cstLoc)
	//why must 2006？？
	formatStr := "2006-01-02 15:04:05"
	return t.Format(formatStr)
}

// 填充paas节点信息
func filledPaasNodeInfo(request SlowSqlRequest, result *SlowSqlPageResult, apolloProp conf.ApolloProperties) {
	paasInstanceQueryArr := make([]PaasInstanceQuery, len(result.SlowSqlPageList))
	for _, slowSql := range result.SlowSqlPageList {
		if slowSql.DbPort > 0 && len(slowSql.DbIp) > 0 {
			instanceQuery := PaasInstanceQuery{
				Ip:   slowSql.DbIp,
				Port: slowSql.DbPort,
				Env:  request.Namespace,
				Type: "MySQL",
			}
			paasInstanceQueryArr = append(paasInstanceQueryArr, instanceQuery)
		}
	}

	instanceResultMap := make(map[string]string)
	regionResultMap := make(map[string]string)
	distinctInstanceQueryList := uniqueIpPorts(paasInstanceQueryArr)
	//去重后再发起查询
	for _, instance := range distinctInstanceQueryList {
		result := queryPaasInstance(instance, apolloProp)
		logger.Infof("result:%v", result)
		if result == nil || result.Data.Id == 0 {
			continue
		}
		// 构建 map 键（IP:端口，保证唯一性）
		mapKey := fmt.Sprintf("%s:%d", instance.Ip, instance.Port)
		instanceResultMap[mapKey] = result.Data.InstanceId
		regionResultMap[mapKey] = result.Data.Region
	}

	jsonBytes, err := json.Marshal(instanceResultMap)
	if err == nil {
		jsonStr := string(jsonBytes)
		logger.Infof("instance result：%s", jsonStr)
	}

	for _, slowSql := range result.SlowSqlPageList {
		if slowSql.DbPort > 0 && len(slowSql.DbIp) > 0 {
			mapKey := fmt.Sprintf("%s:%d", slowSql.DbIp, slowSql.DbPort)
			instanceId := instanceResultMap[mapKey]
			region := regionResultMap[mapKey]
			if len(instanceId) == 0 {
				logger.Infof("instanceId:%s len is 0", instanceId)
				continue
			}
			if len(region) == 0 {
				logger.Infof("region:%s len is 0", region)
				continue
			}
			//替换db实例id
			slowSql.DbInstance = instanceId
			slowSql.DbRegion = region
			//填充跳转链接
			slowSql.DbInstanceUrl = fmt.Sprintf(apolloProp.DbInstanceUrl, request.ServiceName, secondsToDateTime(request.StartTime), secondsToDateTime(request.EndTime), request.Namespace, slowSql.DbInstance)
		}
	}
}
