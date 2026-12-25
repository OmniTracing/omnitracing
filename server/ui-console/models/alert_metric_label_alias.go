package models

import (
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"time"
)

type AlertMetricLabelAlias struct {
	Id       int64     `json:"id" gorm:"primaryKey"`
	Name     string    `json:"name"`
	Label    string    `json:"label"`
	Category string    `json:"category"`
	CreateAt time.Time `json:"createAt" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt time.Time `json:"updateAt" gorm:"default:CURRENT_TIMESTAMP"`
	CreateBy string    `json:"create_by"`
	UpdateBy string    `json:"update_by"`
	Deleted  string    `json:"-" gorm:"default:n"`
}

func (alias *AlertMetricLabelAlias) TableName() string {
	return "alert_metric_label_alias"
}

// 通过指标分类查询标签别名
func ListMetricLabelAlias(ctx *ctx.Context, category string) ([]*AlertMetricLabelAlias, error) {
	// 查DB
	session := DB(ctx).Where("category = ? and deleted = ?", category, "n")
	var lst []*AlertMetricLabelAlias
	err := session.Find(&lst).Error
	if err != nil {
		return lst, err
	}
	if len(lst) == 0 {
		return lst, nil
	}
	return lst, nil
}
