package models

import (
	"fmt"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/util"
	"github.com/pkg/errors"
	"github.com/toolkits/pkg/logger"
	"gorm.io/gorm"
	"regexp"
	"strings"
	"time"
)

var validAliasRegexp = regexp.MustCompile(`^[\p{L}A-Za-z][\p{L}A-Za-z0-9_]*$`)

type MetricGroup struct {
	ID                  int64             `gorm:"primaryKey" json:"id"`
	MetricGroupKey      string            `json:"metric_group_key"`
	MetricGroupAlias    string            `json:"metric_group_alias"`
	MetricGroupCategory string            `json:"metric_group_category"`
	Source              enum.SourceType   `json:"source" gorm:"column:metric_group_source"`
	TargetID            string            `json:"target_id"`
	Metrics             []*MetricRegistry `json:"metrics" gorm:"-"`
	Labels              []*MetricLabel    `json:"labels" gorm:"-"`
	CreateAt            time.Time         `gorm:"column:create_at;autoCreateTime;<-:create"`
	CreateBy            string            `json:"create_by"`
	UpdateAt            time.Time         `gorm:"column:update_at;autoUpdateTime" json:"update_at"`
	UpdateBy            string            `json:"update_by"`
	Deleted             int
}

func (mg *MetricGroup) TableName() string {
	return "metric_group"
}

func (mg *MetricGroup) Verify() (err error) {
	if mg.MetricGroupKey == "" {
		return errors.New("指标组key不能为空")
	}
	if mg.MetricGroupAlias == "" {
		return errors.New("指标组别名不能为空")
	}
	if mg.Metrics == nil || len(mg.Metrics) == 0 {
		return errors.New("注册指标不能为空")
	}
	if mg.Source != enum.SourceSystemType && mg.Source != enum.SourceCustomType {
		return errors.New("source错误")
	}

	if mg.Source == enum.SourceCustomType && mg.TargetID == "" {
		return errors.New("自定义指标组类型target不能为空")
	}

	if mg.Labels == nil || len(mg.Labels) == 0 {
		return errors.New("注册维度不能为空")
	}

	// 检查指标alias是否重复
	metricAliases := make(map[string]int64)
	for _, metric := range mg.Metrics {
		if _, exists := metricAliases[metric.MetricAlias]; exists {
			return fmt.Errorf("指标别名[%s]重复出现", metric.MetricAlias)
		} else {
			metricAliases[metric.MetricAlias] = 0
		}
	}

	// 检查复合指标表达式引用的别名是否正确
	for _, metric := range mg.Metrics {
		if err = metric.VerifyCompositeMetricExpressionVariates(metricAliases); err != nil {
			return err
		}
	}
	return nil
}

func (mg *MetricGroup) Insert(ctx *ctx.Context) error {
	exist, err := metricGroupKeyExists(ctx, mg.MetricGroupKey)
	if err != nil {
		return err
	}

	if mg.MetricGroupCategory == "" && mg.Source == enum.SourceCustomType {
		mg.MetricGroupCategory = string(enum.SourceCustomType)
	}

	if exist {
		return errors.New("metric_group_key already exists")
	}

	err = Insert(ctx, mg)
	if err != nil {
		return err
	}
	return nil
}

func (mg *MetricGroup) Delete(ctx *ctx.Context) error {
	if mg.ID == 0 {
		return errors.New("id is required")
	}
	if err := mg.DeleteCheck(ctx); err != nil {
		return err
	}

	err := DB(ctx).Delete(&mg).Error
	if err != nil {
		return err
	}
	return nil
}

func (mg *MetricGroup) DeleteCheck(ctx *ctx.Context) error {
	ruleName, err := GetUseMetricGroupAlertRuleNames(ctx, mg.ID)
	if err != nil {
		return errors.Wrap(err, "检查指标组使用失败, err:"+err.Error())
	}
	if len(ruleName) > 0 {
		ruleNumDesc := ""
		if len(ruleName) > 1 {
			ruleNumDesc = fmt.Sprintf("等%d条", len(ruleName))
		}
		return fmt.Errorf("该指标组被 %s %s告警规则引用，请先去掉对该指标组的使用后在删除", ruleName[0], ruleNumDesc)
	}
	return nil
}

func (mg *MetricGroup) Update(ctx *ctx.Context) error {
	if mg.MetricGroupKey == "" {
		return errors.New("metricsGroupKey is empty")
	}
	if mg.MetricGroupAlias == "" {
		return errors.New("metricsGroupAlias is empty")
	}
	if mg.Source != enum.SourceSystemType && mg.Source != enum.SourceCustomType {
		return errors.New("invalid source")
	}
	if mg.Source == enum.SourceCustomType && mg.TargetID == "" {
		return errors.New("targetId is empty")
	}

	if mg.MetricGroupCategory == "" && mg.Source == enum.SourceCustomType {
		mg.MetricGroupCategory = string(enum.SourceCustomType)
	}

	err := DB(ctx).Save(mg).Error
	if err != nil {
		return err
	}
	return nil
}

func metricGroupKeyExists(ctx *ctx.Context, metricGroupKey string) (bool, error) {
	metricGroup := &MetricGroup{}
	err := DB(ctx).Where("metric_group_key = ?", metricGroupKey).First(metricGroup).Error
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return false, nil
	}

	if err != nil {
		return false, err
	}

	return true, nil
}

func GetMetricGroupByID(ctx *ctx.Context, id int64) (*MetricGroup, error) {
	metricGroup := &MetricGroup{}
	err := DB(ctx).Where("id = ? ", id).First(metricGroup).Error
	if errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, nil
	}
	if err != nil {
		return nil, err
	}

	err = metricGroup.gainMetricsAndLabels(ctx)
	if err != nil {
		return nil, err
	}

	return metricGroup, nil
}

func ListMetricGroupByTargetIds(ctx *ctx.Context, targetIds []string, source string, category string, pageNo int, pageSize int) ([]*MetricGroup, int64, error) {
	var metricGroups []*MetricGroup
	var count int64
	query := make(map[string]interface{})
	if source != "" {
		query["metric_group_source"] = source
	}
	if len(targetIds) > 0 {
		query["target_id"] = targetIds
	}
	if category != "" {
		query["metric_group_category"] = category
	}

	queryWhere := DB(ctx).Model(&MetricGroup{}).Where(query)
	err := queryWhere.Count(&count).Error
	if err != nil {
		return metricGroups, 0, err
	}

	err = queryWhere.Offset((pageNo - 1) * pageSize).Limit(pageSize).Order("update_at desc").Find(&metricGroups).Error
	if err != nil {
		return metricGroups, 0, err
	}

	err = GainMetricsAndLabels(ctx, metricGroups)
	if err != nil {
		return metricGroups, 0, err
	}

	return metricGroups, count, nil
}

func VerifyAlias(alias string) bool {
	return validAliasRegexp.MatchString(alias)
}

// 填充group下的指标和维度数据
func (mg *MetricGroup) gainMetricsAndLabels(ctx *ctx.Context) error {
	metricsRegistryList, err := GetMetricRegistryByGroupID(ctx, mg.ID)
	if err != nil {
		return err
	}
	// 将复合指标的表达式重新生成
	simpleMetricIdVariateMap := make(map[string]string)
	complexMetricList := make([]*MetricRegistry, 0)
	for _, metric := range metricsRegistryList {
		if metric.MetricType == enum.MetricSimpleType {
			simpleMetricIdVariateMap[fmt.Sprintf("m%d", metric.ID)] = metric.MetricAlias
		} else {
			complexMetricList = append(complexMetricList, metric)
		}
	}
	for _, metric := range complexMetricList {
		metric.CompositeMetricExpressionDesc = metric.CompositeMetricExpression
		for mid, alias := range simpleMetricIdVariateMap {
			metric.CompositeMetricExpressionDesc = strings.Replace(metric.CompositeMetricExpressionDesc, mid, alias, -1)
		}
		// 重新赋值sub中的metric alias
		if len(metric.SubQueryMetricsList) > 0 {
			for _, subMetric := range metric.SubQueryMetricsList {
				subMetric.MetricAlias = simpleMetricIdVariateMap[fmt.Sprintf("m%d", subMetric.MetricId)]
			}
		}
	}

	mg.Metrics = metricsRegistryList
	metricsLabelList, err := GetMetricLabelByGroupID(ctx, mg.ID)
	if err != nil {
		return err
	}
	mg.Labels = metricsLabelList
	return nil
}

func GainMetricsAndLabels(ctx *ctx.Context, metricGroups []*MetricGroup) error {
	metricGroupIds := util.SliceMap(metricGroups, func(group *MetricGroup) int64 {
		return group.ID
	})

	allMetricsRegistryList, err := GetMetricRegistryByGroupIDs(ctx, metricGroupIds)
	if err != nil {
		return err
	}
	logger.Infof("all metrics registry list len : %d", len(allMetricsRegistryList))
	metricsRegistryGroupMap := make(map[int64][]*MetricRegistry)
	for _, metric := range allMetricsRegistryList {
		if _, exist := metricsRegistryGroupMap[metric.MetricGroupID]; !exist {
			metricsRegistryGroupMap[metric.MetricGroupID] = make([]*MetricRegistry, 0)
		}
		metricsRegistryGroupMap[metric.MetricGroupID] = append(metricsRegistryGroupMap[metric.MetricGroupID], metric)
	}

	allMetricsLabelList, err := GetMetricLabelByGroupIDs(ctx, metricGroupIds)
	if err != nil {
		return err
	}
	logger.Infof("all metrics label list len : %d", len(allMetricsRegistryList))

	metricsLabelGroupMap := make(map[int64][]*MetricLabel)
	for _, metric := range allMetricsLabelList {
		if _, exist := metricsLabelGroupMap[metric.MetricGroupID]; !exist {
			metricsLabelGroupMap[metric.MetricGroupID] = make([]*MetricLabel, 0)
		}
		metricsLabelGroupMap[metric.MetricGroupID] = append(metricsLabelGroupMap[metric.MetricGroupID], metric)
	}

	for _, group := range metricGroups {
		metricsRegistryList := metricsRegistryGroupMap[group.ID]
		if len(metricsRegistryList) == 0 {
			continue
		}

		// 将复合指标的表达式重新生成
		simpleMetricIdVariateMap := make(map[string]string)
		complexMetricList := make([]*MetricRegistry, 0)
		for _, metric := range metricsRegistryList {
			if metric.MetricType == enum.MetricSimpleType {
				simpleMetricIdVariateMap[fmt.Sprintf("m%d", metric.ID)] = metric.MetricAlias
			} else {
				complexMetricList = append(complexMetricList, metric)
			}
		}
		for _, metric := range complexMetricList {
			metric.CompositeMetricExpressionDesc = metric.CompositeMetricExpression
			for mid, alias := range simpleMetricIdVariateMap {
				metric.CompositeMetricExpressionDesc = strings.Replace(metric.CompositeMetricExpressionDesc, mid, alias, -1)
			}
			// 重新赋值sub中的metric alias
			if len(metric.SubQueryMetricsList) > 0 {
				for _, subMetric := range metric.SubQueryMetricsList {
					subMetric.MetricAlias = simpleMetricIdVariateMap[fmt.Sprintf("m%d", subMetric.MetricId)]
				}
			}
		}
		group.Metrics = metricsRegistryList

		metricsLabelList := metricsLabelGroupMap[group.ID]
		group.Labels = metricsLabelList
	}
	return nil
}

func (mg *MetricGroup) GetMetricById(metricId int64) *MetricRegistry {
	if len(mg.Metrics) == 0 {
		return nil
	}
	for _, metric := range mg.Metrics {
		if metric.ID == metricId {
			return metric
		}
	}
	return nil
}

func (mg *MetricGroup) GetLabelByLabelKey(labelKey string) *MetricLabel {
	for _, label := range mg.Labels {
		if label.LabelKey == labelKey {
			return label
		}
	}
	return nil
}

func (mg *MetricGroup) IsLabelKeyRegister(labelKey string) bool {
	for _, label := range mg.Labels {
		if label.LabelKey == labelKey {
			return true
		}
	}
	return false
}
