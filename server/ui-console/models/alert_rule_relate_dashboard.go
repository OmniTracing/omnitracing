package models

import (
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/pkg/errors"
	"time"
)

type DashBoardType string

const (
	CustomMetric    DashBoardType = "CUSTOM_METRIC"
	CustomDashboard DashBoardType = "CUSTOM_DASHBOARD"
)

type AlertRuleRelateDashboard struct {
	Id            int64         `json:"id" gorm:"primaryKey"`
	AlertRuleId   int64         `json:"alert_rule_id" gorm:"alert_rule_id"`
	DashboardType DashBoardType `json:"dashboard_type" gorm:"dashboard_type"`
	RelateId      string        `json:"relate_id" gorm:"relate_id"`
	CreateAt      time.Time     `json:"createAt" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt      time.Time     `json:"updateAt" gorm:"default:CURRENT_TIMESTAMP"`
	CreateBy      string        `json:"create_by"`
	UpdateBy      string        `json:"update_by"`
	Deleted       int           `json:"-" gorm:"default:0"`
}

func (ad *AlertRuleRelateDashboard) TableName() string {
	return "alert_rule_relate_dashboard"
}

func (ad *AlertRuleRelateDashboard) Verify() error {
	if ad.AlertRuleId == 0 {
		return errors.New("告警规则id为空")
	}
	if ad.DashboardType == "" {
		return errors.New("关联dashboard类型为空")
	}
	if ad.RelateId == "" {
		return errors.New("关联dashboard id为空")
	}
	return nil
}
func (ad *AlertRuleRelateDashboard) Insert(ctx *ctx.Context) error {
	if err := ad.Verify(); err != nil {
		return err
	}

	err := Insert(ctx, ad)
	if err != nil {
		return err
	}

	return nil
}

func QueryRelateRuleId(ctx *ctx.Context, relateIds []string, dashboardType DashBoardType) ([]*AlertRuleRelateDashboard, error) {
	alertRuleRelateDashboard := make([]*AlertRuleRelateDashboard, 0)
	err := DB(ctx).Where("relate_id in ? and dashboard_type = ?", relateIds, dashboardType).Find(&alertRuleRelateDashboard).Error
	if err != nil {
		return nil, err
	}
	return alertRuleRelateDashboard, nil
}
