package prometheus

import (
	"bytes"
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/conf"
	prometheus_model "github.com/ccfos/nightingale/v6/models/prometheus"
	"github.com/toolkits/pkg/logger"
	"io/ioutil"
	"net/http"
	"net/url"
)

type PrometheusReqParam struct {
	ServiceName     string
	StartTime       string
	EndTime         string
	Namespace       string
	MetricNamespace string
	InstanceIds     string
	CdbIp           string
	RedisIp         string
	ElasticSearchIp string
	MinTimeCost     int64
}

// 发送prometheus查询的请求体
type PrometheusQueryBody struct {
	Start string `json:"start"`
	End   string `json:"end"`
	Query string `json:"query"`
	Step  string `json:"step"`
	//查询的请求接口地址
	Api string `json:"api"`
}

var prometheusInstantApi string
var prometheusRangeQueryApi string

func InitPrometheusConfig(properties conf.ApolloProperties) {
	prometheusInstantApi = properties.PrometheusQueryApi
	prometheusRangeQueryApi = properties.PrometheusRangeQueryApi
}

// 查询告警次数
func QueryAlertCount(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "sum by (service) (increase(alerthub_service_error_counter{service=~'%s', service_namespace='%s'}))"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

// 查询cpu负载最大值趋势
func QueryServiceMaxCpuRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "max by (service_name) (process_runtime_jvm_cpu_utilization{service_name=~'%s', service_namespace='%s'}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

// 查询cpu负载平均值趋势
func QueryServiceAvgCpuRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "avg by (service_name) (process_runtime_jvm_cpu_utilization{service_name=~'%s', service_namespace='%s'}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryServiceMinCpuRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "min by (service_name) (process_runtime_jvm_cpu_utilization{service_name=~'%s', service_namespace='%s'}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryServiceAvgMemoryRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "avg(system_memory_utilization{service_instance_id=~'%s', state=\"used\"}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.InstanceIds), reqParam.StartTime, reqParam.EndTime)
}

func QueryServiceMaxMemoryRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "avg(system_memory_utilization{service_instance_id=~'%s', state=\"used\"}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.InstanceIds), reqParam.StartTime, reqParam.EndTime)
}

func QueryServiceMinMemoryRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "min(system_memory_utilization{service_instance_id=~'%s', state=\"used\"}[1m])"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.InstanceIds), reqParam.StartTime, reqParam.EndTime)
}

// 查询被调QPS
func QueryServerQps(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "sum(dubbo_provider_qps_total{service_name=~'%s',service_namespace='%s'}) + sum(rate(http_server_duration_count{" +
		"service_name=~'%s',service_namespace='%s'}[1m]))"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryP50HttpRt(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "histogram_quantile(0.50,sum(rate(http_server_duration_bucket{service_name='%s', service_namespace='%s'}[1m] )) by (le, service_name)) "
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryP90HttpRt(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "histogram_quantile(0.90,sum(rate(http_server_duration_bucket{service_name='%s', service_namespace='%s'}[1m] )) by (le, service_name)) "
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryP50DubboRt(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "histogram_quantile(0.50, sum(rate(dubbo_provider_rt_milliseconds_histogram_bucket{service_name=~'%s', service_namespace='%s'}[1m])) by (le))"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

func QueryP90DubboRt(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "histogram_quantile(0.90, sum(rate(dubbo_provider_rt_milliseconds_histogram_bucket{service_name=~'%s', service_namespace='%s'}[1m])) by (le))"
	return executeInstantQuery(fmt.Sprintf(sql, reqParam.ServiceName, reqParam.Namespace), reqParam.StartTime, reqParam.EndTime)
}

// 查询服务成功率
//func QueryServiceSuccessRate(reqParam PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
//	sql := "100 - (sum(sum_over_time(http_server_duration_count{service_name=~'%s', service_namespace=~\"prod\",biz_result_code!~\"0|\"," +
//		" abnormal!~\"true\"}[1m])) by (service_name) * 100\n/\nsum(sum_over_time(http_server_duration_count{service_name=~\"" + reqParam.serviceName + "\", " +
//		"service_namespace=~\"prod\",abnormal!~\"true\"}[1m])) by (service_name))"
//	return executeInstantQuery(sql, reqParam.startTime, reqParam.endTime)
//}

// 查询http被调成功率
func QueryHttpRequestedSuccessRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "\nround(100 -((MAX(sum(increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', " +
		"biz_result_code!~\"0|\", abnormal!~\"true\"}[1m]) ) by (service_name), 0)+" +
		"MAX(sum(increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', biz_result_code=~\"\", " +
		"http_status_code=~\"^5\\\\d{2}$\", abnormal!~\"true\"}[1m]) ) by (service_name), 0))/" +
		"MAX(sum(increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', " +
		"abnormal!~\"true\"}[1m])) by (service_name),0.00001)) * 100, 0.01)"
	return executeInstantQuery(fmt.Sprintf(sql, param.ServiceName, param.Namespace, param.ServiceName, param.Namespace, param.ServiceName, param.Namespace), param.StartTime, param.EndTime)
}

// 是否有http被调记录
func HasHttpRequestedRecord(param PrometheusReqParam) bool {
	sql := "sum(http_server_duration_count{service_name=~'%s', service_namespace=~'%s'})"
	return count(fmt.Sprintf(sql, param.ServiceName, param.Namespace), param.StartTime, param.EndTime) > 0
}

// 查询dubbo的被调成功率
func QueryDubboRequestedSuccessRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "(sum(dubbo_provider_requests_succeed_total{service_name=~'%s', service_namespace=~'%s'})  " +
		" / sum(dubbo_provider_requests_total{service_name=~'%s', service_namespace=~'%s'}) ) OR on() vector(0)"
	return executeInstantQuery(fmt.Sprintf(sql, param.ServiceName, param.Namespace, param.ServiceName, param.Namespace), param.StartTime, param.EndTime)
}

// 是否有过dubbo请求记录
func HasDubboRequestedRecord(param PrometheusReqParam) bool {
	sql := "sum(dubbo_provider_requests_succeed_total{service_name=~'%s', service_namespace=~'%s'})"
	return count(fmt.Sprintf(sql, param.ServiceName, param.Namespace), param.StartTime, param.EndTime) > 0
}

// 查询实例ip信息
func QueryInstanceInfo(param PrometheusReqParam) []*prometheus_model.ServiceNodeMetrics {
	sql := "sum by (instance) (process_runtime_jvm_system_cpu_utilization{service_name='%s',service_namespace='%s'})"
	return executeMultiInstantQuery(fmt.Sprintf(sql, param.ServiceName, param.Namespace), param.StartTime, param.EndTime)
}

func QueryRedisCmdSpeed(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_REDIS_Commands{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.RedisIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryRedisCpuUseRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_REDIS_CpuUtil{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.RedisIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryRedisMemUseRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_REDIS_MemUtil{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.RedisIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryRedisSlowQueries(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_REDIS_CmdSlow{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.RedisIp, param.Namespace), param.StartTime, param.EndTime)
}

func QueryCDBMemoryUseRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_CDB_MemoryUseRate{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.CdbIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryCDBCpuUseRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_CDB_CpuUseRate{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.CdbIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryCDBConnectionUseRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_CDB_ConnectionUseRate{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.CdbIp, param.Namespace), param.StartTime, param.EndTime)
}

func QueryCDBVolumeRate(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_CDB_VolumeRate{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.CdbIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryCDBSlowQueries(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_CDB_SlowQueries{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.CdbIp, param.Namespace), param.StartTime, param.EndTime)
}

func QueryElasticSearchMemUsageAvg(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_ES_MemUsageAvg{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.ElasticSearchIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryElasticSearchCpuUsageAvg(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_ES_CpuUsageAvg{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.ElasticSearchIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryElasticSearchSearchSpeed(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_ES_NodeSearchSpeedAvg{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.ElasticSearchIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

func QueryElasticSearchIndexSpeed(param PrometheusReqParam) *prometheus_model.ServiceNodeMetrics {
	sql := "paas_metric_gauge_ES_NodeIndexSpeedAvg{ip='%s',service_namespace='%s'}"
	return executeInstantQuery(fmt.Sprintf(sql, param.ElasticSearchIp, param.MetricNamespace), param.StartTime, param.EndTime)
}

// 范围数值 (返回多结果对象)
func executeRangeQuery(sql string, startTime string, endTime string, step string) []*prometheus_model.ServiceNodeMetrics {
	var queryResp prometheus_model.MetricRangeQueryRespModel
	var queryBody = PrometheusQueryBody{
		Query: sql,
		Start: startTime,
		End:   endTime,
		Step:  step,
		Api:   prometheusRangeQueryApi,
	}
	queryResp = doRangeQuery(queryBody)
	queryResp.CheckRangeQueryRespStatusSuccess()
	resultList := queryResp.Data.Result
	logger.Infof("Query resultList: %v", resultList)
	//多个服务的指标
	serviceNodeMetricsList := []*prometheus_model.ServiceNodeMetrics{}
	if len(resultList) == 0 {
		logger.Infof("resultList is nil")
		return nil
	}
	for _, result := range resultList {
		eachMetric := result.Metric
		logger.Infof("metric is: %v", eachMetric)
		nodeMetrics := new(prometheus_model.ServiceNodeMetrics)
		nodeMetrics.SqlTemplateBody = eachMetric.SqlBodyTemplate
		serviceNodeMetricsList = append(serviceNodeMetricsList, nodeMetrics)
	}
	return serviceNodeMetricsList
}

// 即时查询（返回单结果）
func executeInstantQuery(sql string, startTime string, endTime string) *prometheus_model.ServiceNodeMetrics {
	serviceNodeMetricsList := executeMultiInstantQuery(sql, startTime, endTime)
	if len(serviceNodeMetricsList) == 0 {
		return nil
	}
	//单个指标项的返回
	return serviceNodeMetricsList[0]
}

// 即时查询 (返回多结果对象)
func executeMultiInstantQuery(sql string, startTime string, endTime string) []*prometheus_model.ServiceNodeMetrics {
	var queryResp prometheus_model.MetricQueryRespModel
	var queryBody = PrometheusQueryBody{
		Query: sql,
		Start: startTime,
		End:   endTime,
		Step:  "",
		Api:   prometheusInstantApi,
	}
	queryResp = doInstantQuery(queryBody)
	queryResp.CheckStatusSuccess()
	metricList := queryResp.Data.Result
	//多个服务的指标
	serviceNodeMetricsList := []*prometheus_model.ServiceNodeMetrics{}
	if len(metricList) == 0 {
		return nil
	}
	for _, eachMetric := range metricList {
		if len(eachMetric.Value) == 0 {
			continue
		}
		nodeMetrics := new(prometheus_model.ServiceNodeMetrics)
		nodeMetrics.Value = eachMetric.Value[1].(string)
		nodeMetrics.ServiceName = eachMetric.Metric.Service
		nodeMetrics.Instance = eachMetric.Metric.Instance
		nodeMetrics.SqlTemplateBody = eachMetric.Metric.SqlTemplateBody
		serviceNodeMetricsList = append(serviceNodeMetricsList, nodeMetrics)
	}
	return serviceNodeMetricsList
}

// 统计返回个数
func count(sql string, startTime string, endTime string) int {
	var queryResp prometheus_model.MetricQueryRespModel
	var queryBody = PrometheusQueryBody{
		Query: sql,
		Start: startTime,
		End:   endTime,
		Api:   prometheusInstantApi,
	}
	queryResp = doInstantQuery(queryBody)
	queryResp.CheckStatusSuccess()
	metricList := queryResp.Data.Result
	return len(metricList)
}

// 发送prometheus查询的请求
func doRangeQuery(queryBody PrometheusQueryBody) prometheus_model.MetricRangeQueryRespModel {
	client := &http.Client{}
	// 请求体
	formValues := url.Values{}
	formValues.Set("query", queryBody.Query)
	formValues.Set("start", queryBody.Start)
	formValues.Set("end", queryBody.End)
	if len(queryBody.Step) > 0 {
		formValues.Set("step", queryBody.Step)
	}
	formDataStr := formValues.Encode()
	formDataBytes := []byte(formDataStr)
	formBytesReader := bytes.NewReader(formDataBytes)
	//生成post请求
	client = &http.Client{}
	logger.Infof("apiAddress: %s", queryBody.Api)
	req, _ := http.NewRequest("POST", queryBody.Api, formBytesReader)
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")

	resp, _ := client.Do(req)
	defer resp.Body.Close()
	body, _ := ioutil.ReadAll(resp.Body)
	var queryResp prometheus_model.MetricRangeQueryRespModel
	json.Unmarshal(body, &queryResp)
	logger.Infof("sql:%s,resp:%s", queryBody.Query, string(body))
	return queryResp
}

// 发送prometheus查询的请求
func doInstantQuery(queryBody PrometheusQueryBody) prometheus_model.MetricQueryRespModel {
	client := &http.Client{}
	// 请求体
	formValues := url.Values{}
	formValues.Set("query", queryBody.Query)
	formValues.Set("start", queryBody.Start)
	formValues.Set("end", queryBody.End)
	if len(queryBody.Step) > 0 {
		formValues.Set("step", queryBody.Step)
	}
	formDataStr := formValues.Encode()
	formDataBytes := []byte(formDataStr)
	formBytesReader := bytes.NewReader(formDataBytes)
	//生成post请求
	client = &http.Client{}
	logger.Infof("apiAddress: %s", queryBody.Api)
	req, _ := http.NewRequest("POST", queryBody.Api, formBytesReader)
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")

	resp, _ := client.Do(req)
	defer resp.Body.Close()
	body, _ := ioutil.ReadAll(resp.Body)
	var queryResp prometheus_model.MetricQueryRespModel
	json.Unmarshal(body, &queryResp)
	logger.Infof("sql:%s,resp:%s", queryBody.Query, string(body))
	return queryResp
}
