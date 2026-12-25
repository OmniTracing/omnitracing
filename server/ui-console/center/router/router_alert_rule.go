package router

import (
	"encoding/json"
	"errors"
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/center/rule"
	"gorm.io/gorm"

	"github.com/ccfos/nightingale/v6/pkg/es"
	"github.com/olivere/elastic"
	"github.com/toolkits/pkg/logger"

	"github.com/ccfos/nightingale/v6/models"

	"github.com/gin-gonic/gin"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/i18n"
	"github.com/toolkits/pkg/str"
)

type AlertRuleField struct {
	Field       string                     `json:"field"`
	Name        string                     `json:"name"`
	QueryFields []AlertRuleQueryFieldValue `json:"query_fields"`
}

type AlertRuleQueryFieldValue struct {
	Values string `json:"values"`
	Name   string `json:"name"`
}

// Return all, front-end search and paging
func (rt *Router) alertRuleGets(c *gin.Context) {
	busiGroupId := ginx.UrlParamInt64(c, "id")
	ars, err := models.AlertRuleGets(rt.Ctx, busiGroupId)
	if err == nil {
		cache := make(map[int64]*models.UserGroup)
		for i := 0; i < len(ars); i++ {
			ars[i].FillNotifyGroups(rt.Ctx, cache)
			ars[i].FillNotifyUsers(rt.Ctx)
			ars[i].FillSeverities()
		}
	}
	ginx.NewRender(c).Data(ars, err)
}

// 同步rule到es
func (rt *Router) syncAlertRulesToEs(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	rules, err := models.AlertRuleGetsByBGIds(rt.Ctx, gids)
	if err == nil {
		cache := make(map[int64]*models.UserGroup)
		for i := 0; i < len(rules); i++ {
			rules[i].FillNotifyGroups(rt.Ctx, cache)
			rules[i].FillNotifyUsers(rt.Ctx)
			rules[i].FillSeverities()
			rules[i].FillPromQLBuilder(rt.Ctx)
			rules[i].FillMetricAlertRuleBuilder()
		}
	}
	for _, rule := range rules {
		b, err := json.Marshal(rule)
		if err != nil {
			logger.Errorf("json.Marshal failed, err: %v", err)
			continue
		}
		logger.Infof("rule: %v", string(b))
		rt.Ctx.EsClient.Index().
			Index(rt.Ctx.ApolloProperties.AlertRuleEsIndex).
			Id(strconv.FormatInt(rule.Id, 10)).
			BodyJson(string(b)).
			Add()
	}
}

// 同步rule到es
func (rt *Router) genAlertRuelTargetId(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	rules, err := models.AlertRuleGetsByBGIds(rt.Ctx, gids)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	for _, rule := range rules {
		rule.FetchUpdateLabelFilterTargetId(rt.Ctx)
	}
}

// TODO 过渡后，删除
func (rt *Router) alertRuleGetsByGidsFromEs(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	for _, gid := range gids {
		rt.bgroCheck(c, gid)
	}
	lst, _, err := alertRuleGetsFromEs(c, rt.Ctx.EsClient, rt.Ctx.ApolloProperties.AlertRuleEsIndex, 0, 10000)
	ginx.NewRender(c).Data(lst, err)
}

func (rt *Router) alertRuleGetsByGidsFromEsPage(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	for _, gid := range gids {
		rt.bgroCheck(c, gid)
	}
	pageNo := ginx.QueryInt(c, "pageNo", 1)
	pageSize := ginx.QueryInt(c, "pageSize", 20)
	if pageNo < 1 {
		pageNo = 1
	}
	if pageSize < 1 || pageSize > 10000 {
		pageSize = 20
	}
	from := (pageNo - 1) * pageSize
	lst, total, err := alertRuleGetsFromEs(c, rt.Ctx.EsClient, rt.Ctx.ApolloProperties.AlertRuleEsIndex, from, pageSize)
	data := make(map[string]interface{})
	data["items"] = lst
	data["hasNextPage"] = int64(pageNo*pageSize) < total
	data["pageNo"] = pageNo
	data["pageSize"] = pageSize
	data["total"] = total
	ginx.NewRender(c).Data(data, err)
}

// 获取字段的可选项
func (rt *Router) getAlertRuleFieldValues(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	for _, gid := range gids {
		rt.bgroCheck(c, gid)
	}
	// 创建人
	createBySet := make(map[string]AlertRuleQueryFieldValue)
	// 更新人
	updateBySet := make(map[string]AlertRuleQueryFieldValue)
	// 告警接收人
	notifyUsersSet := make(map[string]AlertRuleQueryFieldValue)
	// tags
	tagsSet := make(map[string]AlertRuleQueryFieldValue)
	ars, _, err := alertRuleGetsFromEs(c, rt.Ctx.EsClient, rt.Ctx.ApolloProperties.AlertRuleEsIndex, 0, 10000)
	if err != nil {
		ginx.NewRender(c, http.StatusBadRequest).Message("数据查询失败")
		return
	}
	for i := 0; i < len(ars); i++ {
		// 创建人，添加到set中
		createBySet[ars[i].CreateBy] = AlertRuleQueryFieldValue{
			Values: ars[i].CreateBy,
			Name:   ars[i].CreateBy,
		}
		// 更新人，添加到set中
		updateBySet[ars[i].UpdateBy] = AlertRuleQueryFieldValue{
			Values: ars[i].UpdateBy,
			Name:   ars[i].UpdateBy,
		}
		// 告警接收人，添加到set中
		for _, notifyUser := range ars[i].NotifyUsersObj {
			userId := strconv.FormatInt(notifyUser.Id, 10)
			notifyUsersSet[userId] = AlertRuleQueryFieldValue{
				Values: userId,
				Name:   notifyUser.Username,
			}
		}
		// tags，添加到set中
		for _, tag := range ars[i].AppendTagsJSON {
			tagsSet[tag] = AlertRuleQueryFieldValue{
				Values: tag,
				Name:   tag,
			}
		}
	}
	var lst []AlertRuleField

	// 服务名 target_id
	// 从ES查询结果中提取target_id，重名去重
	targetIdSet := make(map[string]AlertRuleQueryFieldValue)
	for i := 0; i < len(ars); i++ {
		if ars[i].TargetId != "" {
			targetIdSet[ars[i].TargetId] = AlertRuleQueryFieldValue{
				Values: ars[i].TargetId,
				Name:   ars[i].TargetId,
			}
		}
	}
	var targetIdQueryFieldValues []AlertRuleQueryFieldValue
	for k, v := range targetIdSet {
		targetIdQueryFieldValues = append(targetIdQueryFieldValues, AlertRuleQueryFieldValue{
			Values: k,
			Name:   v.Name,
		})
	}

	// 状态
	lst = append(lst, AlertRuleField{
		Field: "statusList",
		Name:  "状态",
		QueryFields: []AlertRuleQueryFieldValue{
			{
				Values: "0",
				Name:   "启用",
			},
			{
				Values: "1",
				Name:   "禁用",
			},
		},
	})

	// 告警等级
	lst = append(lst, AlertRuleField{
		Field: "severityList",
		Name:  "告警等级",
		QueryFields: []AlertRuleQueryFieldValue{
			// critical
			{
				Values: "1",
				Name:   "P0",
			},
			// warning
			{
				Values: "2",
				Name:   "P1",
			},
			// info
			{
				Values: "3",
				Name:   "P2",
			},
		},
	})
	// 监控项
	categoryList, _ := models.ListAllMetricCategory(rt.Ctx)
	if len(categoryList) > 0 {
		var categoryQueryFileValues []AlertRuleQueryFieldValue
		for _, category := range categoryList {
			categoryQueryFileValues = append(categoryQueryFileValues, AlertRuleQueryFieldValue{
				Values: category.Category,
				Name:   category.Name,
			},
			)
		}
		lst = append(lst, AlertRuleField{
			Field:       "categoryList",
			Name:        "监控项",
			QueryFields: categoryQueryFileValues,
		})
	}

	// 告警接收人
	var notifyUsersQueryFileValues []AlertRuleQueryFieldValue
	if len(notifyUsersSet) > 0 {
		for k, v := range notifyUsersSet {
			notifyUsersQueryFileValues = append(notifyUsersQueryFileValues, AlertRuleQueryFieldValue{
				Values: k,
				Name:   v.Name,
			},
			)
		}
		lst = append(lst, AlertRuleField{
			Field:       "notifyUserList",
			Name:        "告警接收人",
			QueryFields: notifyUsersQueryFileValues,
		})
	}

	if len(tagsSet) > 0 {
		// 标签
		var tagQueryFileValues []AlertRuleQueryFieldValue
		for k, v := range tagsSet {
			tagQueryFileValues = append(tagQueryFileValues, AlertRuleQueryFieldValue{
				Values: k,
				Name:   v.Name,
			},
			)
		}
		lst = append(lst, AlertRuleField{
			Field:       "appendTagList",
			Name:        "标签",
			QueryFields: tagQueryFileValues,
		})
	}

	// 创建人
	if len(createBySet) > 0 {
		var createByQueryFileValues []AlertRuleQueryFieldValue
		for k, v := range createBySet {
			createByQueryFileValues = append(createByQueryFileValues, AlertRuleQueryFieldValue{
				Values: k,
				Name:   v.Name,
			},
			)
		}
		lst = append(lst, AlertRuleField{
			Field:       "createByList",
			Name:        "创建人",
			QueryFields: createByQueryFileValues,
		})
	}

	// 更新人
	if len(updateBySet) > 0 {
		var updateByQueryFileValues []AlertRuleQueryFieldValue
		for k, v := range updateBySet {
			updateByQueryFileValues = append(updateByQueryFileValues, AlertRuleQueryFieldValue{
				Values: k,
				Name:   v.Name,
			},
			)
		}
		lst = append(lst, AlertRuleField{
			Field:       "updateByList",
			Name:        "更新人",
			QueryFields: updateByQueryFileValues,
		})
	}
	lst = append(lst, AlertRuleField{
		Field: "ruleTypeList",
		Name:  "规则类型",
		QueryFields: []AlertRuleQueryFieldValue{
			{
				Values: models.PROMQL_CUSTOM,
				Name:   "自定义告警",
			},
			{
				Values: models.PROMQL_TEMPLATE,
				Name:   "告警模板",
			},
			{
				Values: models.PROMQL_METRIC_GROUP,
				Name:   "指标组告警",
			},
		},
	})

	// 服务名
	lst = append(lst, AlertRuleField{
		Field:       "targetIdList",
		Name:        "服务名",
		QueryFields: targetIdQueryFieldValues,
	})
	ginx.NewRender(c).Data(lst, err)
}

func (rt *Router) alertRuleGetsByGids(c *gin.Context) {
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		ginx.NewRender(c, http.StatusBadRequest).Message("arg(gids) is empty")
		return
	}
	for _, gid := range gids {
		rt.bgroCheck(c, gid)
	}

	ars, err := models.AlertRuleGetsByBGIds(rt.Ctx, gids)
	if err == nil {
		cache := make(map[int64]*models.UserGroup)
		for i := 0; i < len(ars); i++ {
			ars[i].FillNotifyGroups(rt.Ctx, cache)
			ars[i].FillNotifyUsers(rt.Ctx)
			ars[i].FillSeverities()
		}
	}
	ginx.NewRender(c).Data(ars, err)
}

func (rt *Router) alertRulesGetByService(c *gin.Context) {
	prods := []string{}
	prodStr := ginx.QueryStr(c, "prods", "")
	if prodStr != "" {
		prods = strings.Split(ginx.QueryStr(c, "prods", ""), ",")
	}

	ids := []int{}
	idStr := ginx.QueryStr(c, "ids", "")
	if idStr != "" {
		for _, s := range strings.Split(idStr, ",") {
			id, _ := strconv.Atoi(s)
			ids = append(ids, id)
		}
	}

	note := ginx.QueryStr(c, "note", "")
	query := ginx.QueryStr(c, "query", "")
	algorithm := ginx.QueryStr(c, "algorithm", "")
	cluster := ginx.QueryStr(c, "cluster", "")
	cate := ginx.QueryStr(c, "cate", "$all")
	cates := []string{}
	if cate != "$all" {
		cates = strings.Split(cate, ",")
	}

	disabled := ginx.QueryInt(c, "disabled", -1)
	groupId := ginx.QueryInt(c, "groupId", -1)
	ars, err := models.AlertRulesGetsBy(rt.Ctx, prods, query, algorithm, cluster, cates, disabled, groupId, ids, note)
	if err == nil {
		cache := make(map[int64]*models.UserGroup)
		for i := 0; i < len(ars); i++ {
			ars[i].FillNotifyGroups(rt.Ctx, cache)
			ars[i].FillNotifyUsers(rt.Ctx)
		}
	}
	ginx.NewRender(c).Data(ars, err)
}

// single or import
func (rt *Router) alertRuleAddByFE(c *gin.Context) {
	username := c.MustGet("username").(string)

	var lst []models.AlertRule
	ginx.BindJSON(c, &lst)

	count := len(lst)
	if count == 0 {
		ginx.Bomb(http.StatusBadRequest, "input json is empty")
	}

	projectId := ginx.UrlParamInt64(c, "id")
	_, reterr := rt.alertRuleAdd(lst, username, projectId, c.GetHeader("X-Language"))

	ginx.NewRender(c).Data(reterr, nil)
}

func (rt *Router) alertRuleAddByImport(c *gin.Context) {
	username := c.MustGet("username").(string)

	var lst []models.AlertRule
	ginx.BindJSON(c, &lst)

	count := len(lst)
	if count == 0 {
		ginx.Bomb(http.StatusBadRequest, "input json is empty")
	}

	bgid := ginx.UrlParamInt64(c, "id")
	_, reterr := rt.alertRuleAdd(lst, username, bgid, c.GetHeader("X-Language"))

	ginx.NewRender(c).Data(reterr, nil)
}

func (rt *Router) alertRuleAddByService(c *gin.Context) {
	var f models.AlertRule
	ginx.BindJSON(c, &f)

	logger.Infof("alertRuleAddByService:%+v ", c)
	lst := make([]models.AlertRule, 1)
	lst[0] = f
	username := c.GetString("user")
	if username == "" {
		username = "default"
	}
	retsucc, _ := rt.alertRuleAdd(lst, username, -1, "zh")
	ginx.NewRender(c).Data(retsucc, nil)
}

func (rt *Router) alertRuleAddByOpenAPIService(c *gin.Context) {
	var f models.AlertRule
	ginx.BindJSON(c, &f)

	logger.Infof("alertRuleAddByService:%+v ", c)
	lst := make([]models.AlertRule, 1)
	lst[0] = f
	username := c.GetString("user")
	if username == "" {
		username = "default"
	}
	retsucc, errMap := rt.alertRuleAdd(lst, username, -1, "zh")
	var err interface{}
	if errMap["error"] == "" {
		err = nil
	} else {
		err = errMap["error"]
	}
	ginx.NewRender(c).Data(retsucc, err)
}

// 批量新增
func (rt *Router) alertRulesAddByService(c *gin.Context) {
	var lst []models.AlertRule
	ginx.BindJSON(c, &lst)

	logger.Infof("alertRuleAddByService:%+v ", c)
	count := len(lst)
	if count == 0 {
		ginx.Bomb(http.StatusBadRequest, "input json is empty")
	}
	username := c.GetString("user")
	if username == "" {
		username = "default"
	}
	retsucc, _ := rt.alertRuleAdd(lst, username, -1, "zh")
	ginx.NewRender(c).Data(retsucc, nil)
}

func (rt *Router) alertRuleAddForService(lst []models.AlertRule, username string) map[string]string {
	count := len(lst)
	// alert rule name -> error string
	reterr := make(map[string]string)
	for i := 0; i < count; i++ {
		lst[i].Id = 0
		if username != "" {
			lst[i].CreateBy = username
			lst[i].UpdateBy = username
		}

		if err := lst[i].FE2DB(rt.Ctx); err != nil {
			reterr[lst[i].Name] = err.Error()
			continue
		}

		if err := lst[i].Add(rt.Ctx); err != nil {
			reterr[lst[i].Name] = err.Error()
		} else {
			reterr[lst[i].Name] = ""
		}
	}
	return reterr
}

func (rt *Router) alertRuleAdd(lst []models.AlertRule, username string, bgid int64, lang string) (map[string]string, map[string]string) {
	count := len(lst)
	// alert rule name -> error string
	reterr := make(map[string]string)
	retsucc := make(map[string]string)
	var ruleIds []string
	var ruleNames []string
	for i := 0; i < count; i++ {
		rule := lst[i]

		ruleJson, _ := json.Marshal(rule)
		logger.Infof("before fe2db rule:%+v", string(ruleJson))

		rule.Id = 0
		if bgid >= 0 && rule.GroupId <= 0 {
			rule.GroupId = bgid
		}

		if username != "" {
			rule.CreateBy = username
			rule.UpdateBy = username
		}
		// 默认数据源
		datasourceIds := rule.DatasourceIds
		if len(datasourceIds) == 0 {
			var ids []int64
			ids = append(ids, rt.ApolloProperties.DefaultDatasourceId)
			b, err := json.Marshal(ids)
			if err != nil {
				break
			}
			rule.DatasourceIds = string(b)
		}
		// 给个默认值
		duration := rule.RecoverDuration
		if duration <= 0 {
			rule.RecoverDuration = 60
		}
		// 重复通知间隔，0，代表不重复通知，1表示1分钟一次. TODO 通知频率 (每分钟；n分钟;n次方分钟; 只连续 n 次)  ; 恢复不通知开关
		notifyRepeatStep := rule.NotifyRepeatStep
		if notifyRepeatStep <= 0 {
			rule.NotifyRepeatStep = 1
		}
		if err := rule.FE2DB(rt.Ctx); err != nil {
			reterr["error"] = i18n.Sprintf(lang, err.Error())
			break
		}

		ruleJson, _ = json.Marshal(rule)
		logger.Infof("after fe2db rule:%+v", string(ruleJson))

		err := models.WithTransaction(rt.Ctx, func(tx *gorm.DB) error {
			txContext := rt.Ctx.GetTxContext(tx)

			if err := rule.Add(txContext); err != nil {
				return err
			} else {
				ruleId := strconv.FormatInt(rule.Id, 10)
				ruleIds = append(ruleIds, ruleId)
				ruleNames = append(ruleNames, rule.Name)
			}
			// 添加告警规则和dashboard的联系
			if rule.Id != 0 && rule.RuleType == models.PROMQL_METRIC_GROUP &&
				rule.MetricAlertRuleBuilder != nil && rule.MetricAlertRuleBuilder.RelateDashboard != nil {
				relate := &models.AlertRuleRelateDashboard{
					AlertRuleId:   rule.Id,
					DashboardType: models.DashBoardType(rule.MetricAlertRuleBuilder.RelateDashboard.DashboardType),
					RelateId:      rule.MetricAlertRuleBuilder.RelateDashboard.RelateId,
				}
				if err := relate.Insert(txContext); err != nil {
					return errors.New(fmt.Sprintf("告警规则关联看板失败，error:%v", err))
				}
			}
			return nil
		})
		if err != nil {
			reterr["error"] = i18n.Sprintf(lang, err.Error())
			retsucc["error"] = i18n.Sprintf(lang, err.Error())
			return reterr, retsucc
		}

		retsucc["id"] = strings.Join(ruleIds, ",")
		retsucc["name"] = strings.Join(ruleNames, ",")
	}
	return retsucc, reterr
}

func (rt *Router) alertRuleDel(c *gin.Context) {
	var f idsForm
	ginx.BindJSON(c, &f)
	f.Verify()

	// param(busiGroupId) for protect
	ginx.NewRender(c).Message(models.AlertRuleDels(rt.Ctx, f.Ids, ginx.UrlParamInt64(c, "id")))
}

func (rt *Router) alertRuleDelByService(c *gin.Context) {
	logger.Infof("alertRuleDelByService:%+v ", c)

	arid := ginx.UrlParamInt64(c, "arid")
	ids := make([]int64, 1)
	ids[0] = arid
	ginx.NewRender(c).Message(models.AlertRuleDels(rt.Ctx, ids))
}

func (rt *Router) alertRulePutByFE(c *gin.Context) {
	var f models.AlertRule
	ginx.BindJSON(c, &f)

	arid := ginx.UrlParamInt64(c, "arid")
	ar, err := models.AlertRuleGetById(rt.Ctx, arid)
	ginx.Dangerous(err)

	if ar == nil {
		ginx.NewRender(c, http.StatusNotFound).Message("No such AlertRule")
		return
	}

	rt.bgrwCheck(c, ar.GroupId)

	f.UpdateBy = c.MustGet("username").(string)
	ginx.NewRender(c).Message(ar.Update(rt.Ctx, f))
}

func (rt *Router) alertRulePutByService(c *gin.Context) {
	logger.Infof("alertRulePutByService:%+v ", c)

	var f models.AlertRule
	ginx.BindJSON(c, &f)

	arid := ginx.UrlParamInt64(c, "arid")
	ar, err := models.AlertRuleGetById(rt.Ctx, arid)
	ginx.Dangerous(err)

	if ar == nil {
		ginx.NewRender(c, http.StatusNotFound).Message("No such AlertRule")
		return
	}

	username := c.GetString("user")
	if username == "" {
		username = "default"
	}
	f.UpdateBy = username
	ginx.NewRender(c).Message(ar.Update(rt.Ctx, f))
}

type alertRuleFieldForm struct {
	Ids    []int64                `json:"ids"`
	Fields map[string]interface{} `json:"fields"`
	Action string                 `json:"action"`
}

// update one field: cluster note severity disabled prom_eval_interval prom_for_duration notify_channels notify_groups notify_recovered notify_repeat_step callbacks runbook_url append_tags
func (rt *Router) alertRulePutFields(c *gin.Context) {
	var f alertRuleFieldForm
	ginx.BindJSON(c, &f)

	if len(f.Fields) == 0 {
		ginx.Bomb(http.StatusBadRequest, "fields empty")
	}

	f.Fields["update_by"] = c.MustGet("username").(string)
	f.Fields["update_at"] = time.Now().Unix()

	for i := 0; i < len(f.Ids); i++ {
		ar, err := models.AlertRuleGetById(rt.Ctx, f.Ids[i])
		ginx.Dangerous(err)

		if ar == nil {
			continue
		}

		if f.Action == "callback_add" {
			// 增加一个 callback 地址
			if callbacks, has := f.Fields["callbacks"]; has {
				callback := callbacks.(string)
				if !strings.Contains(ar.Callbacks, callback) {
					ginx.Dangerous(ar.UpdateFieldsMap(rt.Ctx, map[string]interface{}{"callbacks": ar.Callbacks + " " + callback}))
					continue
				}
			}
		}

		if f.Action == "callback_del" {
			// 删除一个 callback 地址
			if callbacks, has := f.Fields["callbacks"]; has {
				callback := callbacks.(string)
				ginx.Dangerous(ar.UpdateFieldsMap(rt.Ctx, map[string]interface{}{"callbacks": strings.ReplaceAll(ar.Callbacks, callback, "")}))
				continue
			}
		}

		for k, v := range f.Fields {
			ginx.Dangerous(ar.UpdateColumn(rt.Ctx, k, v))
		}
	}

	ginx.NewRender(c).Message(nil)
}

func (rt *Router) alertRuleGet(c *gin.Context) {
	arid := ginx.UrlParamInt64(c, "arid")

	ar, err := models.AlertRuleGetById(rt.Ctx, arid)
	ginx.Dangerous(err)

	if ar == nil {
		ginx.NewRender(c, http.StatusNotFound).Message("No such AlertRule")
		return
	}

	err = ar.FillNotifyGroups(rt.Ctx, make(map[int64]*models.UserGroup))
	err = ar.FillNotifyUsers(rt.Ctx)

	ginx.Dangerous(err)

	ginx.NewRender(c).Data(ar, err)
}

// pre validation before save rule
func (rt *Router) alertRuleValidation(c *gin.Context) {
	var f models.AlertRule //new
	ginx.BindJSON(c, &f)

	if len(f.NotifyChannelsJSON) > 0 && len(f.NotifyGroupsJSON) > 0 { //Validation NotifyChannels
		ngids := make([]int64, 0, len(f.NotifyChannelsJSON))
		for i := range f.NotifyGroupsJSON {
			id, _ := strconv.ParseInt(f.NotifyGroupsJSON[i], 10, 64)
			ngids = append(ngids, id)
		}
		userGroups := rt.UserGroupCache.GetByUserGroupIds(ngids)
		uids := make([]int64, 0)
		for i := range userGroups {
			uids = append(uids, userGroups[i].UserIds...)
		}
		users := rt.UserCache.GetByUserIds(uids)
		//If any users have a certain notify channel's token, it will be okay. Otherwise, this notify channel is absent of tokens.
		ancs := make([]string, 0, len(f.NotifyChannelsJSON)) //absent Notify Channels
		for i := range f.NotifyChannelsJSON {
			flag := true
			//ignore non-default channels
			switch f.NotifyChannelsJSON[i] {
			case models.Dingtalk, models.Wecom, models.Feishu, models.Mm,
				models.Telegram, models.Email, models.FeishuCard:
				// do nothing
			default:
				continue
			}
			//default channels
			for ui := range users {
				if _, b := users[ui].ExtractToken(f.NotifyChannelsJSON[i]); b {
					flag = false
					break
				}
			}
			if flag {
				ancs = append(ancs, f.NotifyChannelsJSON[i])
			}
		}

		if len(ancs) > 0 {
			ginx.NewRender(c).Message("All users are missing notify channel configurations. Please check for missing tokens (each channel should be configured with at least one user). %s", ancs)
			return
		}

	}

	ginx.NewRender(c).Message("")
}

// 生成一个split方法，如果是空字符，返回空数组
func split(s, sep string) []string {
	if len(s) == 0 {
		return []string{}
	}
	return strings.Split(s, sep)
}

// 数组转成interface{}
func intArrToSlice(arr []int64) []interface{} {
	if len(arr) == 0 {
		return nil
	}
	values := make([]interface{}, len(arr))
	for i, v := range arr {
		values[i] = v
	}
	return values
}

func strArrToSlice(arr []string) []interface{} {
	if len(arr) == 0 {
		return nil
	}
	values := make([]interface{}, len(arr))
	for i, v := range arr {
		values[i] = v
	}
	return values
}

func alertRuleGetsFromEs(c *gin.Context, esClient es.Client, esIndex string, from, size int) ([]models.AlertRule, int64, error) {
	var lst []models.AlertRule
	gids := str.IdsInt64(ginx.QueryStr(c, "gids"), ",")
	if len(gids) == 0 {
		return lst, 0, nil
	}
	// 处理请求参数
	ruleTypeList := split(ginx.QueryStr(c, "ruleTypeList", ""), ",")
	severityList := str.IdsInt64(ginx.QueryStr(c, "severityList", ""))
	statusList := str.IdsInt64(ginx.QueryStr(c, "statusList", ""))
	createByList := split(ginx.QueryStr(c, "createByList", ""), ",")
	updateByList := split(ginx.QueryStr(c, "updateByList", ""), ",")
	notifyUserList := split(ginx.QueryStr(c, "notifyUserList", ""), ",")
	appendTagList := split(ginx.QueryStr(c, "appendTagList", ""), ",")
	categoryList := split(ginx.QueryStr(c, "categoryList", ""), ",")
	targetIdList := split(ginx.QueryStr(c, "targetIdList", ""), ",")
	name := ginx.QueryStr(c, "name", "")
	// 构建ES 查询条件
	boolQuery := elastic.NewBoolQuery()
	var queries []elastic.Query

	// 组必传
	queries = append(queries, elastic.NewTermsQuery("group_id", intArrToSlice(gids)...))

	if len(ruleTypeList) != 0 {
		shouldQueries := make([]elastic.Query, 0, len(ruleTypeList))
		for _, ruleType := range ruleTypeList {
			shouldQueries = append(shouldQueries, elastic.NewTermQuery("rule_type", ruleType))
		}
		queries = append(queries, elastic.NewBoolQuery().Should(shouldQueries...).MinimumNumberShouldMatch(1))
	}

	if len(ruleTypeList) == 1 {
		source := ruleTypeList[0]
		if models.PROMQL_CUSTOM == source {
			// 因为有 null数据的情况，所以这里要单独处理，不匹配PROMQL_TEMPLATE
			queries = append(queries, elastic.NewBoolQuery().MustNot(elastic.NewTermQuery("rule_type", models.PROMQL_TEMPLATE), elastic.NewTermQuery("rule_type", models.PROMQL_METRIC_GROUP)))
		} else if models.PROMQL_TEMPLATE == source {
			queries = append(queries, elastic.NewTermQuery("rule_type", models.PROMQL_TEMPLATE))
		} else if models.PROMQL_METRIC_GROUP == source {
			queries = append(queries, elastic.NewTermQuery("rule_type", models.PROMQL_METRIC_GROUP))
		}
	}
	// 其他查询条件
	if len(severityList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("severities", intArrToSlice(severityList)...))
	}
	if len(statusList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("disabled", intArrToSlice(statusList)...))
	}
	if len(createByList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("create_by", strArrToSlice(createByList)...))
	}
	if len(updateByList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("update_by", strArrToSlice(updateByList)...))
	}
	if len(notifyUserList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("notify_users", strArrToSlice(notifyUserList)...))
	}
	if len(appendTagList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("append_tags", strArrToSlice(appendTagList)...))
	}
	if len(categoryList) > 0 {
		nestedQuery := elastic.NewNestedQuery("prom_ql_builder",
			elastic.NewTermsQuery("prom_ql_builder.category", strArrToSlice(categoryList)...),
		)
		queries = append(queries, nestedQuery)
	}
	if len(targetIdList) > 0 {
		queries = append(queries, elastic.NewTermsQuery("target_id", strArrToSlice(targetIdList)...))
	}
	if len(name) > 0 {
		queries = append(queries, elastic.NewMatchQuery("name", name))
	}

	// 查询ES
	boolQuery = boolQuery.Must(queries...)
	// 获取查询的 JSON 源数据
	source, _ := boolQuery.Source()
	// 格式化输出查询语句
	prettyJSON, _ := json.MarshalIndent(source, "", "  ")
	logger.Infof("es query: %+v", string(prettyJSON))
	searchService := esClient.
		Search(esIndex).
		From(from).
		Size(size).
		Query(boolQuery)

	// 当传入 name 进行模糊搜索时，查询结果会先按 _score 从高到低排序
	if len(name) > 0 {
		searchService = searchService.Sort("_score", false)
	}
	searchResult, err := searchService.
		Sort("disabled", true).
		Sort("create_at", false).
		Do(c)
	if err != nil {
		logger.Infof("query prettyJSON: %+v", prettyJSON)
		return lst, 0, err
	}
	// ES返回结果
	hits := searchResult.Hits.Hits
	total := searchResult.Hits.TotalHits
	if len(hits) == 0 {
		return lst, total, nil
	}
	for _, hit := range hits {
		source := hit.Source
		var tToD models.AlertRule
		if err := json.Unmarshal(*source, &tToD); err != nil {
			logger.Infof("unmarshal failed: %v", err)
			continue
		}
		lst = append(lst, tToD)
	}
	// 获取描述
	for i := range lst {
		conditionsDesc := make([]string, 0)
		if lst[i].PromQLBuilderJson != nil && len(lst[i].PromQLBuilderJson.MetricSelects) > 0 {
			for _, metricSelect := range lst[i].PromQLBuilderJson.MetricSelects {
				conditionsDesc = append(conditionsDesc, metricSelect.Desc)
			}
		}
		if lst[i].RuleType == models.PROMQL_METRIC_GROUP {
			if lst[i].MetricAlertRuleBuilder != nil {
				for _, condition := range lst[i].MetricAlertRuleBuilder.MetricAlertRuleConditions {
					conditionsDesc = append(conditionsDesc, condition.Desc)
				}
			}
		}
		if lst[i].LogAlertRuleJson != "" {
			var logAlertRuleBuilder models.LogAlertRuleCondition
			if err := json.Unmarshal([]byte(lst[i].LogAlertRuleJson), &logAlertRuleBuilder); err != nil {
				logger.Infof("unmarshal LogAlertRuleJson failed: %v", err)
			} else {
				// 从日志告警规则条件生成描述
				for _, condition := range logAlertRuleBuilder.Conditions {
					desc := generateLogFieldConditionDesc(condition)
					conditionsDesc = append(conditionsDesc, desc)
				}

				thresholdDesc := fmt.Sprintf(" %d 分钟内连续 %d %s %d 条", logAlertRuleBuilder.WindowMinutes,
					logAlertRuleBuilder.Freq, logAlertRuleBuilder.Comparator, logAlertRuleBuilder.Threshold)
				conditionsDesc = append(conditionsDesc, thresholdDesc)
			}
		}

		lst[i].AlertConditionDesc = conditionsDesc
	}
	return lst, total, nil
}

func generateLogFieldConditionDesc(condition models.LogFieldCondition) string {
	var opDesc string
	switch condition.Op {
	case rule.EQL:
		opDesc = "等于"
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s %s %s", condition.Field, opDesc, condition.Values[0])
		} else {
			return fmt.Sprintf("%s %s (%s)", condition.Field, "包含", strings.Join(condition.Values, " 或 "))
		}
	case rule.NEQ:
		opDesc = "不等于"
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s %s %s", condition.Field, opDesc, condition.Values[0])
		} else {
			return fmt.Sprintf("NOT (%s 包含 %s)", condition.Field, strings.Join(condition.Values, " 或 "))
		}
	case rule.Prefix:
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s 以 %s 开头", condition.Field, condition.Values[0])
		}
	case rule.Suffix:
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s 以 %s 结尾", condition.Field, condition.Values[0])
		}
	case rule.Include:
		opDesc = "包含"
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s %s %s", condition.Field, opDesc, condition.Values[0])
		} else {
			return fmt.Sprintf("%s %s (%s)", condition.Field, opDesc, strings.Join(condition.Values, " 或 "))
		}
	case rule.NotInclude:
		opDesc = "不包含"
		if len(condition.Values) == 1 {
			return fmt.Sprintf("%s %s %s", condition.Field, opDesc, condition.Values[0])
		} else {
			return fmt.Sprintf("NOT (%s %s %s)", condition.Field, "包含", strings.Join(condition.Values, " 或 "))
		}
	case rule.Exist:
		return fmt.Sprintf("%s 字段存在", condition.Field)
	case rule.NotExist:
		return fmt.Sprintf("%s 字段不存在", condition.Field)
	case rule.Empty:
		return fmt.Sprintf("%s 字段为空", condition.Field)
	default:
		return fmt.Sprintf("%s %s %s", condition.Field, condition.Op, strings.Join(condition.Values, ","))
	}

	return fmt.Sprintf("%s %s %s", condition.Field, condition.Op, strings.Join(condition.Values, ","))
}
