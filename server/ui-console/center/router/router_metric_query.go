package router

import (
	"fmt"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/observe"
	"github.com/ccfos/nightingale/v6/pkg/util"
	"github.com/gin-gonic/gin"
	"github.com/pkg/errors"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	"strings"
	"time"
)

var ReportedMetricCacheKeyFormat = "reported_metric_cache_key_%s"
var ReportedMetricLabelCacheKeyFormat = "reported_metric_label_cache_key_%s_%s"
var ReportedLabelValueCacheKeyFormat = "label_value_key_%s_%s_%s_%d_%d_%s"

func (rt *Router) queryMetricData(c *gin.Context) {
	var queryMetricReq observe.QueryMetricDataReq
	ginx.BindJSON(c, &queryMetricReq)

	if err := queryMetricReq.Verify(); err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	resp, err := rt.ObservDataServerClient.QueryMetricData(queryMetricReq)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	metric, err := models.GetMetricRegistryByID(rt.Ctx, queryMetricReq.MetricId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	if metric == nil {
		ginx.NewRender(c).Data(nil, errors.New("metric not found"))
		return
	}

	if len(resp.MetricSeries) == 0 {
		// 至少返回一条
		resp.MetricSeries = []*observe.MetricSeriesData{{}}
	}

	for _, series := range resp.MetricSeries {
		// 填充空值
		series.ComplementNullPoint(queryMetricReq.StartTime, queryMetricReq.EndTime, resp.Step)
		// 修改序列名
		series.ChangeSeriesName(metric.MetricAlias, queryMetricReq.GroupBy, false)
	}
	ginx.NewRender(c).Data(resp, nil)
}

func (rt *Router) getReportedMetric(c *gin.Context) {
	targetId := ginx.QueryStr(c, "target_id", "")
	source := ginx.QueryStr(c, "source")
	if source == "" {
		ginx.NewRender(c).Data(nil, errors.New("source id required"))
	}
	// 从缓存中获取
	cacheMetrics := make([]string, 0)
	err := rt.redisCacheGet(fmt.Sprintf(ReportedMetricCacheKeyFormat, targetId), &cacheMetrics)
	if err == nil {
		ginx.NewRender(c).Data(cacheMetrics, nil)
		return
	} else {
		logger.Errorf("get reported metric from redis failed: %v", err)
	}

	metrics, err := rt.ObservDataServerClient.GetReportedMetric(targetId, source)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	rt.redisCacheSet(fmt.Sprintf(ReportedMetricCacheKeyFormat, targetId), metrics, time.Minute*1)

	ginx.NewRender(c).Data(metrics, nil)
}

func (rt *Router) getReportedLabels(c *gin.Context) {
	targetId := ginx.QueryStr(c, "target_id", "")
	metricKeys := ginx.QueryStr(c, "metric_keys")
	if metricKeys == "" {
		ginx.NewRender(c).Data(nil, errors.New("metricKeys required"))
		return
	}

	cacheLabels := make([]string, 0)
	err := rt.redisCacheGet(fmt.Sprintf(ReportedMetricLabelCacheKeyFormat, targetId, metricKeys), &cacheLabels)
	if err == nil {
		ginx.NewRender(c).Data(cacheLabels, nil)
		return
	} else {
		logger.Errorf("get reported metric labels from redis failed: %v", err)
	}

	metricLabelMap, err := rt.ObservDataServerClient.GetReportedLabel(targetId, metricKeys)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	labelList := make([]string, 0)
	for _, labels := range metricLabelMap {
		for _, labelName := range labels {
			labelList = append(labelList, labelName)
		}
	}
	labelList = util.Distinct(labelList)

	// 过滤屏蔽label
	labelRes := make([]string, 0)
	maskOffLabelMap := rt.ApolloProperties.MetricRegistryConfig.GetMetricMaskOffLabelMap()
	for _, label := range labelList {
		if _, ok := maskOffLabelMap[label]; !ok {
			labelRes = append(labelRes, label)
		}
	}

	rt.redisCacheSet(fmt.Sprintf(ReportedMetricLabelCacheKeyFormat, targetId, metricKeys), labelRes, time.Minute*1)

	ginx.NewRender(c).Data(labelRes, nil)
}

func (rt *Router) getLabelValues(c *gin.Context) {
	var req observe.QueryMetricLabelValuesReq
	ginx.BindJSON(c, &req)
	if err := req.Verify(); err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	labelValueCache := make(map[string][]string)
	cacheKey := fmt.Sprintf(ReportedLabelValueCacheKeyFormat,
		req.TargetId, strings.Join(req.MetricKeys, "_"), strings.Join(req.Labels, "_"), req.StartTime, req.EndTime, req.Namespace)
	err := rt.redisCacheGet(cacheKey, &labelValueCache)
	if err == nil {
		ginx.NewRender(c).Data(labelValueCache, nil)
		return
	}

	res, err := rt.ObservDataServerClient.GetLabelValues(req)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	rt.redisCacheSet(cacheKey, res, time.Minute*1)

	ginx.NewRender(c).Data(res, nil)
}

func (rt *Router) queryAlertRuleMetricData(c *gin.Context) {
	var req observe.QueryAlertRuleMetricDataReq
	ginx.BindJSON(c, &req)

	if err := req.Verify(); err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	resp, err := rt.ObservDataServerClient.QueryAlertRuleMetricData(req)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	if len(resp.MetricSeries) == 0 {
		// 至少返回一条
		resp.MetricSeries = []*observe.MetricSeriesData{{}}
	}

	mainCondition := req.GetMainMetricCondition()
	for _, series := range resp.MetricSeries {
		// 填充空值
		series.ComplementNullPoint(req.StartTime, req.EndTime, resp.Step)
		// 修改展示序列名
		series.ChangeSeriesName(mainCondition.MetricName, req.MetricAlertRule.LabelGroups, true)
	}
	ginx.NewRender(c).Data(resp, nil)
}
