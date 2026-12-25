package models

import (
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/util"
	"github.com/expr-lang/expr/parser"
	"github.com/pkg/errors"
	"github.com/toolkits/pkg/logger"
	"regexp"
	"strconv"
	"strings"
	"time"
)

type MetricUnit string

var validExpr = regexp.MustCompile(`^(?:\s*(?:` +
	`(?:^|\(|[\+\-\*/,])\s*\d+(?:\.\d+)?` + // 数字
	`|\$(?:0|[1-9]\d*|[a-zA-Z\p{Han}][a-zA-Z0-9_\p{Han}]*)` + // 变量
	`|(count|sum|avg|abs|round|max|min|)\(` + // 函数名(
	`|\(|\)` + // 括号
	`|\+|\-|\*|/|,` + // 运算符及逗号
	`)\s*)+$`)
var fetchVariateExpr = regexp.MustCompile(`\$(?:[1-9]\d*|0|[a-zA-Z\p{Han}][a-zA-Z0-9_\p{Han}]*)`)
var extractVariablesExpr = regexp.MustCompile(`\$m([0-9]+)`)

type MetricRegistry struct {
	ID                            int64                  `gorm:"primaryKey" json:"id"`
	MetricGroupID                 int64                  `json:"metric_group_id"`
	MetricKey                     string                 `json:"metric_key"`
	MetricType                    enum.MetricType        `json:"metric_type"`
	MetricAlias                   string                 `json:"metric_alias"`
	Unit                          string                 `json:"unit"`
	DataType                      enum.MetricDataType    `json:"data_type"`
	ComputeType                   enum.MetricComputeType `json:"compute_type"`
	QuantileValue                 float64                `json:"quantile_value,omitempty" gorm:"column:quantile_value"`
	GroupType                     enum.MetricGroupType   `json:"group_type,omitempty"`
	SubQueryMetrics               string                 `gorm:"column:sub_query_metrics"`
	SubQueryMetricsList           []*SubQueryMetric      `json:"sub_query_metrics" gorm:"-"`
	CompositeMetricExpressionDesc string                 `json:"composite_metric_expression,omitempty" gorm:"-"`
	CompositeMetricExpression     string                 `json:"-" gorm:"composite_metric_expression"`
	ComplexExpressQuoteMetricIds  []int64                `json:"-" gorm:"-"`
	Source                        enum.SourceType        `json:"source" gorm:"column:metric_registry_source"`
	Display                       int                    `json:"display"`
	CreateAt                      time.Time              `gorm:"column:create_at;autoCreateTime;<-:create" `
	CreateBy                      string                 `json:"create_by"`
	UpdateAt                      time.Time              `gorm:"column:update_at;autoUpdateTime" json:"update_at"`
	UpdateBy                      string                 `json:"update_by"`
	Deleted                       int
}

type ExpressionVariates struct {
	IndexVariate  map[int]interface{}
	MetricVariate map[string]interface{}
}

type SubQueryMetric struct {
	MetricAlias  string              `json:"metric_alias"`
	MetricId     int64               `json:"metric_id"`
	LabelFilters []MetricLabelFilter `json:"label_filters"`
}

type MetricLabelFilter struct {
	LabelKey string   `json:"label_key"`
	Op       string   `json:"op"`
	Values   []string `json:"values"`
}

func (mr *MetricRegistry) TableName() string {
	return "metric_registry"
}

func (mr *MetricRegistry) Verify() error {
	if mr.MetricType != enum.MetricSimpleType && mr.MetricType != enum.MetricComplexType {
		return errors.New("指标类型不支持")
	}

	if mr.MetricAlias == "" {
		return errors.New("指标别名不能为空")
	}

	if !VerifyAlias(mr.MetricAlias) {
		return errors.New("指标别名格式不支持")
	}

	if mr.MetricGroupID == 0 {
		return errors.New("注册指标信息中，缺失指标组id")
	}
	if mr.Source != enum.SourceSystemType && mr.Source != enum.SourceCustomType {
		return errors.New("指标来源类型不支持")
	}

	if mr.MetricType == enum.MetricSimpleType {
		if mr.MetricKey == "" {
			return errors.New("简单指标的指标key不能为空")
		}
		if mr.DataType != enum.MetricDataCounterType && mr.DataType != enum.MetricDataHistogramType && mr.DataType != enum.MetricDataGaugeType {
			return errors.New("指标类型不支持")
		}
		if mr.ComputeType != "" && mr.ComputeType != enum.MetricComputeRateType && mr.ComputeType != enum.MetricComputeIncreaseType &&
			mr.ComputeType != enum.MetricComputeQuantile && mr.ComputeType != enum.MetricComputeOrigin {
			return errors.New("指标计算方式不支持")
		}
		if mr.GroupType != "" && mr.GroupType != enum.MetricGroupSumType && mr.GroupType != enum.MetricGroupAvgType &&
			mr.GroupType != enum.MetricGroupMaxType && mr.GroupType != enum.MetricGroupMinType && mr.GroupType != enum.MetricGroupCountType {
			return errors.New("指标聚会方式不支持")
		}
	}
	if mr.MetricType == enum.MetricComplexType {

		if mr.CompositeMetricExpressionDesc == "" {
			return errors.New("复合指标表达式不能为空")
		}

		if mr.CompositeMetricExpressionDesc != "" {
			if err := mr.VerifyCompositeMetricExpression(); err != nil {
				return err
			}
		}

		if len(mr.SubQueryMetricsList) > 0 {
			for _, sub := range mr.SubQueryMetricsList {
				if len(sub.LabelFilters) == 0 {
					return errors.New("增强运算维度过滤不能为空")
				}
				for _, filter := range sub.LabelFilters {
					if rule.Eqa != filter.Op && rule.EXISTS != filter.Op &&
						rule.NEXISTS != filter.Op && len(filter.Values) == 0 {
						return errors.New("增强运算维度过滤值不能为空")
					}
				}
			}

			if subQueryMetricsJson, err := json.Marshal(mr.SubQueryMetricsList); err != nil {
				return err
			} else {
				mr.SubQueryMetrics = string(subQueryMetricsJson)
			}

		}
	}

	if mr.DataType == enum.MetricDataHistogramType {
		if mr.QuantileValue < 1 || mr.QuantileValue >= 100 {
			return errors.New("百分位计算范围为[1,100)")
		}
	}

	return nil
}

func (mr *MetricRegistry) Insert(ctx *ctx.Context) error {
	if err := mr.Verify(); err != nil {
		return err
	}

	err := Insert(ctx, mr)
	if err != nil {
		return err
	}

	return nil
}

func (mr *MetricRegistry) Update(ctx *ctx.Context) error {
	if mr.ID == 0 {
		return errors.New("id is required")
	}
	if err := mr.Verify(); err != nil {
		return err
	}

	err := DB(ctx).Save(mr).Error
	if err != nil {
		return err
	}

	return nil
}

func (mr *MetricRegistry) Delete(ctx *ctx.Context) error {
	if mr.ID == 0 {
		return errors.New("id is required")
	}

	err := mr.DeleteCheck(ctx)
	if err != nil {
		return err
	}

	err = DB(ctx).Delete(&mr).Error
	if err != nil {
		return err
	}
	return nil
}

func (mr *MetricRegistry) DeleteByMetricGroupId(ctx *ctx.Context) error {
	if mr.MetricGroupID == 0 {
		return errors.New("metric_group_id is required")
	}
	// 目前指标不会垮组引用，所以删除指标组时，内部的指标可以直接删除，但是后续需要检查该指标组下是否存在告警、大盘等场景的使用
	err := DB(ctx).Where("metric_group_id = ?", mr.MetricGroupID).Delete(&mr).Error
	if err != nil {
		return err
	}
	return nil
}

func (mr *MetricRegistry) setSubQueryMetrics() error {
	if mr.SubQueryMetrics == "" {
		return nil
	}
	if err := json.Unmarshal([]byte(mr.SubQueryMetrics), &mr.SubQueryMetricsList); err != nil {
		logger.Warning("unmarshal sub_query_metrics error:", err)
		return err
	}
	return nil
}

func GetMetricRegistryByGroupID(ctx *ctx.Context, metricGroupID int64) ([]*MetricRegistry, error) {
	metricRegistryList := make([]*MetricRegistry, 0)
	err := DB(ctx).Where("metric_group_id = ?", metricGroupID).Find(&metricRegistryList).Error
	if err != nil {
		return nil, err
	}
	for _, metric := range metricRegistryList {
		if err := metric.setSubQueryMetrics(); err != nil {
			return nil, err
		}
	}
	return metricRegistryList, nil
}

func GetMetricRegistryByGroupIDs(ctx *ctx.Context, metricGroupIDs []int64) ([]*MetricRegistry, error) {
	metricRegistryList := make([]*MetricRegistry, 0)
	err := DB(ctx).Where("metric_group_id in ?", metricGroupIDs).Find(&metricRegistryList).Error
	if err != nil {
		return nil, err
	}
	for _, metric := range metricRegistryList {
		if err := metric.setSubQueryMetrics(); err != nil {
			return nil, err
		}
	}
	return metricRegistryList, nil
}

func GetMetricRegistryByID(ctx *ctx.Context, id int64) (*MetricRegistry, error) {
	var metricRegistry MetricRegistry
	err := DB(ctx).Where("id = ?", id).Find(&metricRegistry).Error
	if err != nil {
		return nil, err
	}
	if err := metricRegistry.setSubQueryMetrics(); err != nil {
		return nil, err
	}

	return &metricRegistry, nil
}

// VerifyCompositeMetricExpression 验证复合指标运算表达式，只允许 四则运算 + - * / ( )操作符， 操作数只允许数字 或者 以$开头接数字、中文、数字、_ 字符的操作数
func (mr *MetricRegistry) VerifyCompositeMetricExpression() error {
	// 检查操作符和操作数是否合法
	matchRes := validExpr.MatchString(mr.CompositeMetricExpressionDesc)
	if !matchRes {
		logger.Errorf("match expression failed, expression: %s", mr.CompositeMetricExpressionDesc)
		return errors.Errorf("表达式错误，请检查变量、函数等写法是否正确")
	}
	// 检查表达式写法是否正确
	_, err := parser.Parse(mr.CompositeMetricExpressionDesc)
	if err != nil {
		logger.Errorf("parse expression failed: %s", mr.CompositeMetricExpressionDesc)
		return errors.Errorf("表达式错误，请检查是否满足四则运算语法")
	}
	return nil
}

func (mr *MetricRegistry) VerifyCompositeMetricExpressionVariates(aliases map[string]int64) error {
	if mr.MetricType != enum.MetricComplexType {
		return nil
	}

	if mr.CompositeMetricExpressionDesc == "" {
		return errors.New("复合指标表达式不能为空")
	}

	expressionVariates := mr.fetchComplexExpressionVariates()

	// 检查表达式中增强运算下标是否配置
	for index := range expressionVariates.IndexVariate {
		if !mr.checkSubQueryMetricIndex(index) {
			return fmt.Errorf("复合指标表达式引用了未配置的增强运算[$%d]", index)
		}
	}

	// 检查当前直接引用简单指标是否存在
	for metricVariate := range expressionVariates.MetricVariate {
		if _, exists := aliases[metricVariate]; !exists {
			return fmt.Errorf("复合指标表达式引用了不存在的简单指标[$%s]", metricVariate)
		}
	}

	// 检查配置的增强运算指标是否被引用
	for index := range mr.SubQueryMetricsList {
		if _, exists := expressionVariates.IndexVariate[index]; !exists {
			return fmt.Errorf("[$%d]未参与表达式计算,请移除该指标或者修改表达式", index)
		}
	}

	return nil
}

func (mr *MetricRegistry) fetchComplexExpressionVariates() ExpressionVariates {
	matches := fetchVariateExpr.FindAllString(mr.CompositeMetricExpressionDesc, -1)
	expressionVariate := ExpressionVariates{
		IndexVariate:  make(map[int]interface{}),
		MetricVariate: make(map[string]interface{}),
	}

	for _, match := range matches {
		match = strings.TrimPrefix(match, "$")

		if numVariate, err := strconv.ParseInt(match, 10, 32); err == nil {
			if _, exists := expressionVariate.IndexVariate[int(numVariate)]; !exists {
				expressionVariate.IndexVariate[int(numVariate)] = nil
			}
			continue
		}

		if _, exists := expressionVariate.MetricVariate[match]; !exists {
			expressionVariate.MetricVariate[match] = nil
		}
	}

	return expressionVariate
}

func (mr *MetricRegistry) checkSubQueryMetricIndex(index int) bool {
	return index >= 0 && index < len(mr.SubQueryMetricsList)
}

// FillCiteSimpleMetricId 补充复合指标引用的简单指标id
func (mr *MetricRegistry) FillCiteSimpleMetricId(simpleMetricMap map[string]int64) error {
	if mr.MetricType != enum.MetricComplexType {
		return nil
	}

	// 填充增强运算中的id
	for _, subQueryMetric := range mr.SubQueryMetricsList {
		if id, exists := simpleMetricMap[subQueryMetric.MetricAlias]; exists {
			subQueryMetric.MetricId = id
		}
	}
	// 替换表达式中的写法，将alias替换为m{id}
	expressionVariates := mr.fetchComplexExpressionVariates()
	mr.CompositeMetricExpression = mr.CompositeMetricExpressionDesc
	for variate := range expressionVariates.MetricVariate {
		if metricId, exists := simpleMetricMap[variate]; exists {
			mr.CompositeMetricExpression = strings.Replace(mr.CompositeMetricExpression, variate, fmt.Sprintf("m%d", metricId), -1)
		} else {
			return fmt.Errorf("复合指标表达式引用了不存在的简单指标[$%s]", variate)
		}
	}
	return nil
}

// DeleteCheck 检查当前指标是否被使用 包括复合指标 以后的大盘，告警规则
func (mr *MetricRegistry) DeleteCheck(ctx *ctx.Context) error {
	// 当前主要检查简单指标是否被复合指标引用
	if mr.MetricType == enum.MetricSimpleType {
		metricRegistryList := make([]*MetricRegistry, 0)
		err := DB(ctx).Where("metric_group_id = ? AND metric_type = ?", mr.MetricGroupID, enum.MetricComplexType).Find(&metricRegistryList).Error
		if err != nil {
			return err
		}
		if metricRegistryList == nil || len(metricRegistryList) == 0 {
			return nil
		}
		for _, complexMetric := range metricRegistryList {
			// 检查是否在增强运算中被引用
			if len(complexMetric.SubQueryMetricsList) > 0 {
				for _, sub := range complexMetric.SubQueryMetricsList {
					if sub.MetricId == mr.ID {
						return fmt.Errorf("该指标被复合指标 %s 引用，请先去掉对该指标的引用在删除", complexMetric.MetricAlias)
					}
				}
			}

			// 检查是否在表达式中被引用
			if strings.Contains(complexMetric.CompositeMetricExpression, fmt.Sprintf("$m%d", mr.ID)) {
				return fmt.Errorf("该指标被复合指标 %s 引用，请先去掉对该指标的引用在删除", complexMetric.MetricAlias)

			}
		}
	}

	// 检查是否被告警规则使用
	if ruleName, err := mr.AlertRuleUseCheck(ctx); err != nil {
		return err
	} else {
		if len(ruleName) > 0 {
			ruleNumDesc := ""
			if len(ruleName) > 1 {
				ruleNumDesc = fmt.Sprintf("等%d条规则", len(ruleName))
			}
			return fmt.Errorf("该指标被告警规则 %s %s引用，请先去掉对该指标的使用后在删除", ruleName[0], ruleNumDesc)
		}
	}
	return nil
}

// AlertRuleUseCheck 检查是否被告警规则使用
func (mr *MetricRegistry) AlertRuleUseCheck(ctx *ctx.Context) ([]string, error) {
	ruleName, err := GetUseMetricAlertRuleNames(ctx, mr.ID)
	if err != nil {
		return nil, errors.New("检查指标使用错误,err: " + err.Error())
	}
	return ruleName, nil
}

func (mr *MetricRegistry) SetComplexExpressQuoteMetricId() error {
	if mr.MetricType == enum.MetricSimpleType {
		return nil
	}

	quoteMetricIds := make([]int64, 0)
	// 增强运算中的指标id
	if len(mr.SubQueryMetricsList) > 0 {
		for _, sub := range mr.SubQueryMetricsList {
			quoteMetricIds = append(quoteMetricIds, sub.MetricId)
		}
	}

	// 直接应用的简单指标id
	matches := extractVariablesExpr.FindAllStringSubmatch(mr.CompositeMetricExpression, -1)
	for _, match := range matches {
		if len(match) > 1 {
			matchId, err := strconv.ParseInt(match[1], 10, 64)
			if err != nil {
				return err
			}
			quoteMetricIds = append(quoteMetricIds, matchId)
		}
	}

	mr.ComplexExpressQuoteMetricIds = util.Distinct(quoteMetricIds)
	return nil
}

func (mr *MetricRegistry) AllowTimeRange() bool {
	if mr.ComputeType == enum.MetricComputeRateType ||
		mr.ComputeType == enum.MetricComputeIncreaseType ||
		mr.ComputeType == enum.MetricComputeQuantile {
		return true
	}
	return false
}

func MetricRegistryStatistics(ctx *ctx.Context, ids []int64) (*Statistics, error) {
	session := DB(ctx).Model(&MetricRegistry{}).Select("count(*) as total", "UNIX_TIMESTAMP(max(update_at)) as last_updated").Where("deleted = 0 and id in ?", ids)
	var stats []*Statistics
	err := session.Find(&stats).Error
	if err != nil {
		return nil, err
	}
	logger.Debugf("MetricRegistryStatistics total %d, last_updated %d", stats[0].Total, stats[0].LastUpdated)

	return stats[0], nil
}

// MetricRegistryUpdateAtMap 用于告警规则缓存做增量判断：只有指标真正发生变化的规则才需要重新生成 promql。
func MetricRegistryUpdateAtMap(ctx *ctx.Context, ids []int64) (map[int64]int64, error) {
	result := make(map[int64]int64)
	if len(ids) == 0 {
		return result, nil
	}
	type row struct {
		ID       int64 `gorm:"column:id"`
		UpdateAt int64 `gorm:"column:update_at"`
	}

	const batchSize = 500
	for start := 0; start < len(ids); start += batchSize {
		end := start + batchSize
		if end > len(ids) {
			end = len(ids)
		}
		var rows []row
		err := DB(ctx).Model(&MetricRegistry{}).
			Select("id", "UNIX_TIMESTAMP(update_at) as update_at").
			Where("deleted = 0 and id in ?", ids[start:end]).
			Find(&rows).Error
		if err != nil {
			return nil, err
		}
		for _, r := range rows {
			result[r.ID] = r.UpdateAt
		}
	}
	return result, nil
}
