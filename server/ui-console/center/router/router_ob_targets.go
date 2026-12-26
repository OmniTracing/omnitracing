package router

import (
	"context"
	"fmt"
	"net/http"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/models"
	pkgprom "github.com/ccfos/nightingale/v6/pkg/prom"
	"github.com/gin-gonic/gin"
	"github.com/prometheus/common/model"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
)

type TargetQueryRequest struct {
	ProjectId int64  `json:"project_id"`
	TargetId  string `json:"target_id"`
	Limit     int    `json:"limit"`
	Page      int    `json:"pageNo"`
}

// TODO 增加节点数, 负载？
type TargetOverviewResult struct {
	TargetId               string             `json:"target_id"`
	Alias                  string             `json:"alias"`
	Language               string             `json:"language"`
	ProbeStatus            int64              `json:"probe_status"`
	RequestCountDataPoints []model.SamplePair `json:"request_count_dp"`
	ErrorRequestDataPoints []model.SamplePair `json:"error_request_dp"`
	AvgRTDataPoints        []model.SamplePair `json:"avg_rt_dp"`
	GitUrl                 string             `json:"git_url"`
	ProjectId              int64              `json:"project_id"`
	DevUsers               []string           `json:"dev_users"`
	OpsUsers               []string           `json:"ops_users"`
}

type AppTargetResult struct {
	TargetId string `json:"target_id"`
	Alias    string `json:"alias"`
}

// appAddForm 新增应用请求体
type appAddForm struct {
	TargetId     string `json:"target_id" binding:"required"`
	TargetType   string `json:"target_type" binding:"required"`
	Alias        string `json:"alias"`
	Language     string `json:"language"`
	Protocol     string `json:"protocol"`
	IngestMethod string `json:"ingest_method"`
	ProbeType    string `json:"probe_type"`
	ProjectId    int64  `json:"project_id"`
	BizGroupId   int64  `json:"biz_group_id"`
	GitUrl       string `json:"git_url"`
}

// appUpdateForm 更新应用请求体
type appUpdateForm struct {
	TargetId     string `json:"target_id" binding:"required"`
	TargetType   string `json:"target_type"`
	Alias        string `json:"alias"`
	Language     string `json:"language"`
	Protocol     string `json:"protocol"`
	IngestMethod string `json:"ingest_method"`
	ProbeType    string `json:"probe_type"`
	ProjectId    int64  `json:"project_id"`
	BizGroupId   int64  `json:"biz_group_id"`
	GitUrl       string `json:"git_url"`
}

func (rt *Router) appTargetList(c *gin.Context) {
	projectId := ginx.QueryInt64(c, "project_id")
	targetId := ginx.QueryStr(c, "target_id", "")

	// 解析 target_types 参数，不传默认查询 "frontend", "backend"
	targetTypesStr := ginx.QueryStr(c, "target_types", "")
	var targetTypes []string
	if targetTypesStr != "" {
		targetTypes = strings.Split(targetTypesStr, ",")
	} else {
		targetTypes = []string{"frontend", "backend"}
	}

	query := &models.ObTargetQuery{
		ProjectId:   projectId,
		TargetTypes: targetTypes,
		TargetId:    targetId,
	}

	var result []AppTargetResult
	targets, err := models.ObTargetGets(rt.Ctx, query)
	if err != nil {
		logger.Errorf("did not connect: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "系统错误，请稍后再试",
		})
		return
	}

	for _, target := range targets {
		// 这里可以添加获取QPS、错误率等指标数据的逻辑
		targetInfo := AppTargetResult{
			TargetId: target.TargetId,
			Alias:    target.Alias,
		}
		result = append(result, targetInfo)
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": gin.H{
			"list": result,
		},
		"msg": "success",
	})

}

func (rt *Router) appTargetListOverview(c *gin.Context) {
	//if val, exists := c.Get("project-id"); exists {
	//	auth := val.(string)
	//	// 处理逻辑
	//}

	projectId := ginx.QueryInt64(c, "project_id")
	targetId := ginx.QueryStr(c, "target_id", "")
	page := ginx.QueryInt(c, "pageNo", 1)
	limit := ginx.QueryInt(c, "limit", 10)

	// 指标查询相关
	namespace := ginx.QueryStr(c, "namespace")
	now := time.Now()
	startTime := ginx.QueryInt64(c, "startTime", now.Add(-time.Duration(1)*time.Hour).Unix())
	endTime := ginx.QueryInt64(c, "endTime", now.Unix())
	maxDataPoints := ginx.QueryInt64(c, "maxDataPoints", 20)

	pageResult := make([]TargetOverviewResult, 0)

	// 解析 target_types 参数，不传默认查询 "frontend", "backend"
	targetTypesStr := ginx.QueryStr(c, "target_types", "")
	var targetTypes []string
	if targetTypesStr != "" {
		targetTypes = strings.Split(targetTypesStr, ",")
	} else {
		targetTypes = []string{"frontend", "backend"}
	}

	query := &models.ObTargetQuery{
		ProjectId:   projectId,
		TargetTypes: targetTypes,
		TargetId:    targetId,
	}

	count, err := models.ObTargetCount(rt.Ctx, query)
	if err != nil {
		logger.Errorf("Query Database Error: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "系统错误，请稍后再试",
		})
		return
	}

	if count == 0 {
		c.JSON(http.StatusOK, gin.H{
			"code": 0,
			"data": pageResult,
			"msg":  "success",
		})
		return
	}

	offset := (page - 1) * limit
	targets, err := models.ObTargetPageQuery(rt.Ctx, query, limit, offset)
	if err != nil {
		logger.Errorf("did not connect: %v", err)
		c.JSON(http.StatusOK, gin.H{
			"code": 500,
			"msg":  "系统错误，请稍后再试",
		})
		return
	}

	// 提取所有目标ID，用于批量查询指标
	targetIds := make([]string, 0, len(targets))
	for _, target := range targets {
		targetIds = append(targetIds, target.TargetId)
	}

	// 批量查询多个服务的指标数据
	requestCounts := make(map[string][]model.SamplePair)
	errorCounts := make(map[string][]model.SamplePair)
	avgRTs := make(map[string][]model.SamplePair)

	properties := rt.ApolloProperties
	promClients := rt.PromClients
	cli := promClients.GetCli(properties.DefaultDatasourceId)
	if cli != nil {
		step := calculateStepSeconds(startTime, endTime, maxDataPoints)
		r := pkgprom.Range{
			Start: time.Unix(startTime, 0),
			End:   time.Unix(endTime, 0),
			Step:  time.Duration(step) * time.Second,
		}

		serviceNames := strings.Join(targetIds, "|")
		miniChartQuery(fmt.Sprintf("sum by (service_name) (increase(http_server_duration_count{service_name=~'%s', service_namespace='%s', abnormal!='true'}[60s])) or sum by (service_name) (increase(http_server_duration_milliseconds_count{service_name=~'%s', service_namespace='%s'}[60s]))",
			serviceNames, namespace, serviceNames, namespace), cli, r, requestCounts)
		miniChartQuery(fmt.Sprintf(
			"sum by (service_name) (increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', biz_result_code!~'0|', abnormal!~'true'}[60s])) + sum by (service_name) (increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', http_status_code!~'2..', abnormal!~'true'}[60s])) or sum by (service_name) (increase(http_server_duration_milliseconds_count{service_name=~'%s', service_namespace=~'%s', http_status_code!~'2..'}[60s]))",
			serviceNames, namespace, serviceNames, namespace, serviceNames, namespace), cli, r, errorCounts)
		miniChartQuery(fmt.Sprintf("round((sum by (service_name) (increase(http_server_duration_sum{service_name=~'%s', service_namespace=~'%s', abnormal!~'true'}[1m])) or sum by (service_name) (increase(http_server_duration_milliseconds_sum{service_name=~'%s', service_namespace=~'%s'}[1m]))) / (sum by (service_name) (increase(http_server_duration_count{service_name=~'%s', service_namespace=~'%s', abnormal!~'true'}[1m])) or sum by (service_name) (increase(http_server_duration_milliseconds_count{service_name=~'%s', service_namespace=~'%s'}[1m]))), 0.01)",
			serviceNames, namespace, serviceNames, namespace, serviceNames, namespace, serviceNames, namespace), cli, r, avgRTs)

	}

	defaultSamplePair := []model.SamplePair{{Timestamp: model.TimeFromUnix(startTime), Value: 0}, {Timestamp: model.TimeFromUnix(endTime), Value: 0}}
	for _, targetId := range targetIds {
		if _, ok := requestCounts[targetId]; !ok { requestCounts[targetId] = defaultSamplePair }
		if _, ok := errorCounts[targetId]; !ok { errorCounts[targetId] = defaultSamplePair }
		if _, ok := avgRTs[targetId]; !ok { avgRTs[targetId] = defaultSamplePair }
	}

	// 处理查询结果并填充数据
	for _, target := range targets {
		// 这里可以添加获取QPS、错误率等指标数据的逻辑
		overview := TargetOverviewResult{
			TargetId:               target.TargetId,
			Alias:                  target.Alias,
			Language:               target.Language,
			ProbeStatus:            int64(target.IngestStatus), // TODO 检测上报状态
			RequestCountDataPoints: requestCounts[target.TargetId],
			ErrorRequestDataPoints: errorCounts[target.TargetId],
			AvgRTDataPoints:        avgRTs[target.TargetId],
			GitUrl:                 target.GitUrl,
			ProjectId:              target.ProjectId,
			DevUsers:               []string{"admin"}, // TODO fetch owner metadata
			OpsUsers:               []string{"admin"}, // TODO fetch owner metadata
		}
		pageResult = append(pageResult, overview)
	}

	c.JSON(http.StatusOK, gin.H{
		"code": 0,
		"data": gin.H{
			"total": count,
			"list":  pageResult,
		},
		"msg": "success",
	})
}

func (rt *Router) getTarget(c *gin.Context) {
	targetId := ginx.QueryStr(c, "target_id")
	if targetId == "" {
		ginx.NewRender(c).Data(nil, "targetId is empty")
		return
	}

	obTarget, err := models.ObTargetGetByTargetId(rt.Ctx, targetId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if obTarget == nil {
		ginx.NewRender(c).Data(nil, "targetId not exist")
		return
	}

	ginx.NewRender(c).Data(obTarget, nil)
	return
}

func (rt *Router) appAdd(c *gin.Context) {
	username := c.MustGet("username").(string)

	var f appAddForm
	ginx.BindJSON(c, &f)

	// target全局唯一，已存在则拒绝重复创建
	obTarget, err := models.ObTargetGetByTargetIdOrNil(rt.Ctx, f.TargetId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	if obTarget != nil {
		ginx.NewRender(c).Data(nil, fmt.Errorf("服务名 %s 已存在，请更换其他服务名", f.TargetId))
		return
	}

	if f.IngestMethod == "" {
		f.IngestMethod = "push"
	}
	if f.ProbeType == "" {
		f.ProbeType = "agent"
	}
	if f.Protocol == "" {
		f.Protocol = "otel"
	}

	// 不存在，执行创建
	target := &models.ObTarget{
		TargetId:     f.TargetId,
		TargetType:   f.TargetType,
		Alias:        f.Alias,
		Language:     f.Language,
		Protocol:     f.Protocol,
		IngestMethod: f.IngestMethod,
		IngestStatus: 1,
		ProbeType:    f.ProbeType,
		ProjectId:    f.ProjectId,
		BizGroupId:   f.BizGroupId,
		GitUrl:       f.GitUrl,
		CreateBy:     username,
		UpdateBy:     username,
		Deleted:      "n",
	}
	err = target.Create(rt.Ctx)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	ginx.NewRender(c).Data(target, nil)
}

func (rt *Router) appUpdate(c *gin.Context) {
	username := c.MustGet("username").(string)

	var f appUpdateForm
	ginx.BindJSON(c, &f)

	// target不存在则拒绝更新
	obTarget, err := models.ObTargetGetByTargetIdOrNil(rt.Ctx, f.TargetId)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}
	if obTarget == nil {
		ginx.NewRender(c).Data(nil, fmt.Errorf("target %s 不存在", f.TargetId))
		return
	}

	oldProjectId := obTarget.ProjectId
	// 已存在，执行更新
	updates := map[string]interface{}{
		"update_by":     username,
		"target_type":   f.TargetType,
		"alias":         f.Alias,
		"language":      f.Language,
		"protocol":      f.Protocol,
		"ingest_method": f.IngestMethod,
		"probe_type":    f.ProbeType,
		"git_url":       f.GitUrl,
		"project_id":    f.ProjectId,
	}
	err = obTarget.Update(rt.Ctx, updates)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	if f.ProjectId == oldProjectId {
		ginx.NewRender(c).Data(obTarget, nil)
		return
	}

	//服务归属组别发生变更，同步修改相关告警规则
	err = models.AlertRuleUpdateGroupByTargetId(rt.Ctx, obTarget.TargetId, f.ProjectId, username)
	if err != nil {
		ginx.NewRender(c).Data(nil, err)
		return
	}

	ginx.NewRender(c).Data(obTarget, nil)
}

func miniChartQuery(promQL string, cli pkgprom.API, timewindow pkgprom.Range, chartDataMap map[string][]model.SamplePair) {
	//promQL := fmt.Sprintf(promTemp, namespace, step)
	resp, warnings, err := cli.QueryRange(context.Background(), promQL, timewindow)
	items, ok := resp.(model.Matrix)
	if !ok {
		logger.Errorf("Metric query error, promql : %v, error : %v, warnings : %v", promQL, err, warnings)
		return
	}
	if len(items) > 0 {
		for _, item := range items {
			serviceName := string(item.Metric["service_name"])
			if serviceName != "" {
				chartDataMap[serviceName] = item.Values
			}
		}
	}
}

// 根据时间范围和期望的数据点数量动态计算step
func calculateStepSeconds(startTime, endTime int64, maxDataPoints int64) int64 {
	gap := endTime - startTime
	pointsPerSec := float64(maxDataPoints) / float64(gap)
	stepSecs := int64(1.0 / pointsPerSec)

	if stepSecs < 5 {
		stepSecs = 5
	}
	// 刻度：5s, 15s, 30s, 1m, 2m, 5m, 10m, 20m, 1h, 6h
	allowedSteps := []int64{5, 15, 30, 60, 120, 300, 600, 1200, 3600, 21600}
	closestStep := allowedSteps[0]
	for _, step := range allowedSteps {
		if abs(step-stepSecs) < abs(closestStep-stepSecs) {
			closestStep = step
		}
	}
	return closestStep
}

func abs(x int64) int64 {
	if x < 0 {
		return -x
	}
	return x
}

//func (rt *Router) targetGetsByService(c *gin.Context) {
//	lst, err := models.TargetGetsAll(rt.Ctx)
//	ginx.NewRender(c).Data(lst, err)
//}

//func (rt *Router) targetGetTags(c *gin.Context) {
//	idents := ginx.QueryStr(c, "idents", "")
//	idents = strings.ReplaceAll(idents, ",", " ")
//	lst, err := models.TargetGetTags(rt.Ctx, strings.Fields(idents))
//	ginx.NewRender(c).Data(lst, err)
//}
//
//type targetTagsForm struct {
//	Idents []string `json:"idents" binding:"required"`
//	Tags   []string `json:"tags" binding:"required"`
//}
//
//func (rt *Router) targetBindTagsByFE(c *gin.Context) {
//	var f targetTagsForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	rt.checkTargetPerm(c, f.Idents)
//
//	ginx.NewRender(c).Message(rt.targetBindTags(f))
//}
//
//func (rt *Router) targetBindTagsByService(c *gin.Context) {
//	var f targetTagsForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	ginx.NewRender(c).Message(rt.targetBindTags(f))
//}
//
//func (rt *Router) targetBindTags(f targetTagsForm) error {
//	for i := 0; i < len(f.Tags); i++ {
//		arr := strings.Split(f.Tags[i], "=")
//		if len(arr) != 2 {
//			return fmt.Errorf("invalid tag(%s)", f.Tags[i])
//		}
//
//		if strings.TrimSpace(arr[0]) == "" || strings.TrimSpace(arr[1]) == "" {
//			return fmt.Errorf("invalid tag(%s)", f.Tags[i])
//		}
//
//		if strings.IndexByte(arr[0], '.') != -1 {
//			return fmt.Errorf("invalid tagkey(%s): cannot contains . ", arr[0])
//		}
//
//		if strings.IndexByte(arr[0], '-') != -1 {
//			return fmt.Errorf("invalid tagkey(%s): cannot contains -", arr[0])
//		}
//
//		if !model.LabelNameRE.MatchString(arr[0]) {
//			return fmt.Errorf("invalid tagkey(%s)", arr[0])
//		}
//	}
//
//	for i := 0; i < len(f.Idents); i++ {
//		target, err := models.TargetGetByIdent(rt.Ctx, f.Idents[i])
//		if err != nil {
//			return err
//		}
//
//		if target == nil {
//			continue
//		}
//
//		// 不能有同key的标签，否则附到时序数据上会产生覆盖，让人困惑
//		for j := 0; j < len(f.Tags); j++ {
//			tagkey := strings.Split(f.Tags[j], "=")[0]
//			tagkeyPrefix := tagkey + "="
//			if strings.HasPrefix(target.Tags, tagkeyPrefix) {
//				return fmt.Errorf("duplicate tagkey(%s)", tagkey)
//			}
//		}
//
//		err = target.AddTags(rt.Ctx, f.Tags)
//		if err != nil {
//			return err
//		}
//	}
//	return nil
//}
//
//func (rt *Router) targetUnbindTagsByFE(c *gin.Context) {
//	var f targetTagsForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	rt.checkTargetPerm(c, f.Idents)
//
//	ginx.NewRender(c).Message(rt.targetUnbindTags(f))
//}
//
//func (rt *Router) targetUnbindTagsByService(c *gin.Context) {
//	var f targetTagsForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	ginx.NewRender(c).Message(rt.targetUnbindTags(f))
//}
//
//func (rt *Router) targetUnbindTags(f targetTagsForm) error {
//	for i := 0; i < len(f.Idents); i++ {
//		target, err := models.TargetGetByIdent(rt.Ctx, f.Idents[i])
//		if err != nil {
//			return err
//		}
//
//		if target == nil {
//			continue
//		}
//
//		err = target.DelTags(rt.Ctx, f.Tags)
//		if err != nil {
//			return err
//		}
//	}
//	return nil
//}
//
//type targetNoteForm struct {
//	Idents []string `json:"idents" binding:"required"`
//	Note   string   `json:"note"`
//}
//
//func (rt *Router) targetUpdateNote(c *gin.Context) {
//	var f targetNoteForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	rt.checkTargetPerm(c, f.Idents)
//
//	ginx.NewRender(c).Message(models.TargetUpdateNote(rt.Ctx, f.Idents, f.Note))
//}
//
//func (rt *Router) targetUpdateNoteByService(c *gin.Context) {
//	var f targetNoteForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	ginx.NewRender(c).Message(models.TargetUpdateNote(rt.Ctx, f.Idents, f.Note))
//}
//
//type targetBgidForm struct {
//	Idents []string `json:"idents" binding:"required"`
//	Bgid   int64    `json:"bgid"`
//}
//
//func (rt *Router) targetUpdateBgid(c *gin.Context) {
//	var f targetBgidForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	user := c.MustGet("user").(*models.User)
//	if user.IsAdmin() {
//		ginx.NewRender(c).Message(models.TargetUpdateBgid(rt.Ctx, f.Idents, f.Bgid, false))
//		return
//	}
//
//	if f.Bgid > 0 {
//		// 把要操作的机器分成两部分，一部分是bgid为0，需要管理员分配，另一部分bgid>0，说明是业务组内部想调整
//		// 比如原来分配给didiyun的机器，didiyun的管理员想把部分机器调整到didiyun-ceph下
//		// 对于调整的这种情况，当前登录用户要对这批机器有操作权限，同时还要对目标BG有操作权限
//		orphans, err := models.IdentsFilter(rt.Ctx, f.Idents, "group_id = ?", 0)
//		ginx.Dangerous(err)
//
//		// 机器里边存在未归组的，登录用户就需要是admin
//		if len(orphans) > 0 && !user.IsAdmin() {
//			ginx.Bomb(http.StatusForbidden, "No permission. Only admin can assign BG")
//		}
//
//		reBelongs, err := models.IdentsFilter(rt.Ctx, f.Idents, "group_id > ?", 0)
//		ginx.Dangerous(err)
//
//		if len(reBelongs) > 0 {
//			// 对于这些要重新分配的机器，操作者要对这些机器本身有权限，同时要对目标bgid有权限
//			rt.checkTargetPerm(c, f.Idents)
//
//			bg := BusiGroup(rt.Ctx, f.Bgid)
//			can, err := user.CanDoBusiGroup(rt.Ctx, bg, "rw")
//			ginx.Dangerous(err)
//
//			if !can {
//				ginx.Bomb(http.StatusForbidden, "No permission. You are not admin of BG(%s)", bg.Name)
//			}
//		}
//	} else if f.Bgid == 0 {
//		// 退还机器
//		rt.checkTargetPerm(c, f.Idents)
//	} else {
//		ginx.Bomb(http.StatusBadRequest, "invalid bgid")
//	}
//
//	ginx.NewRender(c).Message(models.TargetUpdateBgid(rt.Ctx, f.Idents, f.Bgid, false))
//}
//
//type identsForm struct {
//	Idents []string `json:"idents" binding:"required"`
//}
//
//func (rt *Router) targetDel(c *gin.Context) {
//	var f identsForm
//	ginx.BindJSON(c, &f)
//
//	if len(f.Idents) == 0 {
//		ginx.Bomb(http.StatusBadRequest, "idents empty")
//	}
//
//	rt.checkTargetPerm(c, f.Idents)
//
//	ginx.NewRender(c).Message(models.TargetDel(rt.Ctx, f.Idents))
//}
//
//func (rt *Router) checkTargetPerm(c *gin.Context, idents []string) {
//	user := c.MustGet("user").(*models.User)
//	nopri, err := user.NopriIdents(rt.Ctx, idents)
//	ginx.Dangerous(err)
//
//	if len(nopri) > 0 {
//		ginx.Bomb(http.StatusForbidden, "No permission to operate the targets: %s", strings.Join(nopri, ", "))
//	}
//}
