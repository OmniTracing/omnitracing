package router

import (
	"time"

	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

// 模板列表,更多模板
// 指标映射接口
// 指标大

const (
	TEMPLATE_TOP  = "template_top"  // 置顶模板
	TEMPLATE_MORE = "template_more" // 更多的模板
)

// Return all, front-end search and paging
func (rt *Router) prom(c *gin.Context) {
	bgid := ginx.UrlParamInt64(c, "id")
	lst, err := models.AlertMuteGetsByBG(rt.Ctx, bgid)

	ginx.NewRender(c).Data(lst, err)
}

// 指标分类
func (rt *Router) listAllMetricCategory(c *gin.Context) {
	lst, err := models.ListAllMetricCategory(rt.Ctx)
	ginx.NewRender(c).Data(lst, err)
}

// 所有指标别名映射
func (rt *Router) metricAliasGroupByCate(c *gin.Context) {
	aliasMap, err := models.MetricAliasGroupByCate(rt.Ctx)
	ginx.NewRender(c).Data(aliasMap, err)
}

// 所有指标别名映射
func (rt *Router) listMetricAlias(c *gin.Context) {
	category := ginx.QueryStr(c, "category")
	lst, err := models.ListMetricAlias(rt.Ctx, category)
	ginx.NewRender(c).Data(lst, err)
}

// 指标模板
func (rt *Router) listAllMetricTemplate(c *gin.Context) {
	m, err := models.ListMetricGroupTemplateGroupByType(rt.Ctx, []string{TEMPLATE_TOP, TEMPLATE_MORE})
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	res := make(map[string][]map[string]any)
	topList := make([]map[string]any, 0)
	moreList := make([]map[string]any, 0)
	for _, template := range m {
		templateMap, err := template.ChangeToTemplateMap()
		if err != nil {
			logger.Warningf("get template map err: %v", err)
			continue
		}
		if template.Type == TEMPLATE_TOP {
			topList = append(topList, templateMap)
		}
		if template.Type == TEMPLATE_MORE {
			moreList = append(moreList, templateMap)
		}
	}
	res[TEMPLATE_TOP] = topList
	res[TEMPLATE_MORE] = moreList

	ginx.NewRender(c).Data(res, nil)
}

// 指标模板
func (rt *Router) getMetricTemplate(c *gin.Context) {
	id := ginx.QueryInt64(c, "id")
	info, err := models.GetMetricGroupTemplateById(rt.Ctx, id)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	toMap, err := info.ChangeToTemplateMap()
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
	}

	ginx.NewRender(c).Data(toMap, err)
}

// 生成QL语句
func (rt *Router) genQl(c *gin.Context) {
	var buider models.PromQLEasyBuilder
	ginx.BindJSON(c, &buider)
	ql, err := buider.GenPromQL(rt.Ctx)
	ginx.NewRender(c).Data(ql, err)
}

// 获取所有的枚举
func (rt *Router) listEnum(c *gin.Context) {
	// 操作符号
	operatorEnumMap := rule.PromOperatorEnumList
	// 时间类型
	timeUnitEnumMap := rule.PromTimeUnitEnumList
	// 标签比较符
	labelOperatorEnumMap := rule.PromLabelOperatorEnumList

	var m = make(map[string]interface{})
	m["operatorEnum"] = operatorEnumMap
	m["timeEnum"] = timeUnitEnumMap
	// 标签操作符
	m["labelOperatorEnum"] = labelOperatorEnumMap

	ginx.NewRender(c).Data(m, nil)
}

// 获取所有的枚举
func (rt *Router) listLabelName(c *gin.Context) {
	category := ginx.QueryStr(c, "category")
	lst, _ := models.ListMetricLabelAlias(rt.Ctx, category)
	ginx.NewRender(c).Data(lst, nil)
}

// 指标label list
func (rt *Router) listMetricLabel(c *gin.Context) {
	label := ginx.QueryStr(c, "label", "")
	promClients := rt.PromClients
	cli := promClients.GetCli(rt.ApolloProperties.DefaultDatasourceId)
	if cli == nil {
		ginx.NewRender(c).Message("get client error")
		return
	}
	// log 开始时间 start time
	logger.Infof("QueryRange start time : %v", time.Now())
	var lst []string
	labelValues, w, err := cli.LabelValues(rt.Ctx.Ctx, label, []string{})
	if err != nil {
		logger.Errorf("LabelValues error, error : %v, warnings : %v", err, w)
		ginx.NewRender(c).Data(lst, err)
		return
	}
	logger.Infof("QueryRange end time : %v", time.Now())
	ginx.NewRender(c).Data(labelValues, err)
}
