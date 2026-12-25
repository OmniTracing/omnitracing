package router

import (
	"errors"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
	"strings"
)

type ChartPure struct {
	Configs string `json:"configs"`
	Weight  int    `json:"weight"`
}

type ChartGroupPure struct {
	Name   string      `json:"name"`
	Weight int         `json:"weight"`
	Charts []ChartPure `json:"charts"`
}

type DashboardPure struct {
	Name        string           `json:"name"`
	Tags        string           `json:"tags"`
	Configs     string           `json:"configs"`
	ChartGroups []ChartGroupPure `json:"chart_groups"`
}

type DashboardRelateAlertRuleDto struct {
	RelateId    string `json:"relate_id"`
	AlertRuleId int64  `json:"alert_rule_id"`
}

func (rt *Router) getRelateAlertRule(c *gin.Context) {
	dashboardType := ginx.QueryStr(c, "dashboard_type", "")
	relateIds := ginx.QueryStr(c, "relate_ids", "")
	if dashboardType == "" {
		ginx.NewRender(c).Data(nil, errors.New("dashboard 类型不能为空"))
		return
	}

	relateList := strings.Split(relateIds, ",")
	if len(relateList) == 0 {
		ginx.NewRender(c).Data(nil, errors.New("关联id不能为空"))
		return
	}
	alertRuleRelateDashboards, err := models.QueryRelateRuleId(rt.Ctx, relateList, models.DashBoardType(dashboardType))
	if err != nil {
		ginx.NewRender(c).Data(nil, errors.New("查询dashboard关联告警规则id失败,err:"+err.Error()))
		return
	}
	dashboardRelateAlertRules := make([]DashboardRelateAlertRuleDto, 0)
	for _, alertRule := range alertRuleRelateDashboards {
		dashboardRelateAlertRules = append(dashboardRelateAlertRules, DashboardRelateAlertRuleDto{
			RelateId:    alertRule.RelateId,
			AlertRuleId: alertRule.AlertRuleId,
		})
	}
	ginx.NewRender(c).Data(dashboardRelateAlertRules, nil)
}
