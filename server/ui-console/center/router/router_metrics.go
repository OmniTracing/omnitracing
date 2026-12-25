package router

import (
	"context"
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/observe"
	"github.com/ccfos/nightingale/v6/pkg/util"
	"github.com/gin-gonic/gin"
	"github.com/pkg/errors"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	"gorm.io/gorm"
	"strconv"
	"strings"
	"time"
)

type MetricGroupDto struct {
	MetricGroupId       int64                `json:"metric_group_id"`
	MetricGroupKey      string               `json:"metric_group_key"`
	MetricGroupAlias    string               `json:"metric_group_alias"`
	MetricGroupCategory string               `json:"metric_group_category"`
	MetricGroupKeyDesc  string               `json:"metric_group_key_desc"`
	Source              enum.SourceType      `json:"source"`
	TargetId            string               `json:"target_id"`
	Metrics             []*MetricRegistryDto `json:"metrics"`
	Labels              []*MetricLabelDto    `json:"labels"`
	MetricRegistryDesc  string               `json:"metric_registry_desc"`
	MetricLabelDesc     string               `json:"metric_label_desc"`
}

type MetricRegistryDto struct {
	ID                        int64                    `json:"id"`
	MetricGroupID             int64                    `json:"metric_group_id"`
	MetricKey                 string                   `json:"metric_key"`
	MetricType                enum.MetricType          `json:"metric_type"`
	MetricAlias               string                   `json:"metric_alias"`
	Unit                      string                   `json:"unit"`
	DataType                  enum.MetricDataType      `json:"data_type"`
	ComputeType               enum.MetricComputeType   `json:"compute_type"`
	QuantileValue             float64                  `json:"quantile_value,omitempty"`
	GroupType                 enum.MetricGroupType     `json:"group_type,omitempty"`
	SubQueryMetrics           []*models.SubQueryMetric `json:"sub_query_metrics,omitempty"`
	CompositeMetricExpression string                   `json:"composite_metric_expression,omitempty"`
	Source                    enum.SourceType          `json:"source"`
	Display                   int                      `json:"display"`
	CreateAt                  time.Time                `gorm:"column:create_at;autoCreateTime;<-:create" `
	CreateBy                  string                   `json:"create_by"`
	UpdateAt                  time.Time                `gorm:"column:update_at;autoUpdateTime" json:"update_at"`
	UpdateBy                  string                   `json:"update_by"`
}

type MetricLabelDto struct {
	ID            int64           `json:"id"`
	MetricGroupID int64           `json:"metric_group_id"`
	LabelKey      string          `json:"label_key"`
	Source        enum.SourceType `json:"source"`
	LabelAlias    string          `json:"label_alias"`
	Deleted       int
	CreateAt      time.Time `gorm:"column:create_at;autoCreateTime;<-:create" `
	CreateBy      string    `json:"create_by"`
	UpdateAt      time.Time `gorm:"column:update_at;autoUpdateTime" json:"update_at"`
	UpdateBy      string    `json:"update_by"`
}

type OptionsType struct {
	Code string `json:"code"`
	Name string `json:"name"`
}

type MetricAlertConfigInfo struct {
	ReportedRegisteredLabel map[string]string `json:"reported_registered_label"`
	TimeRange               bool              `json:"time_range"`
}

var MetricGroupCacheKeyPre = "metric_group_cache_key:%d"

var DefaultFilterLabel = map[string]string{
	"service_name":      "服务名",
	"service_namespace": "环境",
}

func (rt *Router) addMetricGroup(c *gin.Context) {
	username := c.MustGet("username").(string)

	var metricGroup models.MetricGroup
	ginx.BindJSON(c, &metricGroup)

	err := metricGroup.Verify()
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	err = models.WithTransaction(rt.Ctx, func(tx *gorm.DB) error {
		txContext := &ctx.Context{
			DB: tx,
		}

		if err = metricGroup.Insert(txContext); err != nil {
			return err
		}
		logger.Infof("metric  group add, ID:%d", metricGroup.ID)

		// 简单指标先新增
		simpleMetricAliasMap := make(map[string]int64)
		complexMetrics := make([]*models.MetricRegistry, 0)
		for _, metric := range metricGroup.Metrics {
			metric.CreateBy = username
			metric.UpdateBy = username
			metric.MetricGroupID = metricGroup.ID
			if metric.MetricType == enum.MetricSimpleType {
				if err = metric.Insert(txContext); err != nil {
					return err
				}
				simpleMetricAliasMap[metric.MetricAlias] = metric.ID
			} else if metric.MetricType == enum.MetricComplexType {
				complexMetrics = append(complexMetrics, metric)
			}
		}

		// 复合指标新增
		for _, complexMetric := range complexMetrics {
			// 填充引用简单指标id
			err = complexMetric.FillCiteSimpleMetricId(simpleMetricAliasMap)
			if err != nil {
				return err
			}

			if err = complexMetric.Insert(txContext); err != nil {
				return err
			}
		}

		for _, label := range metricGroup.Labels {
			label.CreateBy = username
			label.UpdateBy = username
			label.MetricGroupID = metricGroup.ID
			if err = label.Insert(txContext); err != nil {
				return err
			}
		}
		return nil
	})

	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	ginx.NewRender(c).Message(nil)
}

func (rt *Router) updateMetricGroup(c *gin.Context) {
	metricGroupDto := &MetricGroupDto{}
	ginx.BindJSON(c, &metricGroupDto)

	if metricGroupDto.MetricGroupId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric_group_id is null"))
		return
	}

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupDto.MetricGroupId))

	metricGroup := &models.MetricGroup{
		ID:                  metricGroupDto.MetricGroupId,
		MetricGroupKey:      metricGroupDto.MetricGroupKey,
		MetricGroupAlias:    metricGroupDto.MetricGroupAlias,
		MetricGroupCategory: metricGroupDto.MetricGroupCategory,
		TargetID:            metricGroupDto.TargetId,
		Source:              metricGroupDto.Source,
	}
	err := metricGroup.Update(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Data(nil, nil)
}

func (rt *Router) listMetricGroup(c *gin.Context) {
	_ = c.MustGet("username").(string)

	pageNo := ginx.QueryInt(c, "pageNo", 1)
	pageSize := ginx.QueryInt(c, "pageSize", 10)
	source := ginx.QueryStr(c, "source", "")
	category := ginx.QueryStr(c, "category", "")
	if source == "" && category == "" {
		ginx.NewRender(c).Data(nil, errors.New("source and category is empty"))
		return
	}

	projectIdStr := c.GetHeader("X-Project-Id")
	if projectIdStr == "" {
		ginx.NewRender(c).Data(nil, errors.New("projectId is empty"))
		return
	}

	var targetIds []string
	if enum.SourceType(source) == enum.SourceCustomType || enum.MetricGroupCategoryType(category) == enum.MetricGroupCategoryCustom {
		targetId := ginx.QueryStr(c, "targetId", "")
		if targetId == "" {
			// 从header中获取projectId,再从projectId中获取targetIds
			projectId, err := strconv.ParseInt(projectIdStr, 10, 64)
			if err != nil {
				ginx.NewRender(c).Data(nil, errors.New("projectId is error"))
				return
			}

			obTargetList, err := models.ObTargetGets(rt.Ctx, &models.ObTargetQuery{ProjectId: projectId})
			if err != nil {
				ginx.NewRender(c).Data(nil, err)
				return
			}

			if obTargetList == nil || len(obTargetList) == 0 {
				ginx.NewRender(c).Data(gin.H{
					"list":  []*models.MetricGroup{},
					"total": 0,
				}, nil)
				return
			}

			for _, target := range obTargetList {
				targetIds = append(targetIds, target.TargetId)
			}
		} else {
			targetIds = append(targetIds, targetId)
		}
	}

	metricGroups, count, err := models.ListMetricGroupByTargetIds(rt.Ctx, targetIds, source, category, pageNo, pageSize)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if len(metricGroups) == 0 {
		ginx.NewRender(c).Data(gin.H{
			"list":  []*models.MetricGroup{},
			"total": 0,
		}, nil)
		return
	}

	var metricGroupDtoList []*MetricGroupDto
	for _, metricGroup := range metricGroups {
		metricGroupDto, err := genMetricGroupDto(metricGroup)
		if err != nil {
			ginx.NewRender(c).Data(nil, err)
			return
		}
		metricGroupDtoList = append(metricGroupDtoList, metricGroupDto)
	}

	ginx.NewRender(c).Data(gin.H{
		"list":  metricGroupDtoList,
		"total": count,
	}, nil)
}

func (rt *Router) listMetricGroupOpenapi(c *gin.Context) {
	pageNo := ginx.QueryInt(c, "pageNo", 1)
	pageSize := ginx.QueryInt(c, "pageSize", 10)
	source := ginx.QueryStr(c, "source", "")
	category := ginx.QueryStr(c, "category", "")
	if source == "" && category == "" {
		ginx.NewRender(c).Data(nil, errors.New("source and category is empty"))
		return
	}

	projectIdStr := c.GetHeader("X-Project-Id")
	if projectIdStr == "" {
		ginx.NewRender(c).Data(nil, errors.New("projectId is empty"))
		return
	}

	var targetIds []string
	if enum.SourceType(source) == enum.SourceCustomType || enum.MetricGroupCategoryType(category) == enum.MetricGroupCategoryCustom {
		targetId := ginx.QueryStr(c, "targetId", "")
		if targetId == "" {
			// 从header中获取projectId,再从projectId中获取targetIds
			projectId, err := strconv.ParseInt(projectIdStr, 10, 64)
			if err != nil {
				ginx.NewRender(c).Data(nil, errors.New("projectId is error"))
				return
			}

			obTargetList, err := models.ObTargetGets(rt.Ctx, &models.ObTargetQuery{ProjectId: projectId})
			if err != nil {
				ginx.NewRender(c).Data(nil, err)
				return
			}

			if obTargetList == nil || len(obTargetList) == 0 {
				ginx.NewRender(c).Data(gin.H{
					"list":  []*models.MetricGroup{},
					"total": 0,
				}, nil)
				return
			}

			for _, target := range obTargetList {
				targetIds = append(targetIds, target.TargetId)
			}
		} else {
			targetIds = append(targetIds, targetId)
		}
	}

	metricGroups, count, err := models.ListMetricGroupByTargetIds(rt.Ctx, targetIds, source, category, pageNo, pageSize)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if len(metricGroups) == 0 {
		ginx.NewRender(c).Data(gin.H{
			"list":  []*models.MetricGroup{},
			"total": 0,
		}, nil)
		return
	}

	var metricGroupDtoList []*MetricGroupDto
	for _, metricGroup := range metricGroups {
		metricGroupDto, err := genMetricGroupDto(metricGroup)
		if err != nil {
			ginx.NewRender(c).Data(nil, err)
			return
		}
		metricGroupDtoList = append(metricGroupDtoList, metricGroupDto)
	}

	ginx.NewRender(c).Data(gin.H{
		"list":  metricGroupDtoList,
		"total": count,
	}, nil)
}

func (rt *Router) getMetricGroup(c *gin.Context) {
	metricGroupId := ginx.UrlParamInt64(c, "id")
	if metricGroupId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric group id is 0"))
		return
	}

	var metricGroupDto *MetricGroupDto
	err := rt.redisCacheGet(fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupId), metricGroupDto)
	if err == nil {
		ginx.NewRender(c).Data(metricGroupDto, nil)
		return
	}

	metricGroup, err := models.GetMetricGroupByID(rt.Ctx, metricGroupId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if metricGroup == nil {
		ginx.NewRender(c).Data(nil, nil)
		return
	}

	metricGroupDto, err = genMetricGroupDto(metricGroup)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	rt.redisCacheSet(fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupId), metricGroupDto, time.Minute*30)

	ginx.NewRender(c).Data(metricGroupDto, nil)
}

func (rt *Router) getMetricGroupOpenApi(c *gin.Context) {
	metricGroupId := ginx.UrlParamInt64(c, "id")
	if metricGroupId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric group id is 0"))
		return
	}
	var metricGroup *models.MetricGroup
	err := rt.redisCacheGet(fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupId), metricGroup)
	if err == nil {
		ginx.NewRender(c).Data(metricGroup, nil)
		return
	}

	metricGroup, err = models.GetMetricGroupByID(rt.Ctx, metricGroupId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if metricGroup == nil {
		ginx.NewRender(c).Data(nil, nil)
		return
	}

	rt.redisCacheSet(fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupId), metricGroup, time.Minute*30)

	ginx.NewRender(c).Data(metricGroup, nil)
}

func (rt *Router) deleteMetricGroup(c *gin.Context) {
	metricGroupId := ginx.UrlParamInt64(c, "id")
	if metricGroupId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric group id is zero"))
		return
	}

	err := models.WithTransaction(rt.Ctx, func(tx *gorm.DB) error {
		txContext := &ctx.Context{
			DB: tx,
		}
		mg := &models.MetricGroup{ID: metricGroupId}
		if err := mg.Delete(txContext); err != nil {
			return err
		}
		mr := &models.MetricRegistry{MetricGroupID: metricGroupId}
		if err := mr.DeleteByMetricGroupId(txContext); err != nil {
			return err
		}
		ml := &models.MetricLabel{MetricGroupID: metricGroupId}
		if err := ml.DeleteByMetricGroupID(txContext); err != nil {
			return err
		}
		return nil
	})
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricGroupId))

	ginx.NewRender(c).Message(nil, nil)
}

func (rt *Router) addMetric(c *gin.Context) {
	username := c.MustGet("username").(string)

	metricRegistry := &models.MetricRegistry{}
	ginx.BindJSON(c, metricRegistry)
	metricRegistry.CreateBy = username
	metricRegistry.UpdateBy = username

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricRegistry.MetricGroupID))

	// 检查alias是否存在
	metrics, err := models.GetMetricRegistryByGroupID(rt.Ctx, metricRegistry.MetricGroupID)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	metricAliases := make(map[string]int64)
	for _, metric := range metrics {
		if metricRegistry.MetricAlias == metric.MetricAlias {
			ginx.NewRender(c).Data(nil, fmt.Errorf("指标别名[%s]已存在", metricRegistry.MetricAlias))
			return
		}
		metricAliases[metric.MetricAlias] = metric.ID
	}
	// 检查复合指标表达式变量
	err = metricRegistry.VerifyCompositeMetricExpressionVariates(metricAliases)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	// 填充复合指标表达式中的alias
	err = metricRegistry.FillCiteSimpleMetricId(metricAliases)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	err = metricRegistry.Insert(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Message(nil)
}

func (rt *Router) updateMeitricCheck(c *gin.Context) {
	_ = c.MustGet("username").(string)

	metricRegistry := &models.MetricRegistry{}
	ginx.BindJSON(c, metricRegistry)

	ruleName, err := metricRegistry.AlertRuleUseCheck(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if len(ruleName) > 0 {
		ruleNumDesc := ""
		if len(ruleName) > 1 {
			ruleNumDesc = fmt.Sprintf("等%d条", len(ruleName))
		}
		ginx.NewRender(c).Data(gin.H{
			"check": false,
			"msg":   fmt.Sprintf("该指标被告警规则 %s %s引用，更新后告警规则检测条件也会对应更新，是否确认更新？", ruleName[0], ruleNumDesc),
		}, nil)
		return
	}

	ginx.NewRender(c).Data(gin.H{
		"check": true,
		"msg":   "",
	}, nil)

}

func (rt *Router) updateMetric(c *gin.Context) {
	username := c.MustGet("username").(string)

	metricRegistry := &models.MetricRegistry{}
	ginx.BindJSON(c, metricRegistry)

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricRegistry.MetricGroupID))

	// 检查alias是否存在
	metrics, err := models.GetMetricRegistryByGroupID(rt.Ctx, metricRegistry.MetricGroupID)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	metricAliases := make(map[string]int64)
	for _, metric := range metrics {
		if metricRegistry.MetricAlias == metric.MetricAlias && metric.ID != metricRegistry.ID {
			ginx.NewRender(c).Data(nil, fmt.Errorf("指标别名[%s]已存在", metricRegistry.MetricAlias))
			return
		}
		metricAliases[metric.MetricAlias] = metric.ID
	}
	// 检查复合指标表达式
	err = metricRegistry.VerifyCompositeMetricExpressionVariates(metricAliases)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	// 填充复合指标表达式中的alias指标id
	err = metricRegistry.FillCiteSimpleMetricId(metricAliases)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	metricRegistry.UpdateBy = username
	err = metricRegistry.Update(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	ginx.NewRender(c).Message(nil)
}

func (rt *Router) getMetricById(c *gin.Context) {
	metricId := ginx.UrlParamInt64(c, "id")
	if metricId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric id is empty"))
		return
	}
	metric, err := models.GetMetricRegistryByID(rt.Ctx, metricId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Data(metric, nil)
}

func (rt *Router) deleteMetric(c *gin.Context) {
	metricId := ginx.UrlParamInt64(c, "id")
	if metricId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric id is requested"))
		return
	}

	metricRegistry, err := models.GetMetricRegistryByID(rt.Ctx, metricId)
	if err != nil {
		ginx.NewRender(c).Data(nil, "get metric by id err"+err.Error())
		return
	}

	if metricRegistry == nil {
		ginx.NewRender(c).Data(nil, "metric does not exist")
		return
	}

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricRegistry.MetricGroupID))

	err = metricRegistry.Delete(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Message(nil)
}

func (rt *Router) addMetricLabel(c *gin.Context) {
	username := c.MustGet("username").(string)

	var metricLabel models.MetricLabel
	ginx.BindJSON(c, &metricLabel)

	metricLabel.CreateBy = username
	metricLabel.UpdateBy = username

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricLabel.MetricGroupID))

	err := metricLabel.Insert(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Message(nil)
}

func (rt *Router) updateMetricLabel(c *gin.Context) {
	username := c.MustGet("username").(string)

	var metricLabel models.MetricLabel
	ginx.BindJSON(c, &metricLabel)

	metricLabel.UpdateBy = username

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricLabel.MetricGroupID))

	err := metricLabel.Update(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	ginx.NewRender(c).Message(nil)
}

func (rt *Router) deleteMetricLabel(c *gin.Context) {
	metricLabelId := ginx.UrlParamInt64(c, "id")
	if metricLabelId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("metric label id is requested"))
		return
	}

	metricLabel, err := models.GetMetricLabelById(rt.Ctx, metricLabelId)
	if err != nil {
		ginx.NewRender(c).Data(nil, "found metric label by id err"+err.Error())
		return
	}

	rt.Redis.Del(context.Background(), fmt.Sprintf(MetricGroupCacheKeyPre, metricLabel.MetricGroupID))

	err = metricLabel.Delete(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	ginx.NewRender(c).Message(nil)
}

func (rt *Router) getSystemLabel(c *gin.Context) {
	labelsJsonStr := rt.ApolloProperties.MetricRegistryConfig.SystemDefaultLabels
	var systemDefaultLabels []map[string]interface{}
	err := json.Unmarshal([]byte(labelsJsonStr), &systemDefaultLabels)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
	}
	ginx.NewRender(c).Data(systemDefaultLabels, nil)
}

func (rt *Router) getMetricGroupOptional(c *gin.Context) {
	options := make(map[string]interface{})

	// 获取 指标类型
	options["metricType"] = enum.MetricTypeOptions
	// 获取数据类型
	options["metricDataType"] = enum.MetricDataTypeOptions
	// 获取 计算方式
	options["metricComputeType"] = enum.MetricComputeTypeOptions
	// 获取 聚合计算
	options["groupType"] = enum.MetricGroupOptions
	// 获取 label 过滤操作
	options["labelOperator"] = rule.PromLabelOperatorOptions
	// 自定义指标看板过滤操作
	options["customMetricBoardOperator"] = rule.CustomMetricBoardFilterOptions
	// 获取 单位
	unitJson := rt.ApolloProperties.MetricRegistryConfig.MetricUnit
	var unitOptions []map[string]interface{}
	err := json.Unmarshal([]byte(unitJson), &unitOptions)
	if err != nil {
		logger.Errorf("unit json unmarshal err:%v", err)
	}
	options["unitOptions"] = unitOptions

	// 获取指标组分类
	metricGroupCategoryJson := rt.ApolloProperties.MetricRegistryConfig.MetricGroupCategory
	var categoryOptions []map[string]interface{}
	err = json.Unmarshal([]byte(metricGroupCategoryJson), &categoryOptions)
	if err != nil {
		logger.Errorf("category json unmarshal err:%v", err)
	}
	options["metricGroupCategoryOptions"] = categoryOptions

	ginx.NewRender(c).Data(options, nil)

}

func (rt *Router) genMetricPromql(c *gin.Context) {
	metricGroupId := ginx.QueryInt64(c, "metric_group_id")
	metricId := ginx.QueryInt64(c, "metric_id")
	namespace := ginx.QueryStr(c, "namespace", "prod")
	req := observe.QueryMetricDataReq{
		MetricGroupId: metricGroupId,
		Namespace:     namespace,
		MetricId:      metricId,
	}
	promql, err := rt.ObservDataServerClient.GetMetricPromQl(req)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Data(promql, nil)
}

func (rt *Router) getMetricAlertConfigInfo(c *gin.Context) {
	metricGroupId := ginx.QueryInt64(c, "metric_group_id")
	if metricGroupId == 0 {
		ginx.NewRender(c).Data(nil, errors.New("指标组id不能为空"))
		return
	}

	metricIdsStr := ginx.QueryStr(c, "metric_ids")
	if metricIdsStr == "" {
		ginx.NewRender(c).Data(nil, errors.New("指标id为空"))
		return
	}

	metricStrIds := strings.Split(metricIdsStr, ",")
	if len(metricStrIds) == 0 {
		ginx.NewRender(c).Data(nil, errors.New("指标id为空"))
		return
	}
	start := time.Now().UnixMilli()

	metricGroup, err := models.GetMetricGroupByID(rt.Ctx, metricGroupId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	res := make(map[string]any)

	//检查是否需要时间范围
	metricTimeRange := make(map[int64]bool)

	// 获取所有metric_key
	distinctMetricKeys := make([]string, 0)
	metricKeyMetricsMap := make(map[string][]*models.MetricRegistry)
	metricIds := make([]int64, 0)
	for _, metricIdStr := range metricStrIds {
		metricId, err := strconv.ParseInt(metricIdStr, 10, 64)
		if err != nil {
			ginx.NewRender(c).Data(nil, errors.New("指标id错误,id:"+metricIdStr))
			return
		}
		metricIds = append(metricIds, metricId)
		metric := metricGroup.GetMetricById(metricId)
		if metric == nil {
			ginx.NewRender(c).Data(nil, errors.New("指标不存在,id:"+metricIdStr))
			return
		}

		metricTimeRange[metricId] = false

		metricKeys := make([]string, 0)
		if metric.MetricType == enum.MetricSimpleType {
			metricKeys = append(metricKeys, metric.MetricKey)
			metricTimeRange[metricId] = metricTimeRange[metricId] || metric.AllowTimeRange()
		} else {
			// 补充复合指标表达式中引用的指标id
			err = metric.SetComplexExpressQuoteMetricId()
			if err != nil {
				ginx.NewRender(c).Data(nil, err)
				return
			}
			for _, id := range metric.ComplexExpressQuoteMetricIds {
				quoteMetric := metricGroup.GetMetricById(id)
				if quoteMetric == nil {
					ginx.NewRender(c).Data(nil, errors.New("指标不存在,id:"+metricIdStr))
					return
				}
				// 只要复合指标中引用的指标存在允许时间范围即该指标允许配置时间范围条件
				if !metricTimeRange[metricId] {
					metricTimeRange[metricId] = metricTimeRange[metricId] || quoteMetric.AllowTimeRange()
				}
				metricKeys = append(metricKeys, quoteMetric.MetricKey)
			}
		}

		// 记录下metric_key 都被哪些指标使用（因为存在多个简单指标都用一个key 和 复合指标引用）
		for _, mk := range metricKeys {
			if _, exist := metricKeyMetricsMap[mk]; !exist {
				metricKeyMetricsMap[mk] = make([]*models.MetricRegistry, 0)
			}
			metricKeyMetricsMap[mk] = append(metricKeyMetricsMap[mk], metric)
		}

		// 合并到一起 然后一起查询，得到所有metric_key对应的label
		distinctMetricKeys = append(distinctMetricKeys, metricKeys...)
	}

	metricTimes := make([]map[string]any, 0)
	for metricId, allow := range metricTimeRange {
		metricTimes = append(metricTimes, map[string]any{"metric_id": metricId, "time_range": allow})
	}
	res["metric_time"] = metricTimes

	targetId := ginx.QueryStr(c, "target_id", "")
	metricKeyLabelMap, err := rt.ObservDataServerClient.GetReportedLabel(targetId, strings.Join(util.Distinct(distinctMetricKeys), ","))
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if len(metricKeyLabelMap) == 0 {
		ginx.NewRender(c).Data(res, nil)
		return
	}

	// label_key对应关联指标别名map
	labelKeyMetricMap := make(map[string][]*models.MetricRegistry)
	for mk, labels := range metricKeyLabelMap {
		for _, label := range labels {
			if _, exist := labelKeyMetricMap[label]; !exist {
				labelKeyMetricMap[label] = make([]*models.MetricRegistry, 0)
			}
			labelKeyMetricMap[label] = append(labelKeyMetricMap[label], metricKeyMetricsMap[mk]...)
		}
	}

	// 过滤掉没注册的label key 获取注册的label key和指标的关系
	res["filter_label"] = genLabelContainMetricAliasDesc(labelKeyMetricMap, metricGroup, metricKeyLabelMap, metricIds)
	ginx.NewRender(c).Data(res, nil)
	logger.Infof("metric-alert-config-info, GetReportedLabel genLabelContainMetricAliasDesc cos :%dms", time.Now().UnixMilli()-start)
	return
}

func (rt *Router) getAlertRuleOptions(c *gin.Context) {
	options := make(map[string]interface{})
	options["labelOperator"] = rule.FilterConditionOperatorOptions
	// 获取指标组分类
	metricGroupCategoryJson := rt.ApolloProperties.MetricRegistryConfig.ConditionMetricGroupCategory
	var categoryOptions []map[string]interface{}
	err := json.Unmarshal([]byte(metricGroupCategoryJson), &categoryOptions)
	if err != nil {
		logger.Errorf("category json unmarshal err:%v", err)
	}
	options["metricGroupCategoryOptions"] = categoryOptions

	// 触发条件
	options["operatorEnum"] = rule.PromOperatorEnumList

	// 获取 单位
	unitJson := rt.ApolloProperties.MetricRegistryConfig.MetricUnit
	var categories []enum.UnitCategory
	if err := json.Unmarshal([]byte(unitJson), &categories); err != nil {
		logger.Errorf("unit json unmarshal err: %v", err)
		return
	}
	var allUnits []enum.Unit
	for _, category := range categories {
		allUnits = append(allUnits, category.Units...)
	}

	options["unitOptions"] = allUnits

	targetMetricGroupCategoryOptions := make([]map[string]string, 0)
	targetMetricGroupCategoryOptions = append(targetMetricGroupCategoryOptions, map[string]string{
		"code": enum.MetricGroupCategoryCustom.Code(),
		"name": enum.MetricGroupCategoryCustom.Description(),
	})
	targetMetricGroupCategoryOptions = append(targetMetricGroupCategoryOptions, map[string]string{
		"code": enum.MetricGroupCategoryApm.Code(),
		"name": enum.MetricGroupCategoryApm.Description(),
	})
	options["targetMetricGroupCategoryOptions"] = targetMetricGroupCategoryOptions

	frontMetricGroupCategoryOptions := make([]map[string]string, 0)
	frontMetricGroupCategoryOptions = append(frontMetricGroupCategoryOptions, map[string]string{
		"code": enum.MetricGroupCategoryCustom.Code(),
		"name": enum.MetricGroupCategoryCustom.Description(),
	})
	frontMetricGroupCategoryOptions = append(frontMetricGroupCategoryOptions, map[string]string{
		"code": enum.MetricGroupCategoryFront.Code(),
		"name": enum.MetricGroupCategoryFront.Description(),
	})
	options["frontMetricGroupCategoryOptions"] = frontMetricGroupCategoryOptions

	ginx.NewRender(c).Data(options, nil)
}

func (rt *Router) genAlertQl(c *gin.Context) {
	var req *models.MetricAlertRuleBuilder
	ginx.BindJSON(c, &req)

	if err := req.Verify(); err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	observeReq := req.BuildMetricAlertRuleRequest()
	resp, err := rt.ObservDataServerClient.GenMetricGroupAlertRuleQl(observeReq)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Data(resp.WholeAlertQl, nil)
}

func genMetricGroupDto(metricGroup *models.MetricGroup) (*MetricGroupDto, error) {
	metricGroupDto := &MetricGroupDto{
		MetricGroupId:       metricGroup.ID,
		MetricGroupKey:      metricGroup.MetricGroupKey,
		MetricGroupAlias:    metricGroup.MetricGroupAlias,
		MetricGroupCategory: metricGroup.MetricGroupCategory,
		Source:              metricGroup.Source,
		TargetId:            metricGroup.TargetID,
	}

	var metricRegistryDto []*MetricRegistryDto
	for _, metric := range metricGroup.Metrics {
		metricRegistryDto = append(metricRegistryDto, genMetricRegistryDto(metric))
	}

	metricGroupDto.Metrics = metricRegistryDto

	var metricLabelDto []*MetricLabelDto
	for _, label := range metricGroup.Labels {
		metricLabelDto = append(metricLabelDto, gentMetricLabelDto(label))
	}
	metricGroupDto.Labels = metricLabelDto

	metricGroupDto.genDesc()

	return metricGroupDto, nil
}

func (mgd *MetricGroupDto) verify() error {
	if mgd.MetricGroupKey == "" {
		return errors.New("metricsGroupKey is empty")
	}
	if mgd.MetricGroupAlias == "" {
		return errors.New("metricsGroupAlias is empty")
	}
	if mgd.Metrics == nil || len(mgd.Metrics) == 0 {
		return errors.New("metrics is empty")
	}
	if mgd.Source != enum.SourceSystemType && mgd.Source != enum.SourceCustomType {
		return errors.New("invalid source")
	}

	if mgd.Source == enum.SourceCustomType && mgd.TargetId == "" {
		return errors.New("invalid targetId")
	}

	if mgd.Labels == nil || len(mgd.Labels) == 0 {
		return errors.New("labels is empty")
	}
	return nil
}

func (mgd *MetricGroupDto) genDesc() {
	mgd.MetricGroupKeyDesc = fmt.Sprintf("%s(%s)", mgd.MetricGroupAlias, mgd.MetricGroupKey)
	if len(mgd.Metrics) > 0 {
		var mgdMetricsAlias []string
		for _, metric := range mgd.Metrics {
			mgdMetricsAlias = append(mgdMetricsAlias, metric.MetricAlias)
		}
		mgd.MetricRegistryDesc = strings.Join(mgdMetricsAlias, ",")
	}
	if len(mgd.Labels) > 0 {
		var mgdLabelsAlias []string
		for _, label := range mgd.Labels {
			mgdLabelsAlias = append(mgdLabelsAlias, label.LabelAlias)
		}
		mgd.MetricLabelDesc = strings.Join(mgdLabelsAlias, ",")
	}
}

func (rt *Router) redisCacheSet(key string, value interface{}, expiration time.Duration) {
	valueToJson, err := json.Marshal(value)
	if err != nil {
		logger.Warning("marshal redis cache value to json error:", err)
		return
	}
	rt.Redis.Set(context.Background(), key, valueToJson, expiration)
}

func (rt *Router) redisCacheGet(key string, value interface{}) error {
	cacheStr, err := rt.Redis.Get(context.Background(), key).Result()
	if err != nil {
		return err
	}

	if cacheStr == "" {
		return errors.New("redis cache value is empty")
	}

	err = json.Unmarshal([]byte(cacheStr), value)
	if err != nil {
		return err
	}
	return nil
}

func genMetricRegistryDto(metric *models.MetricRegistry) *MetricRegistryDto {
	dto := &MetricRegistryDto{}
	dto.ID = metric.ID
	dto.MetricGroupID = metric.MetricGroupID
	dto.MetricKey = metric.MetricKey
	dto.MetricType = metric.MetricType
	dto.MetricAlias = metric.MetricAlias
	dto.Unit = metric.Unit
	dto.DataType = metric.DataType
	dto.QuantileValue = metric.QuantileValue
	dto.GroupType = metric.GroupType
	dto.SubQueryMetrics = metric.SubQueryMetricsList
	dto.Source = metric.Source
	dto.ComputeType = metric.ComputeType
	dto.CompositeMetricExpression = metric.CompositeMetricExpressionDesc
	dto.Display = metric.Display
	dto.CreateAt = metric.CreateAt
	dto.CreateBy = metric.CreateBy
	dto.UpdateAt = metric.UpdateAt
	dto.UpdateBy = metric.UpdateBy
	return dto
}
func gentMetricLabelDto(label *models.MetricLabel) *MetricLabelDto {
	dto := &MetricLabelDto{}
	dto.ID = label.ID
	dto.Source = label.Source
	dto.MetricGroupID = label.MetricGroupID
	dto.LabelKey = label.LabelKey
	dto.LabelAlias = label.LabelAlias
	dto.CreateBy = label.CreateBy
	dto.CreateAt = label.CreateAt
	dto.UpdateAt = label.UpdateAt
	dto.UpdateBy = label.UpdateBy
	return dto
}

func genLabelContainMetricAliasDesc(labelKeyMetricMap map[string][]*models.MetricRegistry, metricGroup *models.MetricGroup,
	metricKeyLabelMap map[string][]string, metricIds []int64) []map[string]any {
	res := make([]map[string]any, 0)
	for labelKey, metricList := range labelKeyMetricMap {
		labelAlias := ""
		if alias, ok := DefaultFilterLabel[labelKey]; ok {
			labelAlias = alias
		} else {
			registryLabel := metricGroup.GetLabelByLabelKey(labelKey)
			if registryLabel != nil {
				labelAlias = registryLabel.LabelAlias
			}
		}

		metricAliasList := util.SliceMap(metricList, func(metric *models.MetricRegistry) string {
			return metric.MetricAlias
		})

		// 屏蔽的label
		if labelAlias == "" {
			continue
		}

		metricAliasList = util.Distinct(metricAliasList)
		desc := fmt.Sprintf("%s(%s)", labelAlias, strings.Join(metricAliasList, ","))

		res = append(res, map[string]any{
			"label_key":   labelKey,
			"label_desc":  desc,
			"label_group": labelCanGroup(labelKey, metricKeyLabelMap, metricGroup, metricIds),
		})
	}
	return res
}

// labelCanGroup 计算当前label是否允许被聚合，有以下情况不允许被聚合:
// 1.所选简单指标存在不包含有该label时 2. 复合指标中引用的简单指标不包含有该label时
// metricIds: 请求所选指标ID
// metrics: 所选纬度包含的指标
func labelCanGroup(label string, metricKeyLabelMap map[string][]string,
	metricGroup *models.MetricGroup, metricIds []int64) bool {
	logger.Warningf("label canGroup label is:%s, metrics:%v, metricKeyLableMap:%s, metricGroupId:%d, metricIds:%s", label, metricKeyLabelMap, metricGroup.ID, metricIds)
	for _, metricId := range metricIds {
		metric := metricGroup.GetMetricById(metricId)
		if metric.MetricType == enum.MetricSimpleType {
			if !util.Contain(metricKeyLabelMap[metric.MetricKey], label) {
				return false
			}
		} else {
			// 当前指标为复合指标，则检查该复合指标中引用指标是否都包含有当前label
			for _, id := range metric.ComplexExpressQuoteMetricIds {
				quoteMetric := metricGroup.GetMetricById(id)
				if !util.Contain(metricKeyLabelMap[quoteMetric.MetricKey], label) {
					return false
				}
			}
		}
	}
	return true
}
