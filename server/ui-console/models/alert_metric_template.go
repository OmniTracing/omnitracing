package models

import (
	"encoding/json"
	"errors"
	"fmt"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/pkg/observe"

	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/toolkits/pkg/logger"
)

const (
	WhereReplace         = "__N9E_WHERE__"
	GroupReplace         = "__N9E_GROUP__"
	RangeReplace         = "__N9E_RANGE__"
	MetricReplace        = "__METRIC__"
	AttachReplacePattern = "__ATTACH__([A-Za-z0-9_]+)__"

	AND                     = "and"
	OR                      = "or"
	LABEL_SERVICE_NAMESPACE = "service_namespace"
)

// 指标模板
type AlertMetricTemplate struct {
	Id           int64  `json:"id" gorm:"primaryKey"`
	Name         string `json:"name"`
	Description  string `json:"description"`
	Icon         string `json:"icon"`
	Category     string `json:"category"`
	Type         string `json:"type"`
	MetricSelect string `json:"metricSelect"`
	// TODO
	MetricFilter string    `json:"metricFilter"`
	MetricGroup  string    `json:"metricGroup"`
	CreateBy     string    `json:"-"`
	UpdateBy     string    `json:"-"`
	CreateAt     time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt     time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	Deleted      string    `json:"-" gorm:"default:n"`
}

type AlertRuleTemplate struct {
	Id          int64     `json:"id" gorm:"primaryKey"`
	Name        string    `json:"name" gorm:"column:template_name"`
	Description string    `json:"description" gorm:"column:template_description"`
	Icon        string    `json:"icon"`
	Type        string    `json:"type" gorm:"column:template_type"`
	RuleType    string    `json:"ruleType"`
	Template    string    `json:"template"`
	CreateBy    string    `json:"-"`
	UpdateBy    string    `json:"-"`
	CreateAt    time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt    time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	Deleted     int       `json:"-" gorm:"default:0"`
}

// 标签过滤，之前老的
type OldLabelFilter struct {
	Key      string `json:"key"`
	Operator string `json:"operator"`
	Value    string `json:"value"`
}

// 标签过滤， where
type LabelFilter struct {
	Key      string `json:"key"`
	Operator string `json:"operator"`
	// 数组
	Value interface{} `json:"value"`
}

type AttachFilter struct {
	ReplaceKey   string         `json:"replace_key"`
	LabelFilters []*LabelFilter `json:"label_filters"`
}

// 指标选择
type MetricSelect struct {
	MetricAliasId int64  `json:"metric_alias_id"` // 指标别名ID
	Condition     string `json:"condition"`       // and、or
	Key           string `json:"key"`
	Operator      string `json:"operator"` // 比较符，>、<
	Value         string `json:"value"`
	TimeRange     string `json:"time_range"`
	TimeRangeUnit string `json:"time_range_unit"`
	MainMetric    int    `json:"main_metric"` // 主要条件
	UseOperator   *bool  // 使用条件查询
	// 描述
	Desc string `json:"desc"`
}

type PromQLEasyBuilder struct {
	Id                  int64           `json:"id" gorm:"primaryKey"`
	Name                string          `json:"name"`
	Description         string          `json:"description"`
	Icon                string          `json:"icon"`
	Type                string          `json:"type"`
	Severity            int             `json:"severity"`
	Category            string          `json:"category"`               // 监控项
	MetricSelects       []*MetricSelect `json:"metric_selects"`         // 指标选择
	LabelFilters        []*LabelFilter  `json:"label_filters"`          // label过滤
	AttachedFilters     []*AttachFilter `json:"attached_filters"`       // 额外label条件过滤
	LabelGroup          []string        `json:"label_groups"`           // label分组
	IncludeOtherSelect  *bool           `json:"include_other_select"`   // 生成ql是否包含除主条件外其他条件,默认为true
	IncludeMainOperator *bool           `json:"include_main_condition"` // 生成ql主条件是否包含过滤条件,默认为true
}
type MetricAlertRuleBuilder struct {
	MetricGroupId             int64                       `json:"metric_group_id"`
	MetricGroupCategory       string                      `json:"metric_group_category"`
	MetricIds                 []int64                     `json:"metric_ids"`
	RelateDashboard           *RelateDashboard            `json:"relate_dashboard"`
	TargetIds                 []string                    `json:"target_ids"`
	MetricAlertRuleConditions []*MetricAlertRuleCondition `json:"metric_alert_rule_conditions"`
	LabelFilters              []*MetricLabelFilter        `json:"label_filters"`
	LabelGroups               []string                    `json:"label_groups"`
	Severity                  int                         `json:"severity"`
}
type RelateDashboard struct {
	DashboardType string `json:"dashboard_type"`
	RelateId      string `json:"relate_id"`
}
type MetricAlertRuleCondition struct {
	MetricRegistryId  int64  `json:"metric_registry_id"`
	MainMetric        int    `json:"main_metric"`
	RuleOperator      string `json:"rule_operator"`
	TimeRange         string `json:"time_range"`
	TimeRangeUnit     string `json:"time_range_unit"`
	TriggerValue      string `json:"trigger_value"`
	Unit              string `json:"unit"`
	BaseMetricQl      string `json:"base_metric_ql"`
	OperatorExpressQl string `json:"operator_express_ql"`
	MetricName        string `json:"metric_name"`
	Desc              string `json:"desc"`
}

func (b *PromQLEasyBuilder) FE2DB() (*AlertMetricTemplate, error) {
	metricSelectsStr, err := json.Marshal(b.MetricSelects)
	if err != nil {

	}
	labelFiltersStr, err := json.Marshal(b.LabelFilters)

	return &AlertMetricTemplate{
		Category:     b.Category,
		MetricSelect: string(metricSelectsStr),
		MetricFilter: string(labelFiltersStr),
		MetricGroup:  strings.Join(b.LabelGroup, " "),
	}, nil
}

func (t *AlertMetricTemplate) DB2FE() (b *PromQLEasyBuilder) {
	var metricSelects []*MetricSelect
	var labelFilters []*LabelFilter

	json.Unmarshal([]byte(t.MetricFilter), &labelFilters)
	json.Unmarshal([]byte(t.MetricSelect), &metricSelects)
	return &PromQLEasyBuilder{
		Id:            t.Id,
		Name:          t.Name,
		Description:   t.Description,
		Icon:          t.Icon,
		Type:          t.Type,
		Severity:      3,
		Category:      t.Category,
		MetricSelects: metricSelects,
		LabelFilters:  labelFilters,
		LabelGroup:    strings.Fields(t.MetricGroup),
	}
}

func (*AlertMetricTemplate) TableName() string {
	return "alert_metric_template"
}

func (*AlertRuleTemplate) TableName() string {
	return "alert_rule_template"
}

// 通过id查询
func (*AlertMetricTemplate) GetById(ctx *ctx.Context, ruleId int64) (*AlertMetricTemplate, error) {
	var result *AlertMetricTemplate
	err := DB(ctx).Where("id = ? and deleted = ? ", ruleId, "n").Find(&result).Error
	if err != nil {
		return nil, err
	}
	return result, nil
}

// 保存模板数据
func (t *AlertMetricTemplate) Insert(ctx *ctx.Context) (*AlertMetricTemplate, error) {
	//now := time.Now()
	//t.CreateAt = &now
	//t.UpdateAt = &now
	//t.Deleted = "n"
	t.CreateBy = "system"
	t.UpdateBy = "system"
	err := Insert(ctx, t)
	if err != nil {
		logger.Error("alert metric record insert temp err", err)
		return nil, err
	}
	return t, err
}

// 更新
func (t *AlertMetricTemplate) Update(ctx *ctx.Context, update AlertMetricTemplate) error {
	update.Id = t.Id
	return DB(ctx).Model(t).Updates(update).Error
}

// 通过模板ID查询
func GetMetricTemplateById(ctx *ctx.Context, id int64) (*PromQLEasyBuilder, error) {
	var lst []*AlertMetricTemplate
	err := DB(ctx).Where("id = ? and deleted = 'n' ", id).Find(&lst).Error
	if err != nil {
		return nil, err
	}
	if len(lst) == 0 {
		return nil, nil
	}

	pb := lst[0].DB2FE()

	if len(pb.MetricSelects) > 0 {
		pb.MetricSelects[0].MainMetric = 1
	}

	return pb, nil
}

// 查询所有的指标模板
func ListMetricTemplateGroupByType(ctx *ctx.Context, types []string) (map[string][]*PromQLEasyBuilder, error) {
	var result = make(map[string][]*PromQLEasyBuilder)
	var lst []*AlertMetricTemplate
	err := DB(ctx).Where("type in ? and deleted = 'n' ", types).Find(&lst).Error
	if err != nil {
		return result, err
	}
	if len(lst) == 0 {
		return result, nil
	}
	for _, record := range lst {
		t := record.Type
		result[t] = append(result[t], record.DB2FE())
	}

	return result, nil
}

func GetMetricGroupTemplateById(ctx *ctx.Context, id int64) (*AlertRuleTemplate, error) {
	var lst []*AlertRuleTemplate
	err := DB(ctx).Where("id = ? and deleted = 'n' ", id).Find(&lst).Error
	if err != nil {
		return nil, err
	}
	if len(lst) == 0 {
		return nil, nil
	}

	return lst[0], nil
}
func ListMetricGroupTemplateGroupByType(ctx *ctx.Context, types []string) ([]*AlertRuleTemplate, error) {
	var lst []*AlertRuleTemplate
	err := DB(ctx).Where("template_type in ? and deleted = 0 ", types).Find(&lst).Error
	if err != nil {
		return lst, err
	}
	if len(lst) == 0 {
		return lst, nil
	}

	return lst, nil
}

func (at *AlertRuleTemplate) ChangeToTemplateMap() (map[string]any, error) {
	result := make(map[string]any)
	result["id"] = at.Id
	result["name"] = at.Name
	result["description"] = at.Description
	result["icon"] = at.Icon
	result["type"] = at.Type
	result["rule_type"] = at.RuleType

	if at.Template != "" {
		var templateData map[string]any
		if err := json.Unmarshal([]byte(at.Template), &templateData); err != nil {
			return nil, fmt.Errorf("failed to unmarshal template JSON for ID %d: %w", at.Id, err)
		}
		for k, v := range templateData {
			if _, exists := result[k]; !exists {
				result[k] = v
			}
		}
	}
	return result, nil
}

// 生成标签过滤条件
func (plc *LabelFilter) genLabelFilter() (string, error) {
	if len(plc.Key) == 0 {
		return "", fmt.Errorf("标签筛选的标签不能为空")
	}
	operator := plc.Operator
	if len(operator) == 0 {
		return "", fmt.Errorf("标签筛选的操作符不能为空")
	}
	value := plc.Value

	filterValue := ChangeLabelFilterValue(value)
	if len(filterValue) == 0 {
		return "", fmt.Errorf("标签筛选的值不能为空")
	}
	// 没有包含匹配字符，默认加上
	//if rule.Match_regexp == operator || rule.Match_not_regexp == operator {
	//	if !(strings.HasPrefix(value, ".*") || strings.HasSuffix(value, ".*")) {
	//		value = ".*" + strings.TrimSpace(value) + ".*"
	//	}
	//}
	// 等值判断只支持传入一个值
	if rule.Eql == operator || rule.Neq == operator {
		if len(filterValue) > 1 {
			return "", fmt.Errorf("标签筛选的等于，不等于条件不支持匹配多个值")
		}
	}
	newValue := strings.Join(filterValue, "|")
	str := fmt.Sprintf("%s %s '%s'", plc.Key, operator, newValue)
	return str, nil
}

// 生成指标ql
func (metric *MetricSelect) genMetricQl(m map[int64]*AlertMetricAlias) (string, error) {
	alias := m[metric.MetricAliasId]
	if alias == nil {
		return "", fmt.Errorf("触发条件的 %s 指标不存在", alias.Name)
	}
	if alias.ShowTimeRange {
		if len(metric.TimeRange) == 0 || len(metric.TimeRangeUnit) == 0 {
			return "", fmt.Errorf("触发条件的 ’%s’ 的时间或时间单位不能为空", alias.Name)
		}
	}
	// TODO
	if len(metric.Operator) == 0 || len(metric.Value) == 0 {
		return "", fmt.Errorf("触发条件的 ‘%s’ 的连接符或值不能为空", alias.Name)
	}

	express := alias.Express
	// 环比条件表达式转换，并且Operator默认转为 >=
	express, metric.Operator = momExpressChange(express, metric.Operator)
	timeRange, _ := strconv.ParseInt(metric.TimeRange, 10, 64)
	if timeRange > 0 {
		// 替换
		express = strings.ReplaceAll(express, RangeReplace, fmt.Sprintf("%s%s", metric.TimeRange, metric.TimeRangeUnit))
	}

	// 不包含指标自身过滤条件
	if metric.UseOperator != nil && *metric.UseOperator == false {
		return fmt.Sprintf(" %s (%s) ", metric.Condition, strings.TrimSpace(express)), nil
	}

	return fmt.Sprintf(" %s (%s %s %s) ", metric.Condition, strings.TrimSpace(express), metric.Operator, metric.Value), nil
}

func momExpressChange(express string, operator string) (string, string) {
	switch operator {
	case rule.MomWave:
		return strings.ReplaceAll(rule.MomWaveExpress, MetricReplace, express), rule.GTE
	case rule.MomUp:
		return strings.ReplaceAll(rule.MomUpExpress, MetricReplace, express), rule.GTE
	case rule.MomDown:
		return strings.ReplaceAll(rule.MomDownExpress, MetricReplace, express), rule.GTE
	default:
		return express, operator
	}
}

// 生成不包含指标过滤条件，只包含故障标签的事件ql
func (metric *MetricSelect) GentEventMetricQl(ctx *ctx.Context, alias *AlertMetricAlias, labelSet map[string]string, labelGroup []string, operator string) string {
	express := alias.Express
	// 波动操作替换ql表达式
	express, _ = momExpressChange(express, operator)
	// time range
	express = strings.ReplaceAll(express, RangeReplace, fmt.Sprintf("%s%s", metric.TimeRange, metric.TimeRangeUnit))
	// where
	if strings.Contains(express, WhereReplace) {
		var where strings.Builder
		for name, value := range labelSet {
			where.WriteString(fmt.Sprintf("%s='%s'", name, value))
			where.WriteString(",")
		}
		// 添加环境标签
		where.WriteString(fmt.Sprintf("%s='%s'", LABEL_SERVICE_NAMESPACE, ctx.ApolloProperties.Env))
		express = strings.ReplaceAll(express, WhereReplace, where.String())
	}
	// group by
	if len(labelGroup) > 0 {
		express = strings.ReplaceAll(express, GroupReplace, strings.Join(labelGroup, ","))
	}
	return express
}

func (metric *MetricSelect) GentDescribe(metricName string, unit string, short bool) string {
	operator := ""
	switch metric.Operator {
	case rule.MomWave:
		operator = "环比波动 >"
	case rule.MomDown:
		operator = "环比下降 >"
	case rule.MomUp:
		operator = "环比上升 >"
	default:
		operator = metric.Operator
	}

	condition := ""
	switch metric.Condition {
	case "and":
		condition = "且"
	case "or":
		condition = "或"
	default:
		condition = metric.Condition
	}
	if metric.Condition != "" {
		condition += " "
	}
	if short {
		return fmt.Sprintf("%s %s %s%s", condition, operator, metric.Value, unit)
	}
	return fmt.Sprintf("%s %s%s 内 %s %s%s", metricName, metric.TimeRange, metric.TimeRangeUnit, operator, metric.Value, unit)

}

func (metric *MetricSelect) ChangeUnit(unit string) string {
	switch metric.Operator {
	case rule.MomWave:
		unit = "%"
	case rule.MomDown:
		unit = "%"
	case rule.MomUp:
		unit = "%"
	default:
	}
	if unit == "" {
		unit = "次"
	}
	return unit
}

func (pq *PromQLEasyBuilder) GenPromQL(ctx *ctx.Context) (string, error) {
	metricSelects := pq.MetricSelects
	if len(metricSelects) == 0 {
		return "", fmt.Errorf("触发条件不能为空")
	}

	sort.Slice(metricSelects, func(i, j int) bool {
		return metricSelects[i].MainMetric > metricSelects[j].MainMetric
	})

	// ql
	ql := ""

	var ids []int64
	for _, metricSelect := range metricSelects {
		ids = append(ids, metricSelect.MetricAliasId)
	}

	var m = make(map[int64]*AlertMetricAlias)
	aliasList, _ := ListMetricAliasByIds(ctx, ids)
	if len(aliasList) > 0 {
		for _, alias := range aliasList {
			m[alias.Id] = alias
		}
	}

	// 指标选择
	for i, metricSelect := range metricSelects {
		if i == 0 {
			// 第一个去掉连接符
			metricSelect.Condition = ""
		} else {
			// 连接符判断
			con := strings.ToLower(metricSelect.Condition)
			if AND != con && OR != con {
				return "", fmt.Errorf("触发条件连接符不能为空")
			}
		}

		// 只查询主条件指标
		if pq.IncludeOtherSelect != nil && *pq.IncludeOtherSelect == false && metricSelect.MainMetric != 1 {
			continue
		}

		if metricSelect.MainMetric == 1 {
			metricSelect.UseOperator = pq.IncludeMainOperator
		}

		metricQl, err := metricSelect.genMetricQl(m)
		if err != nil {
			return "", err
		}
		ql += metricQl
	}

	// 添加where条件（如果有）
	if strings.Contains(ql, WhereReplace) {
		labelFilters := pq.LabelFilters
		// 默认加生成环境的标签
		labelFilters = append(labelFilters, &LabelFilter{Key: LABEL_SERVICE_NAMESPACE, Operator: rule.Eql, Value: []string{ctx.ApolloProperties.Env}})
		var where strings.Builder
		for _, condition := range labelFilters {
			// 生成SQL
			filter, err := condition.genLabelFilter()
			if err != nil {
				return "", err
			}
			where.WriteString(filter)
			where.WriteString(", ")
		}
		whereStr := strings.TrimSuffix(where.String(), ", ")
		// 替换
		ql = strings.ReplaceAll(ql, WhereReplace, whereStr)
	}

	// 添加附加条件，有条件替换，没附加条件置空
	ql, err := pq.ReplaceAttachFilter(ql)
	if err != nil {
		return "", err
	}

	// group by条件
	groupByConditions := pq.LabelGroup
	if len(groupByConditions) > 0 {
		groupBy := strings.Join(groupByConditions, ", ")
		ql = strings.ReplaceAll(ql, GroupReplace, groupBy)
	}
	return ql, nil
}

func (pq *PromQLEasyBuilder) ReplaceAttachFilter(ql string) (string, error) {
	attachFilterMap := FindAttachFilterKey(ql)
	if len(attachFilterMap) > 0 && len(pq.AttachedFilters) > 0 {
		for _, attachFilter := range pq.AttachedFilters {
			if _, exists := attachFilterMap[attachFilter.ReplaceKey]; exists {
				labelFilters := attachFilter.LabelFilters
				var where strings.Builder
				for _, condition := range labelFilters {
					// 生成SQL
					filter, err := condition.genLabelFilter()
					if err != nil {
						return "", err
					}
					// 附加条件默认跟在其他条件后面,所以要加,
					where.WriteString(", ")
					where.WriteString(filter)
				}
				whereStr := strings.TrimSuffix(where.String(), ", ")
				// 替换
				ql = strings.ReplaceAll(ql, attachFilter.ReplaceKey, whereStr)
				// 去除多余逗号
				attachFilterMap[attachFilter.ReplaceKey] = labelFilters
			}
		}
	}
	// attachFilterMap中，value为nil表示没有替换的占位，替换为空字符串
	for replace, filters := range attachFilterMap {
		if filters == nil {
			ql = strings.ReplaceAll(ql, replace, "")
			ql = regexp.MustCompile(",+").ReplaceAllString(ql, ",")
		}
	}
	return ql, nil
}

func FindAttachFilterKey(express string) map[string][]*LabelFilter {
	re := regexp.MustCompile(AttachReplacePattern)

	matches := re.FindAllString(express, -1)

	resMap := make(map[string][]*LabelFilter)
	for _, match := range matches {
		resMap[match] = nil
	}
	return resMap
}

// 将label value转成数组
func ChangeLabelFilterValue(value interface{}) []string {
	var lst []string
	s, ok := value.(string)
	if ok {
		if len(s) == 0 {
			return lst
		}
		if strings.HasPrefix(s, "[") && strings.HasSuffix(s, "]") {
			err := json.Unmarshal([]byte(s), &lst)
			if err != nil {
				logger.Errorf("ChangeLabelFilterValue unmarshal %s error: %v", value, err)
				return lst
			}
			return lst
		}
		return strings.Split(s, ",")
	}
	i, ok := value.([]string)
	if ok {
		return i
	}
	marshal, err := json.Marshal(value)
	if err != nil {
		logger.Errorf("marshal %s error: %v", value, err)
		return lst
	}
	s = string(marshal)
	if strings.HasPrefix(s, "[") && strings.HasSuffix(s, "]") {
		err := json.Unmarshal([]byte(s), &lst)
		if err != nil {
			logger.Errorf("ChangeLabelFilterValue unmarshal %s error: %v", value, err)
			return lst
		}
		return lst
	}
	return lst
}

func (mb *MetricAlertRuleBuilder) GenPromQlInfo(ctx *ctx.Context) (string, error) {
	req := mb.BuildMetricAlertRuleRequest()
	response, err := ctx.ObservDataServerClient.GenMetricGroupAlertRuleQl(req)
	if err != nil {
		return "", err
	}
	conditionMap := make(map[int64]*MetricAlertRuleCondition)
	for _, condition := range mb.MetricAlertRuleConditions {
		conditionMap[condition.MetricRegistryId] = condition
	}
	for _, respCondition := range response.MetricAlertRuleConditions {
		if condition, ok := conditionMap[respCondition.MetricRegistryId]; ok {
			condition.OperatorExpressQl = respCondition.OperatorExpressQl
			condition.BaseMetricQl = respCondition.BaseMetricQl
			condition.MetricName = respCondition.MetricName
		}
	}
	return response.WholeAlertQl, nil
}

func (mb *MetricAlertRuleBuilder) SetAlertEvenInfoQl(ctx *ctx.Context, labelSet map[string]string) error {
	req := mb.BuildMetricAlertRuleRequest()
	req.SetAnomalyPointTags(labelSet)
	response, err := ctx.ObservDataServerClient.GenMetricGroupAlertRuleQl(req)
	if err != nil {
		logger.Errorf("build metric group alert even info err:%s", err)
		return err
	}

	conditionMap := make(map[int64][]*MetricAlertRuleCondition)
	for _, condition := range mb.MetricAlertRuleConditions {
		if _, exist := conditionMap[condition.MetricRegistryId]; !exist {
			conditionMap[condition.MetricRegistryId] = make([]*MetricAlertRuleCondition, 0)
		}
		conditionMap[condition.MetricRegistryId] = append(conditionMap[condition.MetricRegistryId], condition)
	}

	for _, respCondition := range response.MetricAlertRuleConditions {
		if conditions, ok := conditionMap[respCondition.MetricRegistryId]; ok {
			for _, condition := range conditions {
				condition.OperatorExpressQl = respCondition.OperatorExpressQl
				condition.BaseMetricQl = respCondition.BaseMetricQl
			}
		}
	}
	return nil
}

func (mb *MetricAlertRuleBuilder) BuildMetricAlertRuleRequest() observe.MetricAlertRuleRequest {
	req := observe.MetricAlertRuleRequest{
		MetricGroupId: mb.MetricGroupId,
		TargetIds:     mb.TargetIds,
		LabelGroups:   mb.LabelGroups,
	}
	conditions := make([]*observe.MetricAlertRuleCondition, 0)
	for _, condition := range mb.MetricAlertRuleConditions {
		conditions = append(conditions, &observe.MetricAlertRuleCondition{
			MetricRegistryId: condition.MetricRegistryId,
			MainMetric:       condition.MainMetric,
			RuleOperator:     condition.RuleOperator,
			TimeRange:        condition.TimeRange,
			TimeRangeUnit:    condition.TimeRangeUnit,
			TriggerValue:     condition.TriggerValue,
			Unit:             condition.Unit,
		})
	}
	req.MetricAlertRuleConditions = conditions
	labelFilters := make([]*observe.MetricLabelFilter, 0)
	for _, filter := range mb.LabelFilters {
		labelFilters = append(labelFilters, &observe.MetricLabelFilter{
			LabelKey: filter.LabelKey,
			Op:       filter.Op,
			Values:   filter.Values,
		})
	}
	req.LabelFilters = labelFilters
	return req
}

func (mb *MetricAlertRuleBuilder) Verify() error {
	if mb.MetricGroupId == 0 {
		return errors.New("指标组id不能为空")
	}
	if len(mb.MetricIds) == 0 {
		return errors.New("所选指标不能为空,请选择指标")
	}
	if mb.MetricAlertRuleConditions == nil || len(mb.MetricAlertRuleConditions) == 0 {
		return errors.New("触发条件不能为空")
	}
	if mb.LabelFilters == nil || len(mb.LabelFilters) == 0 {
		return errors.New("维度过滤不能为空")
	}
	return nil
}

func (mc *MetricAlertRuleCondition) GetTriggerDesc() string {
	timeRangeDesc := ""
	if mc.TimeRange != "" {
		timeRangeDesc = fmt.Sprintf(" %s%s 内 ", mc.TimeRange, mc.TimeRangeUnit)
	}
	operator := ""
	unit := ""
	switch mc.RuleOperator {
	case rule.MomWave:
		operator = "环比波动 >"
		unit = "%"
	case rule.MomDown:
		operator = "环比下降 >"
		unit = "%"
	case rule.MomUp:
		operator = "环比上升 >"
		unit = "%"
	default:
		operator = mc.RuleOperator
		unit = mc.Unit
	}
	return fmt.Sprintf("%s%s %s%s", timeRangeDesc, operator, mc.TriggerValue, enum.GetUnitNameByCode(unit))
}

func (mc *MetricAlertRuleCondition) GetConditionDesc() string {
	return fmt.Sprintf("%s%s", mc.MetricName, mc.GetTriggerDesc())
}
