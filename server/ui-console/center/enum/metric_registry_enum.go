package enum

import (
	"encoding/json"
	"github.com/toolkits/pkg/logger"
	"sync"
)

type SourceType string

const (
	// SYSTEM 类型的指标组是全局的
	SourceSystemType SourceType = "SYSTEM"
	SourceCustomType SourceType = "CUSTOM"
)

type MetricType string

const (
	MetricSimpleType  MetricType = "SIMPLE"
	MetricComplexType MetricType = "COMPLEX"
)

type MetricDataType string

const (
	MetricDataCounterType   MetricDataType = "COUNTER"
	MetricDataGaugeType     MetricDataType = "GAUGE"
	MetricDataHistogramType MetricDataType = "HISTOGRAM"
)

type MetricComputeType string

const (
	MetricComputeRateType     MetricComputeType = "RATE"
	MetricComputeIncreaseType MetricComputeType = "INCREASE"
	MetricComputeQuantile     MetricComputeType = "QUANTILE"
	MetricComputeOrigin       MetricComputeType = "ORIGIN"
)

type MetricGroupType string

const (
	MetricGroupSumType   MetricGroupType = "SUM"
	MetricGroupAvgType   MetricGroupType = "AVG"
	MetricGroupMaxType   MetricGroupType = "MAX"
	MetricGroupMinType   MetricGroupType = "MIN"
	MetricGroupCountType MetricGroupType = "COUNT"
)

type MetricGroupCategoryType string

const (
	MetricGroupCategoryCustom MetricGroupCategoryType = "CUSTOM"
	MetricGroupCategoryApm    MetricGroupCategoryType = "APM"
	MetricGroupCategoryHost   MetricGroupCategoryType = "HOST"
	MetricGroupCategoryPass   MetricGroupCategoryType = "PASS"
	MetricGroupCategoryFront  MetricGroupCategoryType = "FRONT"
)

type Unit struct {
	Name string `json:"name"`
	Code string `json:"code"`
}

type UnitCategory struct {
	Name  string `json:"name"`
	Code  string `json:"code"`
	Units []Unit `json:"units"`
}

var (
	unitCodeNameMap = make(map[string]string)
	mutex           sync.RWMutex
)

func SetUnitMap(unitCategoryJson string) {
	mutex.Lock()
	defer mutex.Unlock()

	var categories []UnitCategory
	if err := json.Unmarshal([]byte(unitCategoryJson), &categories); err != nil {
		logger.Errorf("unit json unmarshal err: %v", err)
		return
	}

	for _, category := range categories {
		if category.Units != nil {
			for _, unit := range category.Units {
				unitCodeNameMap[unit.Code] = unit.Name
			}
		}
	}
}

func GetUnitNameByCode(code string) string {
	if code == "" || code == "count" {
		return ""
	}
	mutex.RLock()
	defer mutex.RUnlock()
	return unitCodeNameMap[code]
}

type MetricUnit string

func (st SourceType) Description() string {
	switch st {
	case SourceSystemType:
		return "系统默认"
	case SourceCustomType:
		return "自定义"
	}
	return "无"
}

func (mt MetricType) Description() string {
	switch mt {
	case MetricSimpleType:
		return "简单指标"
	case MetricComplexType:
		return "复合指标"
	}
	return "unknown"
}

func (mdt MetricDataType) Description() string {
	switch mdt {
	case MetricDataCounterType:
		return "COUNTER"
	case MetricDataGaugeType:
		return "GAUGE"
	case MetricDataHistogramType:
		return "HISTOGRAM"
	}
	return "无"
}

func (mct MetricComputeType) Description() string {
	switch mct {
	case MetricComputeRateType:
		return "求速率"
	case MetricComputeIncreaseType:
		return "求增量"
	case MetricComputeQuantile:
		return "求百分位"
	case MetricComputeOrigin:
		return "原始值"
	}
	return "无"
}

func (mgt MetricGroupType) Description() string {
	switch mgt {
	case MetricGroupSumType:
		return "求和"
	case MetricGroupMaxType:
		return "求最大值"
	case MetricGroupMinType:
		return "求最小值"
	case MetricGroupCountType:
		return "计数"
	case MetricGroupAvgType:
		return "求平均值"
	}
	return "无"
}

func (mgc MetricGroupCategoryType) Description() string {
	switch mgc {
	case MetricGroupCategoryCustom:
		return "自定义指标组"
	case MetricGroupCategoryApm:
		return "应用性能监控"
	case MetricGroupCategoryHost:
		return "机器监控"
	case MetricGroupCategoryPass:
		return "PAAS监控"
	case MetricGroupCategoryFront:
		return "前端监控"
	}
	return ""
}

func (mgc MetricGroupCategoryType) Code() string {
	return string(mgc)
}

type Options struct {
	Code     string `json:"code"`
	Name     string `json:"name"`
	Multiple *bool  `json:"multiple,omitempty"`
}

var SourceTypeOptions = []Options{
	{Code: string(MetricSimpleType), Name: MetricSimpleType.Description()},
	{Code: string(MetricComplexType), Name: MetricComplexType.Description()},
}

var MetricDataTypeOptions = []Options{
	{Code: string(MetricDataCounterType), Name: MetricDataCounterType.Description()},
	{Code: string(MetricDataGaugeType), Name: MetricDataGaugeType.Description()},
	{Code: string(MetricDataHistogramType), Name: MetricDataHistogramType.Description()},
}

var MetricTypeOptions = []Options{
	{Code: string(MetricSimpleType), Name: MetricSimpleType.Description()},
	{Code: string(MetricComplexType), Name: MetricComplexType.Description()},
}

var MetricComputeTypeOptions = []Options{
	{Code: string(MetricComputeRateType), Name: MetricComputeRateType.Description()},
	{Code: string(MetricComputeIncreaseType), Name: MetricComputeIncreaseType.Description()},
	{Code: string(MetricComputeQuantile), Name: MetricComputeQuantile.Description()},
	{Code: string(MetricComputeOrigin), Name: MetricComputeOrigin.Description()},
}
var MetricGroupOptions = []Options{
	{Code: string(MetricGroupSumType), Name: MetricGroupSumType.Description()},
	{Code: string(MetricGroupAvgType), Name: MetricGroupAvgType.Description()},
	{Code: string(MetricGroupMaxType), Name: MetricGroupMaxType.Description()},
	{Code: string(MetricGroupMinType), Name: MetricGroupMinType.Description()},
	{Code: string(MetricGroupCountType), Name: MetricGroupCountType.Description()},
}
