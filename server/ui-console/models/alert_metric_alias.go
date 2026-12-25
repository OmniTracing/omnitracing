package models

import (
	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"time"
)

type AlertMetricAlias struct {
	Id            int64                   `json:"id" gorm:"primaryKey"`
	Name          string                  `json:"name"`
	Category      string                  `json:"category"`
	Express       string                  `json:"express"`
	Unit          string                  `json:"unit"`
	ShowTimeRange bool                    `json:"show_time_range"`
	OperatorEnum  []rule.PromOperatorEnum `json:"operator_enum" gorm:"-"`
	CreateAt      time.Time               `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt      time.Time               `json:"-" gorm:"default:CURRENT_TIMESTAMP"`
	CreateBy      string                  `json:"-"`
	UpdateBy      string                  `json:"-"`
	Deleted       string                  `json:"-" gorm:"default:n"`
}

func (alias *AlertMetricAlias) TableName() string {
	return "alert_metric_alias"
}

// 通过主类型分类
func MetricAliasGroupByCate(ctx *ctx.Context) (map[string][]*AlertMetricAlias, error) {
	result := make(map[string][]*AlertMetricAlias)
	// 查DB
	session := DB(ctx).Where("deleted = ?", "n")
	var lst []*AlertMetricAlias
	err := session.Find(&lst).Error
	if err != nil {
		return result, err
	}
	if len(lst) == 0 {
		return result, nil
	}
	for _, metricAlias := range lst {
		category := metricAlias.Category
		SetAliasOperator(metricAlias)
		result[category] = append(result[category], metricAlias)
	}
	return result, nil
}

// 通过分类查询
func ListMetricAlias(ctx *ctx.Context, category string) ([]*AlertMetricAlias, error) {
	// 查DB
	session := DB(ctx).Where("category = ? and deleted = ?", category, "n")
	var lst []*AlertMetricAlias
	err := session.Find(&lst).Error
	if err != nil {
		return lst, err
	}
	return lst, nil
}

// 通过分类查询
func ListMetricAliasByIds(ctx *ctx.Context, ids []int64) ([]*AlertMetricAlias, error) {
	// 查DB
	session := DB(ctx).Where("id in ? and deleted = ?", ids, "n")
	var lst []*AlertMetricAlias
	err := session.Find(&lst).Error
	if err != nil {
		return lst, err
	}
	return lst, nil
}

func AlertMetricAliasGetAll(ctx *ctx.Context) ([]*AlertMetricAlias, error) {
	// 查DB
	session := DB(ctx).Where("deleted = ?", "n")
	var lst []*AlertMetricAlias
	err := session.Find(&lst).Error
	if err != nil {
		return lst, err
	}
	return lst, nil
}

func AlertMetricAliasStatistics(ctx *ctx.Context) (*Statistics, error) {
	session := DB(ctx).Model(&AlertMetricAlias{}).Select("count(*) as total", "UNIX_TIMESTAMP(max(update_at)) as last_updated")

	var stats []*Statistics
	err := session.Find(&stats).Error
	if err != nil {
		return nil, err
	}

	return stats[0], nil
}

func SetAliasOperator(alias *AlertMetricAlias) {
	operatorEnum := make([]rule.PromOperatorEnum, len(rule.PromOperatorEnumList))
	for i, enum := range rule.PromOperatorEnumList {
		operatorEnum[i] = rule.PromOperatorEnum{
			Name: enum.Name,
			Code: enum.Code,
			Unit: enum.Unit,
		}
		if enum.Code == rule.MomWave || enum.Code == rule.MomUp || enum.Code == rule.MomDown {
			continue
		}
		operatorEnum[i].Unit = alias.Unit
	}
	alias.OperatorEnum = operatorEnum
}
