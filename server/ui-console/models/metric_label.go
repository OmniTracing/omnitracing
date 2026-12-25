package models

import (
	"fmt"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/pkg/errors"
	"time"
)

type MetricLabel struct {
	ID            int64           `gorm:"primaryKey" json:"id"`
	MetricGroupID int64           `json:"metric_group_id"`
	LabelKey      string          `json:"label_key"`
	Source        enum.SourceType `json:"source" gorm:"column:metric_label_source"`
	LabelAlias    string          `json:"label_alias"`
	Deleted       int
	CreateAt      time.Time `gorm:"column:create_at;autoCreateTime;<-:create" `
	CreateBy      string    `json:"create_by"`
	UpdateAt      time.Time `gorm:"column:update_at;autoUpdateTime" json:"update_at"`
	UpdateBy      string    `json:"update_by"`
}

func (ml *MetricLabel) TableName() string {
	return "metric_label"
}

func (ml *MetricLabel) Verify() error {
	if ml.MetricGroupID == 0 {
		return errors.New("注册维度所属指标组id为空")
	}
	if ml.LabelKey == "" {
		return errors.New("维度key不能为空")
	}
	if ml.LabelAlias == "" {
		return errors.New("维度别名不能为空")
	}
	if !VerifyAlias(ml.LabelAlias) {
		return errors.New("维度别名格式不支持")
	}
	if ml.Source != enum.SourceSystemType && ml.Source != enum.SourceCustomType {
		return errors.New("维度来源类型错误")
	}
	return nil
}

func (ml *MetricLabel) Insert(ctx *ctx.Context) error {
	if err := ml.Verify(); err != nil {
		return err
	}

	err := Insert(ctx, ml)
	if err != nil {
		return err
	}
	return nil
}

func (ml *MetricLabel) Delete(ctx *ctx.Context) error {
	if ml.ID == 0 {
		return errors.New("id is required")
	}
	if err := ml.DeleteCheck(ctx); err != nil {
		return err
	}

	err := DB(ctx).Delete(&ml).Error
	if err != nil {
		return err
	}
	return nil
}

func (ml *MetricLabel) DeleteCheck(ctx *ctx.Context) error {
	ruleName, err := GetUseMetricLabelAlertRuleNames(ctx, ml.LabelKey)
	if err != nil {
		return errors.Wrap(err, "检查维度使用失败, err:"+err.Error())
	}
	if len(ruleName) > 0 {
		ruleNumDesc := ""
		if len(ruleName) > 1 {
			ruleNumDesc = fmt.Sprintf("等%d条", len(ruleName))
		}
		return fmt.Errorf("该维度被 %s %s告警规则引用，请先去掉对该维度的使用后在删除", ruleName[0], ruleNumDesc)
	}
	return nil
}

func (ml *MetricLabel) DeleteByMetricGroupID(ctx *ctx.Context) error {
	if ml.MetricGroupID == 0 {
		return errors.New("metric_group_id is required")
	}
	err := DB(ctx).Where("metric_group_id = ?", ml.MetricGroupID).Delete(&ml).Error
	if err != nil {
		return err
	}
	return nil
}

func (ml *MetricLabel) Update(ctx *ctx.Context) error {
	if ml.ID == 0 {
		return errors.New("id is required")
	}
	if err := ml.Verify(); err != nil {
		return err
	}

	err := DB(ctx).Save(ml).Error
	if err != nil {
		return err
	}
	return nil
}

func GetMetricLabelByGroupID(ctx *ctx.Context, metricGroupId int64) ([]*MetricLabel, error) {
	metricLabelList := make([]*MetricLabel, 0)
	err := DB(ctx).Where("metric_group_id = ?", metricGroupId).Find(&metricLabelList).Error
	if err != nil {
		return nil, err
	}
	return metricLabelList, nil
}

func GetMetricLabelByGroupIDs(ctx *ctx.Context, metricGroupIds []int64) ([]*MetricLabel, error) {
	metricLabelList := make([]*MetricLabel, 0)
	err := DB(ctx).Where("metric_group_id in ?", metricGroupIds).Find(&metricLabelList).Error
	if err != nil {
		return nil, err
	}
	return metricLabelList, nil
}

func GetMetricLabelById(ctx *ctx.Context, metricLabelId int64) (*MetricLabel, error) {
	var metricLabel MetricLabel
	err := DB(ctx).Where("id = ?", metricLabelId).Find(&metricLabel).Error
	if err != nil {
		return nil, err
	}
	return &metricLabel, nil
}
