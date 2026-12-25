package models

import (
	"time"

	"github.com/ccfos/nightingale/v6/pkg/ctx"
)

type AlertMetricCategory struct {
	Id       int64     `json:"id" gorm:"primaryKey"`
	Name     string    `json:"name"`
	Category string    `json:"category"`
	CreateBy string    `json:"-"`
	UpdateBy string    `json:"-"`
	CreateAt time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt time.Time `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	Deleted  string    `json:"-" gorm:"default:n"`
}

func (t *AlertMetricCategory) TableName() string {
	return "alert_metric_category"
}

// 查询所有的数据
func ListAllMetricCategory(ctx *ctx.Context) ([]*AlertMetricCategory, error) {
	// 查DB
	session := DB(ctx).Where("deleted = ?", "n").Order("name")
	var lst []*AlertMetricCategory
	err := session.Find(&lst).Error
	return lst, err
}