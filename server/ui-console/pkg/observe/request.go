package observe

import (
	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/pkg/errors"
)

type QueryMetricDataReq struct {
	MetricGroupId int64               `json:"metric_group_id"`
	MetricId      int64               `json:"metric_id"`
	Step          int64               `json:"step"`
	StartTime     int64               `json:"start_time"`
	EndTime       int64               `json:"end_time"`
	LabelFilters  []MetricLabelFilter `json:"label_filters"`
	GroupBy       []string            `json:"group_by"`
	Namespace     string              `json:"namespace"`
}

type QueryMetricLabelValuesReq struct {
	TargetId   string   `json:"target_id"`
	MetricKeys []string `json:"metric_keys"`
	Labels     []string `json:"labels"`
	StartTime  *int64   `json:"start_time,omitempty"`
	EndTime    *int64   `json:"end_time,omitempty"`
	Namespace  string   `json:"namespace"`
}

type MetricAlertRuleRequest struct {
	MetricGroupId             int64                       `json:"metric_group_id"`
	TargetIds                 []string                    `json:"target_ids"`
	MetricAlertRuleConditions []*MetricAlertRuleCondition `json:"metric_alert_rule_conditions"`
	LabelFilters              []*MetricLabelFilter        `json:"label_filters"`
	LabelGroups               []string                    `json:"label_groups"`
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
	AlertExpressQl    string `json:"alert_express_ql"`
	MetricName        string `json:"metric_name"`
}

type MetricLabelFilter struct {
	LabelKey string   `json:"label_key"`
	Op       string   `json:"op"`
	Values   []string `json:"values"`
}

type QueryAlertRuleMetricDataReq struct {
	MetricAlertRule      *MetricAlertRuleRequest `json:"metric_alert_rule"`
	StartTime            int64                   `json:"start_time,omitempty"`
	EndTime              int64                   `json:"end_time,omitempty"`
	IncludeOtherSelect   bool                    `json:"include_other_select"`
	IncludeMainCondition bool                    `json:"include_main_condition"`
	Step                 int64                   `json:"step"`
}

func (qmd *QueryMetricDataReq) Verify() error {
	if qmd.MetricGroupId == 0 {
		return errors.New("metric_group_id is required")
	}
	if qmd.MetricId == 0 {
		return errors.New("metric_id is required")
	}
	if qmd.StartTime == 0 {
		return errors.New("start_time is required")
	}
	if qmd.EndTime == 0 {
		return errors.New("end_time is required")
	}
	return nil
}

func (qv *QueryMetricLabelValuesReq) Verify() error {
	if qv.MetricKeys == nil || len(qv.MetricKeys) == 0 {
		return errors.New("metric_names is required")
	}
	if qv.Labels == nil || len(qv.Labels) == 0 {
		return errors.New("labels is required")
	}
	return nil
}
func (qar *QueryAlertRuleMetricDataReq) Verify() error {
	if qar.MetricAlertRule == nil {
		return errors.New("metric_alert_rule is required")
	}
	if qar.StartTime == 0 {
		return errors.New("start_time is required")
	}
	if qar.EndTime == 0 {
		return errors.New("end_time is required")
	}
	if qar.MetricAlertRule.MetricGroupId == 0 {
		return errors.New("metric_group_id is required")
	}
	if len(qar.MetricAlertRule.MetricAlertRuleConditions) == 0 {
		return errors.New("metric_alert_rule_condition is required")
	}
	if len(qar.MetricAlertRule.LabelFilters) == 0 {
		return errors.New("维度过滤条件不能为空")
	}

	//if len(qar.MetricAlertRule.LabelGroups) == 0 {
	//	return errors.New("分组维度不能为空")
	//}

	for _, condition := range qar.MetricAlertRule.MetricAlertRuleConditions {
		if condition.RuleOperator == "" || condition.TriggerValue == "" {
			return errors.New("触发条件不能为空")
		}
	}
	return nil
}
func (qar *QueryAlertRuleMetricDataReq) GetMainMetricCondition() *MetricAlertRuleCondition {
	for _, condition := range qar.MetricAlertRule.MetricAlertRuleConditions {
		if condition.MainMetric == 1 {
			return condition
		}
	}
	return qar.MetricAlertRule.MetricAlertRuleConditions[0]
}

func (mar *MetricAlertRuleRequest) SetAnomalyPointTags(labelSet map[string]string) {
	// 检查labelSet是否在已有过滤条件中，如果是则更换，如果不在则添加
	labelFilterKeyMap := make(map[string]any)
	for _, filter := range mar.LabelFilters {
		labelFilterKeyMap[filter.LabelKey] = nil
		if _, contain := labelSet[filter.LabelKey]; contain {
			filter.Values = []string{labelSet[filter.LabelKey]}
			filter.Op = rule.Eql
		}
	}

	// 检查是否有不存在filter的labelSet
	for labelKey := range labelSet {
		if _, contain := labelFilterKeyMap[labelKey]; !contain {
			mar.LabelFilters = append(mar.LabelFilters, &MetricLabelFilter{
				LabelKey: labelKey,
				Op:       rule.Eql,
				Values:   []string{labelSet[labelKey]},
			})
		}
	}
}
