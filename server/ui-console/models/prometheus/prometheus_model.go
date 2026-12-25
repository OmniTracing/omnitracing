package prometheus

import (
	"github.com/toolkits/pkg/errorx"
	"net/http"
)

/*
*
范围查询响应对象
*/
type MetricRangeQueryRespModel struct {
	Status    string `json:"status"`
	IsPartial bool   `json:"isPartial"`
	Data      struct {
		ResultType string `json:"resultType"`
		Result     []struct {
			Metric struct {
				SqlBodyTemplate string `json:"sql_body_template"`
			} `json:"metric"`
			Values [][]interface{} `json:"values"`
		} `json:"result"`
	} `json:"data"`
	Stats struct {
		SeriesFetched string `json:"seriesFetched"`
	} `json:"stats"`
}

func (data *MetricRangeQueryRespModel) CheckRangeQueryRespStatusSuccess() {
	if data != nil && data.Status == "success" {
		return
	}
	errorx.Bomb(http.StatusBadRequest, "query prometheus sql error")
}

/*
prometheus查询结构的结构体json
*/
type MetricQueryRespModel struct {
	Status    string `json:"status"`
	IsPartial bool   `json:"isPartial"`
	Data      struct {
		ResultType string `json:"resultType"`
		Result     []struct {
			Metric struct {
				Instance        string `json:"instance"`
				Service         string `json:"service"`
				SqlTemplateBody string `json:"sql_body_template"`
			} `json:"metric"`
			Value []interface{} `json:"value"`
		} `json:"result"`
	} `json:"data"`
	Stats struct {
		SeriesFetched string `json:"seriesFetched"`
	} `json:"stats"`
}

func (data *MetricQueryRespModel) CheckStatusSuccess() {
	if data != nil && data.Status == "success" {
		return
	}
	errorx.Bomb(http.StatusBadRequest, "query prometheus sql error")
}

//// promql查询结构体第一层结构
//type MetricQueryRespModel struct {
//	Status    string
//	IsPartial bool
//	Data      MetricQueryDataDetailModel
//}

//	type MetricQueryDataDetailModel struct {
//		ResultType string
//		Result     []MetricQueryDataDetailItemModel
//	}
//
//	func (detail *MetricQueryDataDetailModel) CheckDetailModelValid() bool {
//		return detail != nil && detail.Result != nil && len(detail.Result) > 0
//	}
//
//	type MetricQueryDataDetailItemModel struct {
//		Metric *MetricServiceNameModel
//		Value  []interface{}
//	}
//
//	type MetricServiceNameModel struct {
//		Service  string
//		Instance string
//	}
type ServiceNodeMetrics struct {
	ServiceName     string
	SqlTemplateBody string
	Instance        string
	Value           string
}
