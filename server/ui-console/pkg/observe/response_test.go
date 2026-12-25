package observe

import (
	"net/http"
	"net/url"
	"reflect"
	"testing"
)

func TestMetricSeriesData_ChangeSeriesName(t *testing.T) {
	type fields struct {
		SeriesName        string
		TimeStamp         []int64
		Values            []*float64
		timeStampIndexMap map[int64]int
	}
	type args struct {
		metricAlias     string
		groups          []string
		groupMetricName bool
	}
	tests := []struct {
		name   string
		fields fields
		args   args
	}{
		{
			name: "t1",
			fields: fields{
				SeriesName:        "test1",
				TimeStamp:         []int64{},
				Values:            []*float64{},
				timeStampIndexMap: map[int64]int{},
			},
		},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			m := &MetricSeriesData{
				SeriesName:        tt.fields.SeriesName,
				TimeStamp:         tt.fields.TimeStamp,
				Values:            tt.fields.Values,
				timeStampIndexMap: tt.fields.timeStampIndexMap,
			}
			m.ChangeSeriesName(tt.args.metricAlias, tt.args.groups, tt.args.groupMetricName)
		})
	}
}

func TestMetricSeriesData_ComplementNullPoint(t *testing.T) {
	type fields struct {
		SeriesName        string
		TimeStamp         []int64
		Values            []*float64
		timeStampIndexMap map[int64]int
	}
	type args struct {
		startTime int64
		endTime   int64
		step      int64
	}
	v := 916.0492928013512

	tests := []struct {
		name   string
		fields fields
		args   args
	}{
		{
			name: "t1",
			fields: fields{
				SeriesName:        "test1",
				TimeStamp:         []int64{1766309820, 1766309880, 1766309940, 1766310000},
				Values:            []*float64{&v, &v, &v, &v},
				timeStampIndexMap: map[int64]int{},
			},
			args: args{
				startTime: 1766309832,
				endTime:   1766313432,
				step:      60,
			},
		},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			m := &MetricSeriesData{
				SeriesName:        tt.fields.SeriesName,
				TimeStamp:         tt.fields.TimeStamp,
				Values:            tt.fields.Values,
				timeStampIndexMap: tt.fields.timeStampIndexMap,
			}
			m.ComplementNullPoint(tt.args.startTime, tt.args.endTime, tt.args.step)
		})
	}
}

func TestNewObserverClient(t *testing.T) {
	type args struct {
		l5Url     string
		namespace string
	}
	tests := []struct {
		name    string
		args    args
		want    *ObservDataServerClient
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			got, err := NewObservDataServerClient(tt.args.l5Url, tt.args.namespace)
			if (err != nil) != tt.wantErr {
				t.Errorf("NewObservDataServerClient() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("NewObservDataServerClient() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_GenMetricGroupAlertRuleQl(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		req MetricAlertRuleRequest
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    *GenAlertRuleQlResponse
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.GenMetricGroupAlertRuleQl(tt.args.req)
			if (err != nil) != tt.wantErr {
				t.Errorf("GenMetricGroupAlertRuleQl() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("GenMetricGroupAlertRuleQl() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_GetLabelValues(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		req QueryMetricLabelValuesReq
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    map[string][]string
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.GetLabelValues(tt.args.req)
			if (err != nil) != tt.wantErr {
				t.Errorf("GetLabelValues() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("GetLabelValues() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_GetMetricPromQl(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		req QueryMetricDataReq
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    string
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.GetMetricPromQl(tt.args.req)
			if (err != nil) != tt.wantErr {
				t.Errorf("GetMetricPromQl() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if got != tt.want {
				t.Errorf("GetMetricPromQl() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_GetReportedLabel(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		targetId   string
		metricKeys string
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    map[string][]string
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.GetReportedLabel(tt.args.targetId, tt.args.metricKeys)
			if (err != nil) != tt.wantErr {
				t.Errorf("GetReportedLabel() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("GetReportedLabel() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_GetReportedMetric(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		targetId string
		source   string
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    []string
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.GetReportedMetric(tt.args.targetId, tt.args.source)
			if (err != nil) != tt.wantErr {
				t.Errorf("GetReportedMetric() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("GetReportedMetric() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_QueryAlertRuleMetricData(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		req QueryAlertRuleMetricDataReq
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    *QueryMetricDataResp
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.QueryAlertRuleMetricData(tt.args.req)
			if (err != nil) != tt.wantErr {
				t.Errorf("QueryAlertRuleMetricData() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("QueryAlertRuleMetricData() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_QueryMetricData(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		req QueryMetricDataReq
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		want    *QueryMetricDataResp
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.QueryMetricData(tt.args.req)
			if (err != nil) != tt.wantErr {
				t.Errorf("QueryMetricData() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !reflect.DeepEqual(got, tt.want) {
				t.Errorf("QueryMetricData() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_get(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		path     string
		params   url.Values
		respData interface{}
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			if err := oc.get(tt.args.path, tt.args.params, tt.args.respData); (err != nil) != tt.wantErr {
				t.Errorf("get() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestObserverClient_getOriginL5Url(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	tests := []struct {
		name    string
		fields  fields
		want    string
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			got, err := oc.getOriginL5Url()
			if (err != nil) != tt.wantErr {
				t.Errorf("getOriginL5Url() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if got != tt.want {
				t.Errorf("getOriginL5Url() got = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestObserverClient_post(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		path        string
		requestData interface{}
		respData    interface{}
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			if err := oc.post(tt.args.path, tt.args.requestData, tt.args.respData); (err != nil) != tt.wantErr {
				t.Errorf("post() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestObserverClient_postWithParams(t *testing.T) {
	type fields struct {
		namespace  string
		baseURL    string
		httpClient *http.Client
	}
	type args struct {
		path        string
		params      url.Values
		requestData interface{}
		respData    interface{}
	}
	tests := []struct {
		name    string
		fields  fields
		args    args
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			oc := &ObservDataServerClient{
				namespace:  tt.fields.namespace,
				baseURL:    tt.fields.baseURL,
				httpClient: tt.fields.httpClient,
			}
			if err := oc.postWithParams(tt.args.path, tt.args.params, tt.args.requestData, tt.args.respData); (err != nil) != tt.wantErr {
				t.Errorf("postWithParams() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestQueryAlertRuleMetricDataReq_GetMainMetricCondition(t *testing.T) {
	type fields struct {
		MetricAlertRule      *MetricAlertRuleRequest
		StartTime            int64
		EndTime              int64
		IncludeOtherSelect   bool
		IncludeMainCondition bool
		Step                 int64
	}
	tests := []struct {
		name   string
		fields fields
		want   *MetricAlertRuleCondition
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			qar := &QueryAlertRuleMetricDataReq{
				MetricAlertRule:      tt.fields.MetricAlertRule,
				StartTime:            tt.fields.StartTime,
				EndTime:              tt.fields.EndTime,
				IncludeOtherSelect:   tt.fields.IncludeOtherSelect,
				IncludeMainCondition: tt.fields.IncludeMainCondition,
				Step:                 tt.fields.Step,
			}
			if got := qar.GetMainMetricCondition(); !reflect.DeepEqual(got, tt.want) {
				t.Errorf("GetMainMetricCondition() = %v, want %v", got, tt.want)
			}
		})
	}
}

func TestQueryAlertRuleMetricDataReq_Verify(t *testing.T) {
	type fields struct {
		MetricAlertRule      *MetricAlertRuleRequest
		StartTime            int64
		EndTime              int64
		IncludeOtherSelect   bool
		IncludeMainCondition bool
		Step                 int64
	}
	tests := []struct {
		name    string
		fields  fields
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			qar := &QueryAlertRuleMetricDataReq{
				MetricAlertRule:      tt.fields.MetricAlertRule,
				StartTime:            tt.fields.StartTime,
				EndTime:              tt.fields.EndTime,
				IncludeOtherSelect:   tt.fields.IncludeOtherSelect,
				IncludeMainCondition: tt.fields.IncludeMainCondition,
				Step:                 tt.fields.Step,
			}
			if err := qar.Verify(); (err != nil) != tt.wantErr {
				t.Errorf("Verify() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestQueryMetricDataReq_Verify(t *testing.T) {
	type fields struct {
		MetricGroupId int64
		MetricId      int64
		Step          int64
		StartTime     int64
		EndTime       int64
		LabelFilters  []MetricLabelFilter
		GroupBy       []string
		Namespace     string
	}
	tests := []struct {
		name    string
		fields  fields
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			qmd := &QueryMetricDataReq{
				MetricGroupId: tt.fields.MetricGroupId,
				MetricId:      tt.fields.MetricId,
				Step:          tt.fields.Step,
				StartTime:     tt.fields.StartTime,
				EndTime:       tt.fields.EndTime,
				LabelFilters:  tt.fields.LabelFilters,
				GroupBy:       tt.fields.GroupBy,
				Namespace:     tt.fields.Namespace,
			}
			if err := qmd.Verify(); (err != nil) != tt.wantErr {
				t.Errorf("Verify() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestQueryMetricLabelValuesReq_Verify(t *testing.T) {
	type fields struct {
		TargetId   string
		MetricKeys []string
		Labels     []string
		StartTime  *int64
		EndTime    *int64
		Namespace  string
	}
	tests := []struct {
		name    string
		fields  fields
		wantErr bool
	}{
		// TODO: Add test cases.
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			qv := &QueryMetricLabelValuesReq{
				TargetId:   tt.fields.TargetId,
				MetricKeys: tt.fields.MetricKeys,
				Labels:     tt.fields.Labels,
				StartTime:  tt.fields.StartTime,
				EndTime:    tt.fields.EndTime,
				Namespace:  tt.fields.Namespace,
			}
			if err := qv.Verify(); (err != nil) != tt.wantErr {
				t.Errorf("Verify() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}
