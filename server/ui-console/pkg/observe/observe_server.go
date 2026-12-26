package observe

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	netUrl "net/url"
	"strings"
	"time"

	"github.com/prometheus/common/model"
	"github.com/toolkits/pkg/logger"
)

type ObservDataServerClient struct {
	namespace  string
	baseURL    string
	httpClient *http.Client
}

// 对应日志服务返回的数据
type LogDataResp struct {
	Idx     int64                  `json:"idx"`
	HasMore bool                   `json:"hasMore"`
	Log     map[string]interface{} `json:"log"`
}

const (
	queryMetricData          = "/v1/api_server/query_metric_data"
	getReportedMetric        = "/v1/api_server/reported_metric"
	getReportedLabel         = "/v1/api_server/reported_label"
	getLabelValues           = "/v1/api_server/label_values"
	genMetricPromQl          = "/v1/api_server/gen_metric_prom_ql"
	genAlertQl               = "/v1/api_server/gen_alert_ql"
	queryAlertRuleMetricData = "/v1/api_server/alert_rule_query_range"

	logFieldValuesPath = "/v1/api_server/log_fields"
)

func NewObservDataServerClient(baseURL string, namespace string) (*ObservDataServerClient, error) {
	baseURL = strings.TrimRight(strings.TrimSpace(baseURL), "/")
	if baseURL == "" {
		return nil, fmt.Errorf("observer url is empty")
	}

	httpClient := &http.Client{
		Timeout: time.Duration(3000) * time.Millisecond,
	}

	return &ObservDataServerClient{
		namespace:  namespace,
		baseURL:    baseURL,
		httpClient: httpClient,
	}, nil
}

func (oc *ObservDataServerClient) QueryMetricData(req QueryMetricDataReq) (*QueryMetricDataResp, error) {
	resp := &QueryMetricDataResp{}
	err := oc.post(queryMetricData, req, resp)
	if err != nil {
		return nil, err
	}

	return resp, err
}

func (oc *ObservDataServerClient) GetMetricPromQl(req QueryMetricDataReq) (string, error) {
	if req.StartTime == 0 {
		req.StartTime = time.Now().Unix()
	}
	if req.EndTime == 0 {
		req.EndTime = time.Now().Unix()
	}
	if req.Namespace == "" {
		req.Namespace = "prod"
	}
	if req.Step == 0 {
		req.Step = 60
	}
	promql := ""
	err := oc.post(genMetricPromQl, req, &promql)
	if err != nil {
		return "", err
	}
	return promql, nil
}

func (oc *ObservDataServerClient) GetReportedMetric(targetId string, source string) ([]string, error) {
	params := netUrl.Values{}
	params.Add("target_id", targetId)
	params.Add("source", source)
	respData := make([]string, 0)
	err := oc.get(getReportedMetric, params, &respData)
	if err != nil {
		return nil, err
	}

	return respData, nil
}

func (oc *ObservDataServerClient) GetReportedLabel(targetId string, metricKeys string) (map[string][]string, error) {
	params := netUrl.Values{}
	params.Add("target_id", targetId)
	params.Add("metric_keys", metricKeys)
	respData := make(map[string][]string)
	err := oc.get(getReportedLabel, params, &respData)
	if err != nil {
		return nil, err
	}
	return respData, nil
}

func (oc *ObservDataServerClient) GetLabelValues(req QueryMetricLabelValuesReq) (map[string][]string, error) {
	respData := make(map[string][]string)
	err := oc.post(getLabelValues, req, &respData)
	if err != nil {
		return nil, err
	}
	return respData, nil
}

func (oc *ObservDataServerClient) GenMetricGroupAlertRuleQl(req MetricAlertRuleRequest) (*GenAlertRuleQlResponse, error) {
	response := &GenAlertRuleQlResponse{}
	err := oc.post(genAlertQl, req, response)
	if err != nil {
		return nil, err
	}
	return response, nil
}

func (oc *ObservDataServerClient) QueryAlertRuleMetricData(req QueryAlertRuleMetricDataReq) (*QueryMetricDataResp, error) {
	resp := &QueryMetricDataResp{}
	err := oc.post(queryAlertRuleMetricData, req, resp)
	if err != nil {
		return nil, err
	}

	return resp, err
}

func (oc *ObservDataServerClient) post(path string, requestData interface{}, respData interface{}) error {
	return oc.postWithParams(path, nil, requestData, respData)
}

func (oc *ObservDataServerClient) postWithParams(path string, params netUrl.Values, requestData interface{}, respData interface{}) error {
	// 组装请求体
	url, err := oc.getOriginL5Url()
	if err != nil {
		return err
	}
	url = url + path

	if params != nil && len(params) > 0 {
		url = url + "?" + params.Encode()
	}

	var requestBody []byte
	if requestData != nil {
		requestBody, err = json.Marshal(requestData)
		if err != nil {
			return fmt.Errorf("marshal request data failed: %w", err)
		}
	}

	req, err := http.NewRequest("POST", url, bytes.NewBuffer(requestBody))
	if err != nil {
		return fmt.Errorf("observe server post request err: %s, url: %s", err.Error(), url)
	}

	req.Header.Set("Content-Type", "application/json")

	// 发送请求
	resp, err := http.DefaultClient.Do(req)
	if err != nil {
		return fmt.Errorf("observe server post request err: %s, url: %s", err.Error(), url)
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	if resp.StatusCode != http.StatusOK {
		body, _ := io.ReadAll(resp.Body)
		return fmt.Errorf("request failed with status %d: %s", resp.StatusCode, string(body))
	}

	// 处理响应
	var baseResponse BaseResponse
	if err := json.NewDecoder(resp.Body).Decode(&baseResponse); err != nil {
		return fmt.Errorf("decode response failed: %w", err)
	}

	if !baseResponse.isOK() {
		return fmt.Errorf("observe server post failed: %s", baseResponse.Message)
	}

	if err := json.Unmarshal(baseResponse.Data, respData); err != nil {
		return fmt.Errorf("unmarshal data failed: %w", err)
	}

	return nil
}

func (oc *ObservDataServerClient) get(path string, params netUrl.Values, respData interface{}) error {
	// 组装请求
	url, err := oc.getOriginL5Url()
	if err != nil {
		return err
	}
	url = url + path

	if len(params) > 0 {
		url = url + "?" + params.Encode()
	}

	req, err := http.NewRequest("GET", url, nil)
	if err != nil {
		return err
	}

	// 发送请求
	resp, err := oc.httpClient.Do(req)
	if err != nil {
		return err
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("observe server get request status not 200, code: %s, url:%s", resp.Status, url)
	}

	// 处理响应
	var baseResponse BaseResponse
	if err := json.NewDecoder(resp.Body).Decode(&baseResponse); err != nil {
		return fmt.Errorf("decode response failed: %w", err)
	}

	if !baseResponse.isOK() {
		return fmt.Errorf("observe server post failed: %s", baseResponse.Message)
	}

	if err := json.Unmarshal(baseResponse.Data, respData); err != nil {
		return fmt.Errorf("unmarshal data failed: %w", err)
	}
	return nil
}

func (oc *ObservDataServerClient) getOriginL5Url() (string, error) {
	return oc.baseURL, nil
}

func (oc *ObservDataServerClient) FetchLogStat(query string) (model.Value, error) {
	resp, err := oc.LogStatQuery(query)
	if err != nil {
		return nil, fmt.Errorf("query log stats from LogStorage error: %w", err)
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	if resp.StatusCode/100 != 2 {
		return nil, fmt.Errorf("log stats query with http_status code: %d", resp.StatusCode)
	}

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return nil, fmt.Errorf("read resp body error: %w", err)
	}

	logger.Infof("Observe server fetch log stat response: %s", string(body))
	return oc.parseLogStatsResp(body)
}

type logStatsResultData struct {
	Type   model.ValueType `json:"resultType"`
	Result json.RawMessage `json:"result"`
}

type logStatsResponse struct {
	Status string          `json:"status"`
	Data   json.RawMessage `json:"data"`
}

func (oc *ObservDataServerClient) parseLogStatsResp(body []byte) (model.Value, error) {
	var resp logStatsResponse
	// TODO 标准化外层 BaseResponse 返回结构体
	if err := json.Unmarshal(body, &resp); err != nil {
		return nil, fmt.Errorf("unmarshal log_stat query response error: %w", err)
	}
	if resp.Status != "success" {
		return nil, fmt.Errorf("log_stat query response status not success: %s", resp.Status)
	}

	var resData logStatsResultData
	if err := json.Unmarshal(resp.Data, &resData); err != nil {
		return nil, fmt.Errorf("unmarshal data field failed: %w", err)
	}

	switch resData.Type {
	case model.ValVector:
		var v model.Vector
		if err := json.Unmarshal(resData.Result, &v); err != nil {
			return nil, fmt.Errorf("unmarshal vector result failed: %w", err)
		}
		return v, nil
	default:
		return nil, fmt.Errorf("unsupported resultType: %v", resData.Result)
	}
}

func (oc *ObservDataServerClient) LogStatQuery(query string) (*http.Response, error) {
	var api = "/v1/api_server/log/stats_vector_query"
	url, err := oc.getOriginL5Url()
	if err != nil {
		logger.Errorf("Failed to get origin URL: %v\n", err)
		return nil, err
	}
	url = url + api

	var formParams = netUrl.Values{}
	formParams.Add("query", query)

	req, err := http.NewRequest("POST", url, strings.NewReader(formParams.Encode()))
	if err != nil {
		return nil, err
	}

	if formParams != nil && len(formParams) > 0 {
		req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	}

	resp, err := oc.httpClient.Do(req)
	if err != nil {
		return nil, err
	}
	return resp, nil
}

func (oc *ObservDataServerClient) LogStorageQuery(api string, formParams netUrl.Values, r http.Request, w http.ResponseWriter) error {
	url, err := oc.getOriginL5Url()
	if err != nil {
		logger.Errorf("Failed to get origin URL: %v\n", err)
		return err
	}
	url = url + api

	var reqBody io.Reader
	if formParams != nil && len(formParams) > 0 {
		reqBody = strings.NewReader(formParams.Encode())
	}

	// TODO 切换为 Post
	req, err := http.NewRequest("GET", url, reqBody)
	if err != nil {
		return err
	}

	if formParams != nil && len(formParams) > 0 {
		req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	}
	InjectTraceHeaders(req, r.Context(), &r)

	client := &http.Client{
		Timeout: 0,
	}

	logger.Infof("Making request to downstream: %s\n", url)
	resp, err := client.Do(req)
	if err != nil {
		logger.Infof("Downstream request failed: %v\n", err)
		return err
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	for key, values := range resp.Header {
		for _, value := range values {
			w.Header().Add(key, value)
		}
	}
	w.WriteHeader(resp.StatusCode)

	contentType := resp.Header.Get("Content-Type")
	if isStreamResponse(contentType) {
		return oc.streamCopy(resp.Body, w, r.Context())
	}

	_, err = io.Copy(w, resp.Body)
	return err
}

// FetchWebFluxLogStream 对接Java WebFlux流式JSON接口
func (oc *ObservDataServerClient) FetchWebFluxLogStream(api string, formParams netUrl.Values, ctx context.Context) ([]LogDataResp, error) {
	url, err := oc.getOriginL5Url()
	if err != nil {
		logger.Errorf("Failed to get origin URL: %v", err)
		return nil, err
	}
	url = url + api

	var reqBody io.Reader
	if formParams != nil && len(formParams) > 0 {
		reqBody = strings.NewReader(formParams.Encode())
	}

	req, err := http.NewRequest("GET", url, reqBody)
	if err != nil {
		return nil, err
	}

	if formParams != nil && len(formParams) > 0 {
		req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	}
	InjectTraceHeaders(req, ctx, nil)

	client := &http.Client{
		Timeout: 0,
	}

	logger.Infof("Making request to downstream: %s\n", url)
	resp, err := client.Do(req)
	if err != nil {
		logger.Errorf("WebFlux request failed: %v", err)
		return nil, err
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	if resp.StatusCode != http.StatusOK {
		body, _ := io.ReadAll(resp.Body)
		return nil, fmt.Errorf("WebFlux request failed with status %d: %s", resp.StatusCode, string(body))
	}

	// 检查是否为流式响应
	contentType := resp.Header.Get("Content-Type")
	if !isStreamResponse(contentType) {
		return nil, fmt.Errorf("expected stream response, got: %s", contentType)
	}

	return oc.processWebFluxStream(resp.Body, ctx)
}

// processWebFluxStream 处理WebFlux流式响应
func (oc *ObservDataServerClient) processWebFluxStream(src io.Reader, ctx context.Context) ([]LogDataResp, error) {
	var logResponses []LogDataResp
	decoder := json.NewDecoder(src)

	logger.Infof("Starting to process WebFlux stream")

	// 添加超时和最大重试机制防止死循环
	maxRetries := 10 // 最大重试次数
	retryCount := 0

	timeoutCtx, cancel := context.WithTimeout(ctx, 30*time.Minute)
	defer cancel()

	for retryCount < maxRetries {
		select {
		case <-timeoutCtx.Done():
			logger.Infof("WebFlux stream processing timeout, received %d records", len(logResponses))
			return logResponses, nil
		case <-ctx.Done():
			logger.Infof("WebFlux stream processing cancelled: %v", ctx.Err())
			return logResponses, nil
		default:
		}

		var logResp LogDataResp
		if err := decoder.Decode(&logResp); err != nil {
			if err == io.EOF {
				logger.Infof("WebFlux stream processing completed, received %d records", len(logResponses))
				break
			}
			logger.Errorf("Failed to decode WebFlux stream record: %v", err)
			retryCount++

			// 如果连续解码失败次数过多，退出循环
			if retryCount >= maxRetries {
				logger.Errorf("Too many decode errors (%d), stopping stream processing", retryCount)
				return logResponses, fmt.Errorf("too many decode errors: %w", err)
			}

			// 短暂等待后重试
			time.Sleep(50 * time.Millisecond)
			continue
		}

		// 重置重试计数器
		retryCount = 0
		logResponses = append(logResponses, logResp)

		// 如果没有更多数据，退出循环
		if !logResp.HasMore {
			logger.Infof("No more data indicated, stopping stream processing")
			break
		}
	}

	if retryCount >= maxRetries {
		logger.Errorf("Reached maximum retry count (%d), stopping stream processing", maxRetries)
		return logResponses, fmt.Errorf("maximum retry count reached")
	}

	return logResponses, nil
}

func isStreamResponse(contentType string) bool {
	return strings.Contains(contentType, "application/stream+json")
}

func (oc *ObservDataServerClient) streamCopy(src io.Reader, w http.ResponseWriter, ctx context.Context) error {
	w.Header().Set("Cache-Control", "no-cache")
	w.Header().Set("Connection", "keep-alive")
	w.Header().Set("Transfer-Encoding", "chunked")

	flusher, ok := w.(http.Flusher)
	if !ok {
		return fmt.Errorf("streaming unsupported")
	}

	// 考虑到存在大日志情况, 需要较大的缓冲区，避免Buffer耗尽
	buffer := make([]byte, 2*1024*1024)
	chunkCount := 0

	for {
		select {
		case <-ctx.Done():
			logger.Infof("Stream copy context cancelled at chunk %d: %v", chunkCount, ctx.Err())
			return nil
		default:
		}
		n, err := src.Read(buffer)
		if n > 0 {
			chunkCount++

			if _, writeErr := w.Write(buffer[:n]); writeErr != nil {
				logger.Errorf("Write error at chunk %d: %v", chunkCount, writeErr)
				return writeErr
			}

			flusher.Flush()
		}

		if err == io.EOF {
			return nil
		}
		if err != nil {
			logger.Errorf("Stream read error at chunk %d: %v", chunkCount, err)
			return err
		}
	}
}

type logSampleRecord struct {
	Idx     int             `json:"idx"`
	HasMore bool            `json:"hasMore"`
	Log     json.RawMessage `json:"log"`
}

// FieldValueItem 下游field_values接口返回的单个值项
type FieldValueItem struct {
	Value string `json:"value"`
	Hits  int64  `json:"hits"`
}

// FieldValuesData 下游field_values接口返回的data字段
type FieldValuesData struct {
	Values   []FieldValueItem `json:"values"`
	HitCount int64            `json:"hit_count"`
}

// GetLogFieldValues 获取日志字段值列表
func (oc *ObservDataServerClient) GetLogFieldValues(api string, formParams netUrl.Values) (*FieldValuesData, error) {
	var data FieldValuesData
	err := oc.get(api, formParams, &data)
	if err != nil {
		return nil, err
	}
	return &data, nil
}

// 获取日志样本
func (oc *ObservDataServerClient) FetchLogSample(query string) (map[string]interface{}, error) {
	url, err := oc.getOriginL5Url()
	if err != nil {
		logger.Errorf("FetchLogSample: failed to get origin URL: %v", err)
		return nil, fmt.Errorf("failed to get origin URL: %w", err)
	}
	url = url + "/v1/api_server/log/query"

	formParams := netUrl.Values{}
	formParams.Add("query", query)
	formParams.Add("offset", "0")
	formParams.Add("limit", "1")

	req, err := http.NewRequest("GET", url, strings.NewReader(formParams.Encode()))
	if err != nil {
		logger.Errorf("FetchLogSample: create log sample query request failed: %v", err)
		return nil, fmt.Errorf("create log sample query request failed: %w", err)
	}

	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")

	resp, err := oc.httpClient.Do(req)
	if err != nil {
		logger.Errorf("FetchLogSample: query log sample failed: %v", err)
		return nil, fmt.Errorf("query log sample failed: %w", err)
	}
	defer func() {
		_ = resp.Body.Close()
	}()

	if resp.StatusCode/100 != 2 {
		body, _ := io.ReadAll(resp.Body)
		logger.Errorf("FetchLogSample: http_status code: %d, response body: %s", resp.StatusCode, string(body))
		return nil, fmt.Errorf("log sample query with http_status code: %d, body: %s", resp.StatusCode, string(body))
	}

	decoder := json.NewDecoder(resp.Body)
	recordCount := 0
	for decoder.More() {
		var record logSampleRecord
		if err := decoder.Decode(&record); err != nil {
			logger.Errorf("FetchLogSample: decode log sample record failed: %v", err)
			return nil, fmt.Errorf("decode log sample record failed: %w", err)
		}

		recordCount++

		// 返回第一条日志记录
		var logObj map[string]interface{}
		if err := json.Unmarshal(record.Log, &logObj); err != nil {
			logger.Errorf("FetchLogSample: unmarshal log object failed: %v", err)
			return nil, fmt.Errorf("unmarshal log object failed: %w", err)
		}
		return logObj, nil
	}

	logger.Infof("FetchLogSample: no log records found in response")
	return nil, nil
}
