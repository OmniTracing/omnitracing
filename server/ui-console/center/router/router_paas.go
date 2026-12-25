package router

import (
	"context"
	"fmt"
	"time"

	pkgprom "github.com/ccfos/nightingale/v6/pkg/prom"
	"github.com/gin-gonic/gin"
	"github.com/prometheus/common/model"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

type MonitorPeriodEnum struct {
	Start  int64
	End    int64
	Period int64
}

// 监控粒度说明
// 这里监控粒度比较粗
var MonitorPeriodEnumList = []MonitorPeriodEnum{
	// (0h, 24h] 5s
	{Start: 0, End: (time.Duration(24) * time.Hour).Milliseconds() / 1000, Period: 5},
	// (24h, 2d] 1min
	{Start: (time.Duration(24) * time.Hour).Milliseconds() / 1000, End: (time.Duration(48) * time.Hour).Milliseconds() / 1000, Period: 60},
	// (2d, 7d] 5min
	{Start: (time.Duration(48) * time.Hour).Milliseconds() / 1000, End: (time.Duration(168) * time.Hour).Milliseconds() / 1000, Period: 300},
	// (7d, 30d] 1hour
	{Start: (time.Duration(168) * time.Hour).Milliseconds() / 1000, End: (time.Duration(720) * time.Hour).Milliseconds() / 1000, Period: 3600},
	// (30d, 365d] 6hour
	{Start: (time.Duration(720) * time.Hour).Milliseconds() / 1000, End: (time.Duration(8760) * time.Hour).Milliseconds() / 1000, Period: 21600},
}

type PaasMonitorData struct {
	Metric     model.Metric                `json:"metric"`
	Values     []model.SampleValue         `json:"values"`
	Timestamps []model.Time                `json:"timestamps"`
	Histograms []model.SampleHistogramPair `json:"histograms"`
}

type PaasMonitorReq struct {
	StartTime  int64  `json:"start_time"`
	EndTime    int64  `json:"end_time"`
	InstanceId string `json:"instance_id"`
	PaasType   string `json:"paas_type"`
	MetricName string `json:"metric_name"`
	Period     int64  `json:"period_name"`
}

// 查询单个实例的指标数据
func (rt *Router) QuerySingleInstanceMonitorData(req PaasMonitorReq) *PaasMonitorData {
	gap := req.EndTime - req.StartTime
	if gap < 0 || req.Period <= 0 {
		logger.Errorf("invalid gap time %d or period %d", gap, req.Period)
		return nil
	}
	// 最多30000个数据点
	maxPointsCount := int64(30000)
	if (gap / req.Period) > maxPointsCount {
		// 根据时间范围选择合适的period
		for _, enum := range MonitorPeriodEnumList {
			if gap > enum.Start && gap <= enum.End {
				req.Period = enum.Period
				break
			}
		}
	}
	properties := rt.ApolloProperties
	promClients := rt.PromClients
	cli := promClients.GetCli(properties.DefaultDatasourceId)
	if cli == nil {
		logger.Errorf("get prometheus client fail")
		return nil
	}
	r := pkgprom.Range{
		Start: time.Unix(req.StartTime, 0),
		End:   time.Unix(req.EndTime, 0),
		Step:  time.Duration(req.Period) * time.Second,
	}
	qlFmt := properties.PaasPromQl
	promql := fmt.Sprintf(qlFmt, req.PaasType, req.MetricName, req.InstanceId, properties.Env)
	// 查询ql
	resp, warnings, err := cli.QueryRange(context.Background(), promql, r)
	// 获取返回值
	items, ok := resp.(model.Matrix)
	if !ok {
		logger.Errorf("QueryRange error, promql : %v, error : %v, warnings : %v", promql, err, warnings)
		return nil
	}
	var lst []PaasMonitorData
	if len(items) > 0 {
		for _, item := range items {
			length := len(item.Values)
			sampleValues := make([]model.SampleValue, length)
			times := make([]model.Time, length)
			for i2, value := range item.Values {
				sampleValues[i2] = value.Value
				times[i2] = value.Timestamp
			}
			monitorData := PaasMonitorData{
				Metric:     item.Metric,
				Histograms: item.Histograms,
				Values:     sampleValues,
				Timestamps: times,
			}
			lst = append(lst, monitorData)
		}
	}
	if len(lst) > 0 {
		return &lst[0]
	}
	return nil
}

// 获取paas的监控数据
func (rt *Router) paasMetricMonitorData(c *gin.Context) {
	now := time.Now()
	startTime := ginx.QueryInt64(c, "startTime", now.Add(-time.Duration(1)*time.Hour).Unix())
	endTime := ginx.QueryInt64(c, "endTime", now.Unix())
	instanceId := ginx.QueryStr(c, "instanceId")
	paasType := ginx.QueryStr(c, "paasType")
	metricName := ginx.QueryStr(c, "metricName")
	period := ginx.QueryInt64(c, "period", 5)

	gap := endTime - startTime
	if gap < 0 {
		ginx.NewRender(c).Message("开始时间不能大于结束时间")
		return
	}
	// 最多30000个数据点
	maxPointsCount := int64(30000)
	if (gap / period) > maxPointsCount {
		// 根据时间范围选择合适的period
		for _, enum := range MonitorPeriodEnumList {
			if gap > enum.Start && gap <= enum.End {
				period = enum.Period
				break
			}
		}
	}
	properties := rt.ApolloProperties
	promClients := rt.PromClients
	cli := promClients.GetCli(properties.DefaultDatasourceId)
	if cli == nil {
		ginx.NewRender(c).Message("get client error")
		return
	}
	r := pkgprom.Range{
		Start: time.Unix(startTime, 0),
		End:   time.Unix(endTime, 0),
		Step:  time.Duration(period) * time.Second,
	}
	// ql
	//qlFmt := "round (paas_metric_gauge_%s_%s{instance_id=\"%s\", service_namespace=~\"%s\"}, 0.01)"
	qlFmt := properties.PaasPromQl
	promql := fmt.Sprintf(qlFmt, paasType, metricName, instanceId, properties.Env)
	// 查询ql
	resp, warnings, err := cli.QueryRange(context.Background(), promql, r)
	// 获取返回值
	items, ok := resp.(model.Matrix)
	if !ok {
		logger.Errorf("QueryRange error, promql : %v, error : %v, warnings : %v", promql, err, warnings)
		ginx.NewRender(c).Message(err)
		return
	}
	var lst []PaasMonitorData
	if len(items) > 0 {
		for _, item := range items {
			length := len(item.Values)
			sampleValues := make([]model.SampleValue, length)
			times := make([]model.Time, length)
			for i2, value := range item.Values {
				sampleValues[i2] = value.Value
				times[i2] = value.Timestamp
			}
			monitorData := PaasMonitorData{
				Metric:     item.Metric,
				Histograms: item.Histograms,
				Values:     sampleValues,
				Timestamps: times,
			}
			lst = append(lst, monitorData)
		}
	}
	ginx.NewRender(c).Data(lst, err)
}
