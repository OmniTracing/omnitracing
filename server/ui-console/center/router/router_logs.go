package router

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"errors"
	"github.com/ccfos/nightingale/v6/pkg/observe"
	"github.com/redis/go-redis/v9"
	"math/rand"
	"runtime"
	"strconv"
	"time"

	"fmt"
	"net/http"
	netUrl "net/url"

	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

type BaseQuery struct {
	Query            string   `json:"query"`
	Start            int64    `json:"start"`
	End              int64    `json:"end"`
	Field            string   `json:"field"`
	Limit            int64    `json:"limit"`
	Offset           int64    `json:"offset"`
	Step             int64    `json:"step"`
	SortType         int8     `json:"sortType"`
	LogBodys         []string `json:"logBodys"`
	Depth            int      `json:"depth"`
	MaxChild         int      `json:"maxChild"`
	SimTh            float64  `json:"simTh"`
	RoundTimes       int      `json:"roundTimes"`
	SessionKey       string   `json:"sessionKey"`
	Page             int      `json:"page"`
	PageSize         int      `json:"pageSize"`
	LogQl            string   `json:"logQl"`
	PlaceHolderIndex int      `json:"placeHolderIndex"`
	PlaceHolderChar  string   `json:"placeHolderChar"`
	Template         string   `json:"template"`
}

type LogFormat struct {
	LogTemplate []*observe.LogCluster `json:"logTemplate"`
	IsEnd       bool                  `json:"isEnd"`
	Total       int                   `json:"total"`
}

const sessionKeyFormat = "nightingale:log_template:%s"
const logTemplateZSetKeyFormat = "nightingale:log_template:zset:%s"
const eachLoadLogCount = 200

func (rt *Router) query(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)

	if q.Limit <= 0 || q.Limit > 1000 {
		sendClientErrorResponse(c, 400, "limit must be greater than 0, less than 1k")
		return
	}

	if q.Start == 0 || q.End == 0 {
		q.Start, q.End = SetDefaultTimeRange(q.Start, q.End)
	}

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("offset", fmt.Sprintf("%d", q.Offset))
	formParams.Add("limit", fmt.Sprintf("%d", q.Limit))
	formParams.Add("start", fmt.Sprintf("%d", q.Start))
	formParams.Add("end", fmt.Sprintf("%d", q.End))
	formParams.Add("sortType", fmt.Sprintf("%d", q.SortType))

	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/query", formParams, *c.Request, c.Writer)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

}

// 初始化日志模版查询会话
func (rt *Router) initLogQuerySession(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)
	queryBody := map[string]string{
		"query": q.Query,
		"start": fmt.Sprintf("%d", q.Start),
		"end":   fmt.Sprintf("%d", q.End),
	}
	randomToken := randomString(16)
	key := fmt.Sprintf(sessionKeyFormat, randomToken)
	logger.Infof("query token:%s", key)
	queryBodyJson, _ := json.Marshal(queryBody)
	rt.Redis.Set(c, key, queryBodyJson, time.Minute*60)
	ginx.NewRender(c).Data(randomToken, nil)
}

// 核对sessionKey参数
func (rt *Router) checkSessionKey(c *gin.Context, sessionKey string) map[string]string {
	if sessionKey == "" {
		logger.Infof("session key is empty")
		return nil
	}
	key := fmt.Sprintf(sessionKeyFormat, sessionKey)
	queryBody := rt.Redis.Get(c, key)
	if queryBody.Val() == "" {
		logger.Infof("session key %s not found", key)
		return nil
	}

	queryBodyJsonStr := queryBody.Val()
	var queryBodyMap map[string]string
	json.Unmarshal([]byte(queryBodyJsonStr), &queryBodyMap)
	if queryBodyMap["query"] == "" || queryBodyMap["start"] == "" || queryBodyMap["end"] == "" {
		return nil
	}
	return queryBodyMap
}

func (rt *Router) listFieldValues(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)

	template := q.Template
	if template == "" {
		sendClientErrorResponse(c, 400, "template parameter is required")
		return
	}

	formParams := netUrl.Values{}
	formParams.Add("offset", "0")
	formParams.Add("limit", strconv.Itoa(eachLoadLogCount))
	formParams.Add("sortType", "1")
	formParams.Add("query", q.Query)
	formParams.Add("start", strconv.FormatInt(q.Start, 10))
	formParams.Add("end", strconv.FormatInt(q.End, 10))
	logger.Infof("formParams: %v", formParams)
	logs, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", formParams, c)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	var logPatternsMap map[string][]string
	var logPatternsSort []string
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatterns), &logPatternsMap)
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatternsSort), &logPatternsSort)
	drain := rt.Drain.InitDefaultDrain(logPatternsMap, logPatternsSort)
	wildCard, typeCount, _ := drain.GetWildcardInfo(template, q.PlaceHolderIndex)
	logger.Infof("模板: %s,通配符[%d]: %s ,这是第 %d 个 %s 类型的通配符", template, q.PlaceHolderIndex, wildCard, typeCount, wildCard)
	logPlaceHolders := drain.FindMatchValue(parseLogTemplates(logs), typeCount-1, wildCard)
	defer func() {
		if err := recover(); err != nil {
			logger.Errorf("load more err:%v", err)
		}
		drain.Reset()
	}()

	//解析日志内容，获取模版变量
	ginx.NewRender(c).Data(logPlaceHolders, nil)
}

func (rt *Router) pageTemplates(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)
	sessionBody := rt.checkSessionKey(c, q.SessionKey)
	if sessionBody == nil {
		sendClientErrorResponse(c, 400, "sessionKey parameter error")
		return
	}

	zsetKey := fmt.Sprintf(logTemplateZSetKeyFormat, q.SessionKey)

	if q.Page <= 0 {
		q.Page = 1
	}
	if q.PageSize <= 0 || q.PageSize > 100 {
		q.PageSize = 20
	}

	start := (q.Page - 1) * q.PageSize
	end := start + q.PageSize - 1

	zsetResult, err := rt.Redis.ZRevRangeWithScores(c, zsetKey, int64(start), int64(end)).Result()
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}

	total, err := rt.Redis.ZCard(c, zsetKey).Result()
	if err != nil {
		sendClientErrorResponse(c, 500, "zCard redis error,internal server error")
		return
	}

	result := make([]map[string]interface{}, len(zsetResult))
	var logPatternsMap map[string][]string
	var logPatternsSort []string
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatterns), &logPatternsMap)
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatternsSort), &logPatternsSort)
	drain := rt.Drain.InitDefaultDrain(logPatternsMap, logPatternsSort)
	for i, z := range zsetResult {
		result[i] = map[string]interface{}{
			"template": z.Member,
			"logQl":    drain.LogTemplateConvertToLogQl(z.Member),
			"count":    int64(z.Score),
			"rank":     start + i + 1, // 排名（从1开始）
		}
	}

	drain.Reset()
	ginx.NewRender(c).Data(gin.H{
		"list":  result,
		"total": total,
		"page":  q.Page,
		"size":  q.PageSize,
	}, nil)
}

func (rt *Router) loadMore(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)
	sessionBody := rt.checkSessionKey(c, q.SessionKey)
	if sessionBody == nil {
		sendClientErrorResponse(c, 400, "sessionKey parameter error")
		return
	}

	var logPatternsMap map[string][]string
	var logPatternsSort []string
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatterns), &logPatternsMap)
	json.Unmarshal([]byte(rt.ApolloProperties.LogFormatPatternsSort), &logPatternsSort)
	drain := rt.Drain.InitDefaultDrain(logPatternsMap, logPatternsSort)
	defer func() {
		if err := recover(); err != nil {
			buf := make([]byte, 4096)
			n := runtime.Stack(buf, false)
			stackInfo := string(buf[:n])
			logger.Errorf("load more panic: %v\nstack trace:\n%s", err, stackInfo)
		}
		drain.Reset()
	}()

	latestOffset := sessionBody["offset"]
	if latestOffset == "" {
		latestOffset = "0"
	}
	latestOffsetInt, _ := strconv.Atoi(latestOffset)

	// 优先尝试从ZSet加载缓存，如果失败则回退到JSON格式缓存
	zsetKey := fmt.Sprintf(logTemplateZSetKeyFormat, q.SessionKey)
	zsetResult, err := rt.Redis.ZRevRangeWithScores(c, zsetKey, 0, -1).Result()
	if err != nil {
		logger.Infof("loadMore zset error:%+v", err)
		sendClientErrorResponse(c, 500, "load more error")
		return
	}
	if len(zsetResult) > 0 {
		// 从ZSet数据重建LogCluster对象
		var clustersFromZSet []*observe.LogCluster
		for _, z := range zsetResult {
			template := z.Member
			if template != "" {
				cluster := &observe.LogCluster{
					Template: template,
					Count:    int(z.Score),
					LogQL:    drain.LogTemplateConvertToLogQl(template),
				}
				clustersFromZSet = append(clustersFromZSet, cluster)
			}
		}
		if len(clustersFromZSet) > 0 {
			drain.LoadClusters(clustersFromZSet)
		}
	}

	isEnd, latestOffsetInt := rt.processLogQueryLoop(c, sessionBody, drain, latestOffsetInt)

	if !isEnd {
		sessionBody["offset"] = strconv.Itoa(latestOffsetInt)
		queryBodyJson, _ := json.Marshal(sessionBody)
		rt.Redis.Set(c, fmt.Sprintf(sessionKeyFormat, q.SessionKey), queryBodyJson, time.Minute*60)
	}
	clusters := drain.GetClusters()

	// 将日志模板存入Redis zSet
	rt.loadLogTemplateInZset(c, clusters, q.SessionKey)
	drain.Reset()

	ginx.NewRender(c).Data(gin.H{
		"isEnd":  isEnd,
		"offset": latestOffsetInt,
	}, nil)
}

// 将日志模版加载到ZSet中，方便做分页查询
func (rt *Router) loadLogTemplateInZset(c *gin.Context, clusters []*observe.LogCluster, sessionKey string) {
	zsetKey := fmt.Sprintf(logTemplateZSetKeyFormat, sessionKey)
	hasMember := false
	//先删除之前的缓存记录，替换新的缓存
	rt.Redis.Del(c, zsetKey)
	for _, cluster := range clusters {
		if cluster.Template != "" && cluster.Count > 0 {
			rt.Redis.ZAdd(c, zsetKey, redis.Z{
				Score:  float64(cluster.Count),
				Member: cluster.Template,
			})
			hasMember = true
		}
	}
	if hasMember {
		rt.Redis.Expire(c, zsetKey, time.Minute*120)
	}
}

// 处理日志查询循环逻辑
func (rt *Router) processLogQueryLoop(c *gin.Context, sessionBody map[string]string, drain *observe.Drain, latestOffsetInt int) (bool, int) {
	isEnd := false
	totalLogs := 0
	//一次1000条日志,每次200条,一共5次
	for i := 0; i < 5; i++ {
		currentOffset := latestOffsetInt + i*eachLoadLogCount
		formParams := netUrl.Values{}
		nextOffset := fmt.Sprintf("%d", currentOffset)
		formParams.Add("offset", nextOffset)
		formParams.Add("limit", strconv.Itoa(eachLoadLogCount))
		formParams.Add("sortType", "1")
		formParams.Add("query", sessionBody["query"])
		formParams.Add("start", sessionBody["start"])
		formParams.Add("end", sessionBody["end"])
		logger.Infof("formParams: %v", formParams)
		logs, err := rt.ObservDataServerClient.FetchWebFluxLogStream("/v1/api_server/log/query", formParams, c)
		if err != nil {
			sendClientErrorResponse(c, 500, "log query internal server error")
			return isEnd, latestOffsetInt
		}
		logMsgList := parseLogTemplates(logs)
		drain.BatchAddLogs(logMsgList)
		totalLogs = totalLogs + len(logMsgList)

		if len(logs) < eachLoadLogCount {
			logger.Infof("query log result is less than %d,current size is: %d", eachLoadLogCount, len(logs))
			isEnd = true
			break
		}
	}
	// 更新总偏移量为初始偏移量 + 1000（5次 * 200条）
	latestOffsetInt = latestOffsetInt + totalLogs
	return isEnd, latestOffsetInt
}

func (rt *Router) tail(c *gin.Context) {
	//streamCtx, cancel := context.WithTimeout(context.Background(), 0)
	//defer cancel()
	//
	//go func() {
	//	select {
	//	case <-c.Request.Context().Done():
	//		logger.Infof("Client disconnected: %v", c.Request.Context().Err())
	//		cancel()
	//	case <-streamCtx.Done():
	//		// streamCtx 已被取消，退出 goroutine
	//	}
	//}()

	var q BaseQuery
	ginx.BindJSON(c, &q)

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("start", fmt.Sprintf("%d", q.Start))
	formParams.Add("end", fmt.Sprintf("%d", q.End))
	formParams.Add("offset", fmt.Sprintf("%d", q.Offset))

	//req := c.Request.Clone(streamCtx)
	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/tail", formParams, *c.Request, c.Writer)
	if err != nil {
		if errors.Is(err, context.Canceled) || errors.Is(err, context.DeadlineExceeded) {
			logger.Infof("Stream cancelled: %v", err)
			return
		}
		logger.Errorf("Tail proxy error: %v", err)
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
}

func (rt *Router) hitStat(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)

	if q.Start == 0 || q.End == 0 {
		q.Start, q.End = SetDefaultTimeRange(q.Start, q.End)
	}

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("start", fmt.Sprintf("%d", q.Start))
	formParams.Add("end", fmt.Sprintf("%d", q.End))
	formParams.Add("field", q.Field)
	formParams.Add("step", fmt.Sprintf("%d", q.Step))

	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/hitstat", formParams, *c.Request, c.Writer)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
}

func (rt *Router) fieldNames(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)

	if q.Start == 0 || q.End == 0 {
		q.Start, q.End = SetDefaultTimeRange(q.Start, q.End)
	}

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("start", fmt.Sprintf("%d", q.Start))
	formParams.Add("end", fmt.Sprintf("%d", q.End))

	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/field_names", formParams, *c.Request, c.Writer)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
}

func (rt *Router) streams(c *gin.Context) {
	var q struct {
		Query string `json:"query"`
		Start int64  `json:"start"`
		End   int64  `json:"end"`
	}
	ginx.BindJSON(c, &q)

	start, end := SetDefaultTimeRange(q.Start, q.End)

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("start", fmt.Sprintf("%d", start))
	formParams.Add("end", fmt.Sprintf("%d", end))

	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/streams", formParams, *c.Request, c.Writer)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
}

func (rt *Router) getLogRuleOptions(c *gin.Context) {
	options := make(map[string]interface{})
	options["operators"] = rule.LogOperatorOptions
	ginx.NewRender(c).Data(options, nil)
}

func (rt *Router) fieldValues(c *gin.Context) {
	var q BaseQuery
	ginx.BindJSON(c, &q)

	if q.Field == "" {
		sendClientErrorResponse(c, 400, "field parameter is required")
		return
	}

	if q.Limit == 0 {
		sendClientErrorResponse(c, 400, "limit parameter is required")
		return
	}

	if q.Start == 0 || q.End == 0 {
		q.Start, q.End = SetDefaultTimeRange(q.Start, q.End)
	}

	formParams := netUrl.Values{}
	formParams.Add("query", q.Query)
	formParams.Add("field", q.Field)
	formParams.Add("limit", fmt.Sprintf("%d", q.Limit))
	formParams.Add("start", fmt.Sprintf("%d", q.Start))
	formParams.Add("end", fmt.Sprintf("%d", q.End))

	err := rt.ObservDataServerClient.LogStorageQuery("/v1/api_server/log/field_values", formParams, *c.Request, c.Writer)
	if err != nil {
		sendClientErrorResponse(c, 500, "internal server error")
		return
	}
}

//func (rt *Router) queryLogStatTest(c *gin.Context) {
//	var q BaseQuery
//	ginx.BindJSON(c, &q)
//
//	if q.Query == "" {
//		sendClientErrorResponse(c, 400, "query parameter is required")
//		return
//	}
//
//	value, err := rt.ObservDataServerClient.FetchLogStat(q.Query)
//	if err != nil {
//		logger.Errorf("Fetch log stat error: %v\n", err)
//		sendClientErrorResponse(c, 500, fmt.Sprintf("internal server error: %v", err))
//		return
//	}
//
//	c.JSON(http.StatusOK, gin.H{
//		"code": 0,
//		"msg":  "success",
//		"data": value,
//	})
//}

func SetDefaultTimeRange(start, end int64) (int64, int64) {
	now := time.Now().Unix()
	if start == 0 {
		start = now - 3600
	}
	if end == 0 {
		end = now
	}
	return start, end
}

func sendClientErrorResponse(c *gin.Context, code int, message string) {
	c.JSON(http.StatusOK, gin.H{
		"code": code,
		"msg":  message,
	})
}

// 生成随机字符串
func randomString(n int) string {
	b := make([]byte, n)
	_, _ = rand.Read(b)
	return base64.URLEncoding.EncodeToString(b)
}

// 解析日志模板转换为字符串数组集合
func parseLogTemplates(logDataResp []observe.LogDataResp) []string {
	logContentList := []string{}
	for i := range logDataResp {
		logMap := logDataResp[i].Log
		if msg, exists := logMap["_msg"]; exists {
			// 安全地将msg转换为字符串
			if msgStr, ok := msg.(string); ok {
				logContentList = append(logContentList, msgStr)
			}
		}
	}
	return logContentList
}
