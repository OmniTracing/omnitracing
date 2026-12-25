package observe

import (
	"encoding/json"
	"fmt"
	"strings"
)

type BaseResponse struct {
	Code    string          `json:"code"`
	Message string          `json:"message"`
	Data    json.RawMessage `json:"data"`
	Success bool            `json:"success"`
}

func (r BaseResponse) isOK() bool {
	return r.Success || r.Code == "0"
}

type QueryMetricDataResp struct {
	MetricGroupId int64               `json:"metric_group_id"`
	MetricId      int64               `json:"metric_id"`
	MetricAlias   string              `json:"metric_alias"`
	Step          int64               `json:"step"`
	MetricSeries  []*MetricSeriesData `json:"metric_series"`
}

type MetricSeriesData struct {
	SeriesName        string     `json:"series_name"`
	TimeStamp         []int64    `json:"time_stamp"`
	Values            []*float64 `json:"values"`
	timeStampIndexMap map[int64]int
}

type GenAlertRuleQlResponse struct {
	WholeAlertQl              string                     `json:"whole_alert_ql"`
	MetricAlertRuleConditions []MetricAlertRuleCondition `json:"metric_alert_rule_conditions"`
}

/*
*

	{
	    "code": "0",
	    "message": "ok",
	    "data": {
	        "values": [
	            {
	                "value": "_msg",
	                "hits": 17238389
	            },
	            {
	                "value": "_time",
	                "hits": 17238389
	            }
	        ]
	    },
	    "traceId": null,
	    "success": true
	}
*/

type HitStat struct {
	Hits []string `json:"hits"`
}

type ValueHitStat struct {
	Value string `json:"value"`
}

type LogQueryResp[T any] struct {
	Code    string `json:"code"`
	Data    T      `json:"data,omitempty"`
	Message string `json:"message"`
	Success bool   `json:"success"`
	TraceId string `json:"traceId,omitempty"`
}

func (m *MetricSeriesData) ComplementNullPoint(startTime, endTime, step int64) {
	duration := endTime - startTime
	// 计算偏移量
	offset := int64(0)
	if len(m.TimeStamp) > 0 && step > 0 {
		// 有时候第一个点可能比starTime小，go中取模计算如果为负数需要额外处理
		offset = ((m.TimeStamp[0]-startTime)%step + step) % step
	}
	// 计算点的数量
	pointCount := 1
	if duration != 0 && step != 0 {
		pointCount += int(duration / step)
	}

	// 找到第一个实际数据点, 为了保证时许图表左边看起来连续，所以会返回多一个startTime前面的点，保证连贯
	var firstPoint int64
	if offset == 0 {
		firstPoint = offset + startTime
	} else {
		firstPoint = offset + startTime - step
	}

	// 初始化空值数组
	timeStamps := make([]int64, pointCount)
	values := make([]*float64, pointCount)
	m.timeStampIndexMap = make(map[int64]int)
	for i := 0; i < pointCount; i++ {
		currentTime := firstPoint + int64(i)*step
		timeStamps[i] = currentTime
		m.timeStampIndexMap[currentTime] = i
	}

	// 根据返回数据时间戳找到对应位置填充值
	for i, ts := range m.TimeStamp {
		if ti, exists := m.timeStampIndexMap[ts]; exists {
			values[ti] = m.Values[i]
		}
	}
	m.TimeStamp = timeStamps
	m.Values = values
}

func (m *MetricSeriesData) ChangeSeriesName(metricAlias string, groups []string, groupMetricName bool) {
	if len(groups) == 0 {
		m.SeriesName = metricAlias
		return
	}

	if m.SeriesName == "" {
		if groupMetricName {
			m.SeriesName = fmt.Sprintf("%s_%s", metricAlias, strings.Join(groups, "_"))
		} else {
			m.SeriesName = fmt.Sprintf("%s", strings.Join(groups, "_"))
		}
		return
	}
	groupMap := make(map[string]string)

	pairs := strings.Split(m.SeriesName, ",")
	for _, pair := range pairs {
		kv := strings.SplitN(pair, "=", 2)
		if len(kv) == 2 {
			groupMap[strings.TrimSpace(kv[0])] = strings.TrimSpace(kv[1])
		}
	}

	groupValues := make([]string, 0, len(groupMap))
	for _, groupKey := range groups {
		if groupValue, ok := groupMap[groupKey]; ok {
			groupValues = append(groupValues, groupValue)
		}
	}

	if len(groupValues) != 0 {
		if groupMetricName {
			m.SeriesName = fmt.Sprintf("%s_%s", metricAlias, strings.Join(groupValues, "_"))
		} else {
			m.SeriesName = fmt.Sprintf("%s", strings.Join(groupValues, "_"))
		}
	} else {
		m.SeriesName = metricAlias
	}
}
