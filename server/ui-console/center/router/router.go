package router

import (
	"fmt"
	"net/http"
	"path"
	"runtime"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/pkg/observe"

	"github.com/ccfos/nightingale/v6/center/trace/query/querysvc"
	"github.com/ccfos/nightingale/v6/conf"

	"github.com/ccfos/nightingale/v6/center/cconf"
	"github.com/ccfos/nightingale/v6/center/cstats"
	"github.com/ccfos/nightingale/v6/center/metas"
	"github.com/ccfos/nightingale/v6/center/sso"
	_ "github.com/ccfos/nightingale/v6/front/statik"
	"github.com/ccfos/nightingale/v6/memsto"
	"github.com/ccfos/nightingale/v6/pkg/aop"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/httpx"
	"github.com/ccfos/nightingale/v6/pkg/version"
	"github.com/ccfos/nightingale/v6/prom"
	"github.com/ccfos/nightingale/v6/pushgw/idents"
	"github.com/ccfos/nightingale/v6/storage"
	"github.com/ccfos/nightingale/v6/tdengine"

	"github.com/gin-gonic/gin"
	"github.com/rakyll/statik/fs"
	"github.com/toolkits/pkg/ginx"
	"github.com/toolkits/pkg/logger"
	"github.com/toolkits/pkg/runner"
)

type Router struct {
	HTTP                   httpx.Config
	Center                 cconf.Center
	Operations             cconf.Operation
	DatasourceCache        *memsto.DatasourceCacheType
	NotifyConfigCache      *memsto.NotifyConfigCacheType
	PromClients            *prom.PromClientMap
	TdendgineClients       *tdengine.TdengineClientMap
	Redis                  storage.Redis
	MetaSet                *metas.Set
	IdentSet               *idents.Set
	TargetCache            *memsto.TargetCacheType
	Sso                    *sso.SsoClient
	UserCache              *memsto.UserCacheType
	UserGroupCache         *memsto.UserGroupCacheType
	Ctx                    *ctx.Context
	ApolloProperties       *conf.ApolloProperties
	TraceQueryService      querysvc.QueryService
	CoordRedis             storage.Redis
	ObservDataServerClient *observe.ObservDataServerClient
	Drain                  *observe.Drain
}

func New(httpConfig httpx.Config, center cconf.Center, operations cconf.Operation, ds *memsto.DatasourceCacheType, ncc *memsto.NotifyConfigCacheType, pc *prom.PromClientMap, tdendgineClients *tdengine.TdengineClientMap, redis storage.Redis, sso *sso.SsoClient, ctx *ctx.Context, metaSet *metas.Set, idents *idents.Set, tc *memsto.TargetCacheType, uc *memsto.UserCacheType, ugc *memsto.UserGroupCacheType,
	apolloProperties *conf.ApolloProperties, querysvc querysvc.QueryService, observeClient *observe.ObservDataServerClient) *Router {
	return &Router{
		HTTP:                   httpConfig,
		Center:                 center,
		Operations:             operations,
		DatasourceCache:        ds,
		NotifyConfigCache:      ncc,
		PromClients:            pc,
		TdendgineClients:       tdendgineClients,
		Redis:                  redis,
		MetaSet:                metaSet,
		IdentSet:               idents,
		TargetCache:            tc,
		Sso:                    sso,
		UserCache:              uc,
		UserGroupCache:         ugc,
		Ctx:                    ctx,
		ApolloProperties:       apolloProperties,
		TraceQueryService:      querysvc,
		ObservDataServerClient: observeClient,
	}
}

func stat() gin.HandlerFunc {
	return func(c *gin.Context) {
		start := time.Now()
		c.Next()

		code := fmt.Sprintf("%d", c.Writer.Status())
		method := c.Request.Method
		labels := []string{cstats.Service, code, c.FullPath(), method}

		cstats.RequestCounter.WithLabelValues(labels...).Inc()
		cstats.RequestDuration.WithLabelValues(labels...).Observe(float64(time.Since(start).Seconds()))
	}
}

func languageDetector(i18NHeaderKey string) gin.HandlerFunc {
	headerKey := i18NHeaderKey
	return func(c *gin.Context) {
		if headerKey != "" {
			lang := c.GetHeader(headerKey)
			if lang != "" {
				if strings.HasPrefix(lang, "zh") {
					c.Request.Header.Set("X-Language", "zh")
				} else if strings.HasPrefix(lang, "en") {
					c.Request.Header.Set("X-Language", "en")
				} else {
					c.Request.Header.Set("X-Language", lang)
				}
			} else {
				c.Request.Header.Set("X-Language", "en")
			}
		}
		c.Next()
	}
}

func (rt *Router) configNoRoute(r *gin.Engine, fs *http.FileSystem) {
	r.NoRoute(func(c *gin.Context) {
		arr := strings.Split(c.Request.URL.Path, ".")
		suffix := arr[len(arr)-1]

		switch suffix {
		case "png", "jpeg", "jpg", "svg", "ico", "gif", "css", "js", "html", "htm", "gz", "zip", "map", "ttf":
			if !rt.Center.UseFileAssets {
				c.FileFromFS(c.Request.URL.Path, *fs)
			} else {
				cwdarr := []string{"/"}
				if runtime.GOOS == "windows" {
					cwdarr[0] = ""
				}
				cwdarr = append(cwdarr, strings.Split(runner.Cwd, "/")...)
				cwdarr = append(cwdarr, "pub")
				cwdarr = append(cwdarr, strings.Split(c.Request.URL.Path, "/")...)
				c.File(path.Join(cwdarr...))
			}
		default:
			if !rt.Center.UseFileAssets {
				c.FileFromFS("/", *fs)
			} else {
				cwdarr := []string{"/"}
				if runtime.GOOS == "windows" {
					cwdarr[0] = ""
				}
				cwdarr = append(cwdarr, strings.Split(runner.Cwd, "/")...)
				cwdarr = append(cwdarr, "pub")
				cwdarr = append(cwdarr, "index.html")
				c.File(path.Join(cwdarr...))
			}
		}
	})
}

func headerExtractorMiddleware() gin.HandlerFunc {
	return func(c *gin.Context) {
		// 提取需要的请求头
		headers := map[string]string{
			"x-request-id":    c.GetHeader("X-Request-ID"),
			"x-user-id":       c.GetHeader("X-User-ID"),
			"authorization":   c.GetHeader("Authorization"),
			"user-agent":      c.GetHeader("User-Agent"),
			"x-forwarded-for": c.GetHeader("X-Forwarded-For"),
			// TODO 统一读取项目Header
			"project-id": c.GetHeader("X-Project-Id"),
		}

		// 存储到上下文
		for key, value := range headers {
			if value != "" {
				c.Set(key, value)
			}
		}
		// 透传 W3C Trace Context 到 Request Context，打通前后端全链路追踪
		if tp := c.GetHeader("traceparent"); tp != "" {
			c.Request = c.Request.WithContext(observe.WithTraceHeaders(c.Request.Context(), tp, c.GetHeader("tracestate")))
		}
		c.Next()
	}
}

func (rt *Router) Config(r *gin.Engine) {

	r.Use(headerExtractorMiddleware())

	r.Use(stat())
	r.Use(languageDetector(rt.Center.I18NHeaderKey))
	r.Use(aop.Recovery())

	statikFS, err := fs.New()
	if err != nil {
		logger.Errorf("cannot create statik fs: %v", err)
	}

	if !rt.Center.UseFileAssets {
		r.StaticFS("/pub", statikFS)
	}

	pagesPrefix := "/api/n9e"
	pages := r.Group(pagesPrefix)
	{

		if rt.Center.AnonymousAccess.PromQuerier {
			pages.Any("/proxy/:id/*url", rt.dsProxy)
			pages.POST("/query-range-batch", rt.promBatchQueryRange)
			pages.POST("/query-instant-batch", rt.promBatchQueryInstant)
			pages.GET("/datasource/brief", rt.datasourceBriefs)

			pages.POST("/ds-query", rt.QueryData)
			pages.POST("/logs-query", rt.QueryLog)

			pages.POST("/tdengine-databases", rt.tdengineDatabases)
			pages.POST("/tdengine-tables", rt.tdengineTables)
			pages.POST("/tdengine-columns", rt.tdengineColumns)

			pages.GET("/sql-template", rt.QuerySqlTemplate)
		} else {
			pages.Any("/proxy/:id/*url", rt.auth(), rt.dsProxy)
			pages.POST("/query-range-batch", rt.auth(), rt.promBatchQueryRange)
			pages.POST("/query-instant-batch", rt.auth(), rt.promBatchQueryInstant)
			pages.GET("/datasource/brief", rt.auth(), rt.user(), rt.datasourceBriefs)

			pages.POST("/ds-query", rt.auth(), rt.QueryData)
			pages.POST("/logs-query", rt.auth(), rt.QueryLog)

			pages.POST("/tdengine-databases", rt.auth(), rt.tdengineDatabases)
			pages.POST("/tdengine-tables", rt.auth(), rt.tdengineTables)
			pages.POST("/tdengine-columns", rt.auth(), rt.tdengineColumns)
		}

		pages.POST("/auth/login", rt.jwtMock(), rt.loginPost)
		pages.POST("/auth/logout", rt.jwtMock(), rt.auth(), rt.logoutPost)
		pages.POST("/auth/refresh", rt.jwtMock(), rt.refreshPost)
		pages.POST("/auth/captcha", rt.jwtMock(), rt.generateCaptcha)
		pages.POST("/auth/captcha-verify", rt.jwtMock(), rt.captchaVerify)
		pages.GET("/auth/ifshowcaptcha", rt.ifShowCaptcha)

		pages.GET("/auth/sso-config", rt.ssoConfigNameGet)
		pages.GET("/auth/rsa-config", rt.rsaConfigGet)
		pages.GET("/auth/redirect", rt.loginRedirect)
		pages.GET("/auth/redirect/cas", rt.loginRedirectCas)
		pages.GET("/auth/redirect/oauth", rt.loginRedirectOAuth)
		pages.GET("/auth/callback", rt.loginCallback)
		pages.GET("/auth/callback/cas", rt.loginCallbackCas)
		pages.GET("/auth/callback/oauth", rt.loginCallbackOAuth)
		pages.GET("/auth/perms", rt.allPerms)

		//health check
		pages.GET("/health", rt.health)

		pages.GET("/metrics/desc", rt.metricsDescGetFile)
		pages.POST("/metrics/desc", rt.metricsDescGetMap)

		pages.GET("/notify-channels", rt.notifyChannelsGets)
		pages.GET("/contact-keys", rt.contactKeysGets)

		pages.GET("/self/perms", rt.auth(), rt.user(), rt.permsGets)
		pages.GET("/self/profile", rt.auth(), rt.user(), rt.selfProfileGet)
		pages.PUT("/self/profile", rt.auth(), rt.user(), rt.selfProfilePut)
		pages.PUT("/self/password", rt.auth(), rt.user(), rt.selfPasswordPut)

		pages.GET("/users", rt.auth(), rt.user(), rt.perm("/users"), rt.userGets)
		pages.POST("/users", rt.auth(), rt.admin(), rt.userAddPost)
		pages.GET("/user/:id/profile", rt.auth(), rt.userProfileGet)
		pages.PUT("/user/:id/profile", rt.auth(), rt.admin(), rt.userProfilePut)
		pages.PUT("/user/:id/password", rt.auth(), rt.admin(), rt.userPasswordPut)
		pages.DELETE("/user/:id", rt.auth(), rt.admin(), rt.userDel)

		pages.GET("/metric-views", rt.auth(), rt.metricViewGets)
		pages.DELETE("/metric-views", rt.auth(), rt.user(), rt.metricViewDel)
		pages.POST("/metric-views", rt.auth(), rt.user(), rt.metricViewAdd)
		pages.PUT("/metric-views", rt.auth(), rt.user(), rt.metricViewPut)

		pages.GET("/user-groups", rt.auth(), rt.user(), rt.userGroupGets)
		pages.POST("/user-groups", rt.auth(), rt.user(), rt.perm("/user-groups/add"), rt.userGroupAdd)
		pages.GET("/user-group/:id", rt.auth(), rt.user(), rt.userGroupGet)
		pages.PUT("/user-group/:id", rt.auth(), rt.user(), rt.perm("/user-groups/put"), rt.userGroupWrite(), rt.userGroupPut)
		pages.DELETE("/user-group/:id", rt.auth(), rt.user(), rt.perm("/user-groups/del"), rt.userGroupWrite(), rt.userGroupDel)
		pages.POST("/user-group/:id/members", rt.auth(), rt.user(), rt.perm("/user-groups/put"), rt.userGroupWrite(), rt.userGroupMemberAdd)
		pages.DELETE("/user-group/:id/members", rt.auth(), rt.user(), rt.perm("/user-groups/put"), rt.userGroupWrite(), rt.userGroupMemberDel)

		pages.GET("/busi-groups", rt.auth(), rt.user(), rt.busiGroupGets)
		pages.POST("/busi-groups", rt.auth(), rt.user(), rt.perm("/busi-groups/add"), rt.busiGroupAdd)
		pages.GET("/busi-groups/alertings", rt.auth(), rt.busiGroupAlertingsGets)
		pages.GET("/busi-group/:id", rt.auth(), rt.user(), rt.bgro(), rt.busiGroupGet)
		pages.PUT("/busi-group/:id", rt.auth(), rt.user(), rt.perm("/busi-groups/put"), rt.bgrw(), rt.busiGroupPut)
		pages.POST("/busi-group/:id/members", rt.auth(), rt.user(), rt.perm("/busi-groups/put"), rt.bgrw(), rt.busiGroupMemberAdd)
		pages.DELETE("/busi-group/:id/members", rt.auth(), rt.user(), rt.perm("/busi-groups/put"), rt.bgrw(), rt.busiGroupMemberDel)
		pages.DELETE("/busi-group/:id", rt.auth(), rt.user(), rt.perm("/busi-groups/del"), rt.bgrw(), rt.busiGroupDel)
		pages.GET("/busi-group/:id/perm/:perm", rt.auth(), rt.user(), rt.checkBusiGroupPerm)

		/** TODO 改造为标准化监控目标管理 **/
		//pages.GET("/targets", rt.auth(), rt.user(), rt.targetGets)
		//pages.POST("/target/list", rt.auth(), rt.user(), rt.targetGetsByHostFilter)
		//pages.DELETE("/targets", rt.auth(), rt.user(), rt.perm("/targets/del"), rt.targetDel)
		//pages.GET("/targets/tags", rt.auth(), rt.user(), rt.targetGetTags)
		//pages.POST("/targets/tags", rt.auth(), rt.user(), rt.perm("/targets/put"), rt.targetBindTagsByFE)
		//pages.DELETE("/targets/tags", rt.auth(), rt.user(), rt.perm("/targets/put"), rt.targetUnbindTagsByFE)
		//pages.PUT("/targets/note", rt.auth(), rt.user(), rt.perm("/targets/put"), rt.targetUpdateNote)
		//pages.PUT("/targets/bgid", rt.auth(), rt.user(), rt.perm("/targets/put"), rt.targetUpdateBgid)

		pages.POST("/builtin-cate-favorite", rt.auth(), rt.user(), rt.builtinCateFavoriteAdd)
		pages.DELETE("/builtin-cate-favorite/:name", rt.auth(), rt.user(), rt.builtinCateFavoriteDel)

		pages.GET("/builtin-boards", rt.builtinBoardGets)
		pages.GET("/builtin-board/:name", rt.builtinBoardGet)
		pages.GET("/dashboards/builtin/list", rt.builtinBoardGets)
		pages.GET("/builtin-boards-cates", rt.auth(), rt.user(), rt.builtinBoardCateGets)
		pages.POST("/builtin-boards-detail", rt.auth(), rt.user(), rt.builtinBoardDetailGets)
		pages.GET("/integrations/icon/:cate/:name", rt.builtinIcon)
		pages.GET("/integrations/makedown/:cate", rt.builtinMarkdown)

		pages.GET("/busi-groups/boards", rt.auth(), rt.user(), rt.perm("/dashboards"), rt.boardGetsByGids)
		pages.GET("/busi-group/:id/boards", rt.auth(), rt.user(), rt.perm("/dashboards"), rt.bgro(), rt.boardGets)
		pages.POST("/busi-group/:id/boards", rt.auth(), rt.user(), rt.perm("/dashboards/add"), rt.bgrw(), rt.boardAdd)
		pages.POST("/busi-group/:id/board/:bid/clone", rt.auth(), rt.user(), rt.perm("/dashboards/add"), rt.bgrw(), rt.boardClone)

		pages.GET("/board/:bid", rt.boardGet)
		pages.GET("/board/:bid/pure", rt.boardPureGet)
		pages.PUT("/board/:bid", rt.auth(), rt.user(), rt.perm("/dashboards/put"), rt.boardPut)
		pages.PUT("/board/:bid/configs", rt.auth(), rt.user(), rt.perm("/dashboards/put"), rt.boardPutConfigs)
		pages.PUT("/board/:bid/public", rt.auth(), rt.user(), rt.perm("/dashboards/put"), rt.boardPutPublic)
		pages.DELETE("/boards", rt.auth(), rt.user(), rt.perm("/dashboards/del"), rt.boardDel)

		pages.GET("/share-charts", rt.chartShareGets)
		pages.POST("/share-charts", rt.auth(), rt.chartShareAdd)

		pages.GET("/alert-rules/builtin/alerts-cates", rt.auth(), rt.user(), rt.builtinAlertCateGets)
		pages.GET("/alert-rules/builtin/list", rt.auth(), rt.user(), rt.builtinAlertRules)

		//paas监控接口
		pages.GET("/paas-monitor/query-node", rt.queryNodeByType)
		pages.GET("/paas-monitor/query-depends", rt.queryDependsByServiceName)
		pages.GET("/paas-monitor/query-up-depends", rt.queryUpDependsByNodeName)
		pages.GET("/paas-monitor/trace-data", rt.auth(), rt.user(), rt.queryTraceData)
		pages.GET("/paas-monitor/trace-data-option", rt.auth(), rt.user(), rt.queryTraceDataOption)
		pages.GET("/slow-sql/list", rt.auth(), rt.user(), rt.querySlowSqlList)
		pages.GET("/slow-sql/list-database", rt.auth(), rt.user(), rt.listDatabase)
		pages.GET("/slow-sql/list-sql-template", rt.auth(), rt.user(), rt.listSqlTemplate)
		pages.GET("/slow-sql/detail", rt.auth(), rt.user(), rt.querySqlDetail)
		pages.GET("/slow-sql/chat/execute-count", rt.auth(), rt.user(), rt.querySlowSqlExecuteCount)
		pages.GET("/slow-sql/chat/time-cost", rt.auth(), rt.user(), rt.querySlowSqlTimeCost)

		pages.GET("/busi-groups/alert-rules", rt.auth(), rt.user(), rt.perm("/alert-rules"), rt.alertRuleGetsByGidsFromEs)
		pages.GET("/busi-groups/alert-rules/page", rt.auth(), rt.user(), rt.perm("/alert-rules"), rt.alertRuleGetsByGidsFromEsPage)
		// 同步规则工具，同步数据到ES
		pages.POST("/busi-groups/alert-rules-to-es", rt.auth(), rt.user(), rt.perm("/busi-groups/alert-rules-to-es"), rt.syncAlertRulesToEs)
		pages.POST("/busi-groups/alert-rules-fetch-target-id", rt.auth(), rt.user(), rt.perm("/busi-groups/alert-rules-fetch-target-id"), rt.genAlertRuelTargetId)
		// 获取告警规则字段的可选项
		pages.GET("/busi-groups/alert-rule-field-values", rt.auth(), rt.user(), rt.perm("/alert-rule-field-values"), rt.getAlertRuleFieldValues)
		pages.GET("/busi-group/:id/alert-rules", rt.auth(), rt.user(), rt.perm("/alert-rules"), rt.alertRuleGets)
		pages.POST("/busi-group/:id/alert-rules", rt.auth(), rt.user(), rt.perm("/alert-rules/add"), rt.bgrw(), rt.alertRuleAddByFE)
		pages.POST("/busi-group/:id/alert-rules/import", rt.auth(), rt.user(), rt.perm("/alert-rules/add"), rt.bgrw(), rt.alertRuleAddByImport)
		pages.DELETE("/busi-group/:id/alert-rules", rt.auth(), rt.user(), rt.perm("/alert-rules/del"), rt.bgrw(), rt.alertRuleDel)
		pages.PUT("/busi-group/:id/alert-rules/fields", rt.auth(), rt.user(), rt.perm("/alert-rules/put"), rt.bgrw(), rt.alertRulePutFields)
		pages.PUT("/busi-group/:id/alert-rule/:arid", rt.auth(), rt.user(), rt.perm("/alert-rules/put"), rt.alertRulePutByFE)
		pages.GET("/alert-rule/:arid", rt.auth(), rt.user(), rt.perm("/alert-rules"), rt.alertRuleGet)
		pages.PUT("/busi-group/alert-rule/validate", rt.auth(), rt.user(), rt.perm("/alert-rules/put"), rt.alertRuleValidation)

		pages.GET("/busi-groups/recording-rules", rt.auth(), rt.user(), rt.perm("/recording-rules"), rt.recordingRuleGetsByGids)
		pages.GET("/busi-group/:id/recording-rules", rt.auth(), rt.user(), rt.perm("/recording-rules"), rt.recordingRuleGets)
		pages.POST("/busi-group/:id/recording-rules", rt.auth(), rt.user(), rt.perm("/recording-rules/add"), rt.bgrw(), rt.recordingRuleAddByFE)
		pages.DELETE("/busi-group/:id/recording-rules", rt.auth(), rt.user(), rt.perm("/recording-rules/del"), rt.bgrw(), rt.recordingRuleDel)
		pages.PUT("/busi-group/:id/recording-rule/:rrid", rt.auth(), rt.user(), rt.perm("/recording-rules/put"), rt.bgrw(), rt.recordingRulePutByFE)
		pages.GET("/recording-rule/:rrid", rt.auth(), rt.user(), rt.perm("/recording-rules"), rt.recordingRuleGet)
		pages.PUT("/busi-group/:id/recording-rules/fields", rt.auth(), rt.user(), rt.perm("/recording-rules/put"), rt.recordingRulePutFields)

		pages.GET("/busi-groups/alert-mutes", rt.auth(), rt.user(), rt.perm("/alert-mutes"), rt.alertMuteGetsByGids)
		pages.GET("/busi-group/:id/alert-mutes", rt.auth(), rt.user(), rt.perm("/alert-mutes"), rt.bgro(), rt.alertMuteGetsByBG)
		pages.POST("/busi-group/:id/alert-mutes/preview", rt.auth(), rt.user(), rt.perm("/alert-mutes/add"), rt.bgrw(), rt.alertMutePreview)
		pages.POST("/busi-group/:id/alert-mutes", rt.auth(), rt.user(), rt.perm("/alert-mutes/add"), rt.bgrw(), rt.alertMuteAdd)
		pages.DELETE("/busi-group/:id/alert-mutes", rt.auth(), rt.user(), rt.perm("/alert-mutes/del"), rt.bgrw(), rt.alertMuteDel)
		pages.PUT("/busi-group/:id/alert-mute/:amid", rt.auth(), rt.user(), rt.perm("/alert-mutes/put"), rt.alertMutePutByFE)
		pages.PUT("/busi-group/:id/alert-mutes/fields", rt.auth(), rt.user(), rt.perm("/alert-mutes/put"), rt.bgrw(), rt.alertMutePutFields)

		pages.GET("/busi-groups/alert-subscribes", rt.auth(), rt.user(), rt.perm("/alert-subscribes"), rt.alertSubscribeGetsByGids)
		pages.GET("/busi-group/:id/alert-subscribes", rt.auth(), rt.user(), rt.perm("/alert-subscribes"), rt.bgro(), rt.alertSubscribeGets)
		pages.GET("/alert-subscribe/:sid", rt.auth(), rt.user(), rt.perm("/alert-subscribes"), rt.alertSubscribeGet)
		pages.POST("/busi-group/:id/alert-subscribes", rt.auth(), rt.user(), rt.perm("/alert-subscribes/add"), rt.bgrw(), rt.alertSubscribeAdd)
		pages.PUT("/busi-group/:id/alert-subscribes", rt.auth(), rt.user(), rt.perm("/alert-subscribes/put"), rt.bgrw(), rt.alertSubscribePut)
		pages.DELETE("/busi-group/:id/alert-subscribes", rt.auth(), rt.user(), rt.perm("/alert-subscribes/del"), rt.bgrw(), rt.alertSubscribeDel)

		if rt.Center.AnonymousAccess.AlertDetail {
			pages.GET("/alert-cur-event/:eid", rt.alertCurEventGet)
			pages.GET("/alert-his-event/:eid", rt.alertHisEventGet)
		} else {
			pages.GET("/alert-cur-event/:eid", rt.auth(), rt.alertCurEventGet)
			pages.GET("/alert-his-event/:eid", rt.auth(), rt.alertHisEventGet)
		}

		// card logic
		pages.GET("/alert-cur-events/list", rt.auth(), rt.alertCurEventsList)
		pages.GET("/alert-cur-events/card", rt.auth(), rt.alertCurEventsCard)
		pages.POST("/alert-cur-events/card/details", rt.auth(), rt.alertCurEventsCardDetails)
		pages.GET("/alert-his-events/list", rt.auth(), rt.alertHisEventsList)
		pages.DELETE("/alert-cur-events", rt.auth(), rt.user(), rt.perm("/alert-cur-events/del"), rt.alertCurEventDel)
		pages.GET("/alert-cur-events/stats", rt.auth(), rt.alertCurEventsStatistics)

		pages.GET("/alert-aggr-views", rt.auth(), rt.alertAggrViewGets)
		pages.DELETE("/alert-aggr-views", rt.auth(), rt.user(), rt.alertAggrViewDel)
		pages.POST("/alert-aggr-views", rt.auth(), rt.user(), rt.alertAggrViewAdd)
		pages.PUT("/alert-aggr-views", rt.auth(), rt.user(), rt.alertAggrViewPut)

		pages.GET("/busi-groups/task-tpls", rt.auth(), rt.user(), rt.perm("/job-tpls"), rt.taskTplGetsByGids)
		pages.GET("/busi-group/:id/task-tpls", rt.auth(), rt.user(), rt.perm("/job-tpls"), rt.bgro(), rt.taskTplGets)
		pages.POST("/busi-group/:id/task-tpls", rt.auth(), rt.user(), rt.perm("/job-tpls/add"), rt.bgrw(), rt.taskTplAdd)
		pages.DELETE("/busi-group/:id/task-tpl/:tid", rt.auth(), rt.user(), rt.perm("/job-tpls/del"), rt.bgrw(), rt.taskTplDel)
		pages.POST("/busi-group/:id/task-tpls/tags", rt.auth(), rt.user(), rt.perm("/job-tpls/put"), rt.bgrw(), rt.taskTplBindTags)
		pages.DELETE("/busi-group/:id/task-tpls/tags", rt.auth(), rt.user(), rt.perm("/job-tpls/put"), rt.bgrw(), rt.taskTplUnbindTags)
		pages.GET("/busi-group/:id/task-tpl/:tid", rt.auth(), rt.user(), rt.perm("/job-tpls"), rt.bgro(), rt.taskTplGet)
		pages.PUT("/busi-group/:id/task-tpl/:tid", rt.auth(), rt.user(), rt.perm("/job-tpls/put"), rt.bgrw(), rt.taskTplPut)

		pages.GET("/busi-groups/tasks", rt.auth(), rt.user(), rt.perm("/job-tasks"), rt.taskGetsByGids)
		pages.GET("/busi-group/:id/tasks", rt.auth(), rt.user(), rt.perm("/job-tasks"), rt.bgro(), rt.taskGets)
		pages.POST("/busi-group/:id/tasks", rt.auth(), rt.user(), rt.perm("/job-tasks/add"), rt.bgrw(), rt.taskAdd)
		pages.GET("/busi-group/:id/task/*url", rt.auth(), rt.user(), rt.perm("/job-tasks"), rt.taskProxy)
		pages.PUT("/busi-group/:id/task/*url", rt.auth(), rt.user(), rt.perm("/job-tasks/put"), rt.bgrw(), rt.taskProxy)

		pages.GET("/servers", rt.auth(), rt.admin(), rt.serversGet)
		pages.GET("/server-clusters", rt.auth(), rt.admin(), rt.serverClustersGet)

		pages.POST("/datasource/list", rt.auth(), rt.user(), rt.datasourceList)
		pages.POST("/datasource/plugin/list", rt.auth(), rt.pluginList)
		pages.POST("/datasource/upsert", rt.auth(), rt.admin(), rt.datasourceUpsert)
		pages.POST("/datasource/desc", rt.auth(), rt.admin(), rt.datasourceGet)
		pages.POST("/datasource/status/update", rt.auth(), rt.admin(), rt.datasourceUpdataStatus)
		pages.DELETE("/datasource/", rt.auth(), rt.admin(), rt.datasourceDel)

		pages.GET("/roles", rt.auth(), rt.admin(), rt.roleGets)
		pages.POST("/roles", rt.auth(), rt.admin(), rt.roleAdd)
		pages.PUT("/roles", rt.auth(), rt.admin(), rt.rolePut)
		pages.DELETE("/role/:id", rt.auth(), rt.admin(), rt.roleDel)

		pages.GET("/role/:id/ops", rt.auth(), rt.admin(), rt.operationOfRole)
		pages.PUT("/role/:id/ops", rt.auth(), rt.admin(), rt.roleBindOperation)
		pages.GET("/operation", rt.operations)

		pages.GET("/notify-tpls", rt.auth(), rt.user(), rt.perm("/help/notification-tpls"), rt.notifyTplGets)
		pages.PUT("/notify-tpl/content", rt.auth(), rt.admin(), rt.notifyTplUpdateContent)
		pages.PUT("/notify-tpl", rt.auth(), rt.admin(), rt.notifyTplUpdate)
		pages.POST("/notify-tpl", rt.auth(), rt.admin(), rt.notifyTplAdd)
		pages.DELETE("/notify-tpl/:id", rt.auth(), rt.admin(), rt.notifyTplDel)
		pages.POST("/notify-tpl/preview", rt.auth(), rt.admin(), rt.notifyTplPreview)

		pages.GET("/sso-configs", rt.auth(), rt.admin(), rt.ssoConfigGets)
		pages.PUT("/sso-config", rt.auth(), rt.admin(), rt.ssoConfigUpdate)

		pages.GET("/webhooks", rt.auth(), rt.user(), rt.webhookGets)
		pages.PUT("/webhooks", rt.auth(), rt.admin(), rt.webhookPuts)

		pages.GET("/notify-script", rt.auth(), rt.user(), rt.perm("/help/notification-settings"), rt.notifyScriptGet)
		pages.PUT("/notify-script", rt.auth(), rt.admin(), rt.notifyScriptPut)

		pages.GET("/notify-channel", rt.auth(), rt.user(), rt.perm("/help/notification-settings"), rt.notifyChannelGets)
		pages.PUT("/notify-channel", rt.auth(), rt.admin(), rt.notifyChannelPuts)

		pages.GET("/notify-contact", rt.auth(), rt.user(), rt.perm("/help/notification-settings"), rt.notifyContactGets)
		pages.PUT("/notify-contact", rt.auth(), rt.admin(), rt.notifyContactPuts)

		pages.GET("/notify-config", rt.auth(), rt.user(), rt.perm("/help/notification-settings"), rt.notifyConfigGet)
		pages.PUT("/notify-config", rt.auth(), rt.admin(), rt.notifyConfigPut)
		pages.PUT("/smtp-config-test", rt.auth(), rt.admin(), rt.attemptSendEmail)

		pages.GET("/es-index-pattern", rt.auth(), rt.esIndexPatternGet)
		pages.GET("/es-index-pattern-list", rt.auth(), rt.esIndexPatternGetList)
		pages.POST("/es-index-pattern", rt.auth(), rt.admin(), rt.esIndexPatternAdd)
		pages.PUT("/es-index-pattern", rt.auth(), rt.admin(), rt.esIndexPatternPut)
		pages.DELETE("/es-index-pattern", rt.auth(), rt.admin(), rt.esIndexPatternDel)

		pages.GET("/user-variable-configs", rt.auth(), rt.user(), rt.perm("/help/variable-configs"), rt.userVariableConfigGets)
		pages.POST("/user-variable-config", rt.auth(), rt.user(), rt.perm("/help/variable-configs"), rt.userVariableConfigAdd)
		pages.PUT("/user-variable-config/:id", rt.auth(), rt.user(), rt.perm("/help/variable-configs"), rt.userVariableConfigPut)
		pages.DELETE("/user-variable-config/:id", rt.auth(), rt.user(), rt.perm("/help/variable-configs"), rt.userVariableConfigDel)

		pages.GET("/config", rt.auth(), rt.admin(), rt.configGetByKey)
		pages.PUT("/config", rt.auth(), rt.admin(), rt.configPutByKey)
		pages.GET("/site-info", rt.siteInfo)

		// for admin api
		pages.GET("/user/busi-groups", rt.auth(), rt.admin(), rt.userBusiGroupsGets)

		// for jaeger tracing query
		pages.GET("/trace/getTraceData", rt.auth(), rt.user(), rt.getTraceData)
		pages.POST("/trace/findTraceIds", rt.auth(), rt.user(), rt.findTraceIdsFromRemote)
		pages.GET("/trace/getOperations", rt.auth(), rt.user(), rt.getOperations)
		pages.GET("/trace/getServices", rt.auth(), rt.user(), rt.getServices)

		pages.POST("/trace/findTraceIds/v2", rt.auth(), rt.user(), rt.findTraceIds)
		pages.POST("/trace/getTraceIdx", rt.auth(), rt.user(), rt.getTraceIndex)
		pages.POST("/trace/findConversationIds/v2", rt.auth(), rt.user(), rt.findConversationIds)
		pages.POST("/trace/listLLMConversations", rt.auth(), rt.user(), rt.listLLMConversations)
		pages.POST("/trace/listServiceName", rt.listServiceName)
		pages.POST("/trace/labelTagKey", rt.getTraceTagKeyList)
		pages.POST("/trace/labelTagValue", rt.getTraceTagValueList)

		// 前端可观测相关
		pages.POST("/trace/frontend/session_ids", rt.auth(), rt.user(), rt.frontendSessionIds)
		pages.GET("/trace/frontend/getTraceData", rt.auth(), rt.user(), rt.frontendTraceData)
		pages.POST("/trace/frontend/getTraceIdx", rt.auth(), rt.user(), rt.frontendTraceIndex)
		pages.GET("/trace/frontend/uv-stats", rt.auth(), rt.user(), rt.frontendUvStats)

		pages.POST("/trace/agent-collector/config", rt.auth(), rt.user(), rt.agentCollectorConfigUpdate)
		pages.GET("/trace/agent-collector/lastConfig", rt.auth(), rt.user(), rt.agentCollectorConfigGetLast)
		pages.GET("/trace/agent-collector/configRecord", rt.auth(), rt.user(), rt.agentCollectorConfigRecord)
		pages.POST("/trace/agent-collector/publishSamplingPolicy", rt.auth(), rt.user(), rt.publishSamplingPolicy)
		pages.POST("/trace/agent-collector/saveSamplingPolicyDraft", rt.auth(), rt.user(), rt.saveSamplingPolicyDraft)
		pages.GET("/trace/agent-collector/samplingPolicy", rt.auth(), rt.user(), rt.getSamplingPolicy)
		pages.GET("/trace/agent-collector/samplingPolicyDraft", rt.auth(), rt.user(), rt.getSamplingPolicyDraft)
		pages.GET("/trace/agent-collector/samplingPolicyRecord", rt.auth(), rt.user(), rt.listSamplingPolicyRecored)
		pages.GET("/trace/agent-collector/samplingPolicyOption", rt.auth(), rt.user(), rt.getSampingPolicyType)
		pages.POST("/trace/agent-collector/genDescribe", rt.auth(), rt.user(), rt.genSamplingDescribe)
		pages.GET("/trace/agent/monitorQueryQL", rt.auth(), rt.user(), rt.getTraceMonitorQueryQL)

		// 指标易用性配置
		pages.GET("/promql/metric/category", rt.auth(), rt.user(), rt.listAllMetricCategory)
		pages.GET("/promql/metric/alias", rt.auth(), rt.user(), rt.metricAliasGroupByCate)
		pages.GET("/promql/metric/aliasList", rt.auth(), rt.user(), rt.listMetricAlias)
		pages.GET("/promql/metric/templateList", rt.auth(), rt.user(), rt.listAllMetricTemplate)
		pages.GET("/promql/metric/templateInfo", rt.auth(), rt.user(), rt.getMetricTemplate)
		pages.POST("/promql/genQl", rt.auth(), rt.user(), rt.genQl)
		pages.GET("/promql/enumList", rt.auth(), rt.user(), rt.listEnum)
		pages.GET("/promql/metric/labelNameList", rt.auth(), rt.user(), rt.listLabelName)
		pages.GET("/promql/metric/listMetricLabel", rt.auth(), rt.user(), rt.listMetricLabel)

		// PaaS监控指标查询
		pages.GET("/paasMetric/monitorData", rt.auth(), rt.user(), rt.paasMetricMonitorData)

		pages.GET("/promql/metric/lable/list", rt.auth(), rt.user(), rt.paasMetricMonitorData)
		//pages.GET("/paasMetric/monitorData", rt.paasMetricMonitorData)

		//-- AppList APIs --//
		pages.GET("/apm/applications", rt.auth(), rt.user(), rt.appTargetListOverview)
		pages.GET("/apm/app_list", rt.auth(), rt.user(), rt.appTargetList)
		pages.POST("/apm/app_add", rt.auth(), rt.user(), rt.appAdd)
		pages.POST("/apm/app_update", rt.auth(), rt.user(), rt.appUpdate)

		//-- AppList APIs End 			--//

		//-- TODO 接入中心注册相关 API 	--//

		//-- 接入中心API End 			--//

		// 指标注册相关接口
		pages.POST("/metric-group", rt.auth(), rt.user(), rt.addMetricGroup)
		pages.PUT("/metric-group", rt.auth(), rt.user(), rt.updateMetricGroup)
		pages.GET("/metric-group/list", rt.auth(), rt.user(), rt.listMetricGroup)
		pages.GET("/metric-group/options", rt.auth(), rt.user(), rt.getMetricGroupOptional)
		pages.GET("/metric-group/system-label", rt.auth(), rt.user(), rt.getSystemLabel)
		pages.GET("/metric-group/:id", rt.auth(), rt.user(), rt.getMetricGroup)
		pages.DELETE("/metric-group/:id", rt.auth(), rt.user(), rt.deleteMetricGroup)
		pages.POST("/metric-group/metric", rt.auth(), rt.user(), rt.addMetric)
		pages.PUT("/metric-group/metric", rt.auth(), rt.user(), rt.updateMetric)
		pages.DELETE("/metric-group/metric/:id", rt.auth(), rt.user(), rt.deleteMetric)
		pages.POST("/metric-group/label", rt.auth(), rt.user(), rt.addMetricLabel)
		pages.PUT("/metric-group/label", rt.auth(), rt.user(), rt.updateMetricLabel)
		pages.DELETE("/metric-group/label/:id", rt.auth(), rt.user(), rt.deleteMetricLabel)
		pages.GET("/metric-group/alert-rule-options", rt.auth(), rt.user(), rt.getAlertRuleOptions)
		pages.GET("/metric-group/metric-alert-config-info", rt.auth(), rt.user(), rt.getMetricAlertConfigInfo)
		pages.POST("/metric-group/gen-alert-ql", rt.auth(), rt.user(), rt.genAlertQl)
		pages.GET("/metric-group/metric-prom-ql", rt.auth(), rt.user(), rt.genMetricPromql)
		pages.POST("/metric-group/metric/update-check", rt.auth(), rt.user(), rt.updateMeitricCheck)

		// 指标查询相关接口
		pages.POST("/metric-data/query", rt.auth(), rt.user(), rt.queryMetricData)
		pages.GET("/metric-data/reported-metric", rt.auth(), rt.user(), rt.getReportedMetric)
		pages.GET("/metric-data/reported-label", rt.auth(), rt.user(), rt.getReportedLabels)
		pages.POST("/metric-data/label-values", rt.auth(), rt.user(), rt.getLabelValues)

		pages.POST("/metric-data/alert-rule-query", rt.auth(), rt.user(), rt.queryAlertRuleMetricData)

		// dashboard相关接口
		pages.GET("/dashboard/relate-alert-rule", rt.auth(), rt.user(), rt.getRelateAlertRule)

		//-- Logs API --//
		// TODO
		pages.POST("/log/query", rt.auth(), rt.user(), rt.query)
		pages.POST("/log/tail", rt.auth(), rt.user(), rt.tail)
		pages.POST("/log/hitstat", rt.auth(), rt.user(), rt.hitStat)
		pages.POST("/log/field_names", rt.auth(), rt.user(), rt.fieldNames)
		pages.POST("/log/field_values", rt.auth(), rt.user(), rt.fieldValues)
		pages.POST("/log/streams", rt.auth(), rt.user(), rt.streams)

		// 新增带日志打印功能的查询接口
		pages.POST("/log/template/init_session_key", rt.auth(), rt.user(), rt.initLogQuerySession)
		pages.POST("/log/template/page", rt.auth(), rt.user(), rt.pageTemplates)
		pages.POST("/log/template/field_values", rt.auth(), rt.user(), rt.listFieldValues)
		pages.POST("/log/template/load_more", rt.auth(), rt.user(), rt.loadMore)

		//pages.POST("/log/test_log_stats", rt.auth(), rt.user(), rt.queryLogStatTest)

		pages.GET("/alert-rule/log/compare_ops", rt.auth(), rt.user(), rt.getLogRuleOptions)

		//-- Logs API End --//


	}

	// open api
	openApi := r.Group(pagesPrefix + "/openApi")
	{
		openApi.POST("/alert-rule", rt.openAuth(), rt.alertRuleAddByOpenAPIService)
		openApi.PUT("/alert-rule/:arid", rt.openAuth(), rt.alertRulePutByService)
		openApi.POST("/promql/genQl", rt.openAuth(), rt.genQl)
		// 考虑废弃
		openApi.GET("/metric-group/list", rt.openAuth(), rt.listMetricGroupOpenapi)
		openApi.GET("/metric-group/metric/:id", rt.openAuth(), rt.getMetricById)
		openApi.GET("/metric-group/:id", rt.openAuth(), rt.getMetricGroupOpenApi)
		openApi.GET("/apm/target", rt.openAuth(), rt.getTarget)
	}

	r.GET("/api/n9e/versions", func(c *gin.Context) {
		v := version.Version
		lastIndex := strings.LastIndex(version.Version, "-")
		if lastIndex != -1 {
			v = version.Version[:lastIndex]
		}

		gv := version.GithubVersion.Load()
		if gv != nil {
			ginx.NewRender(c).Data(gin.H{"version": v, "github_verison": gv.(string)}, nil)
		} else {
			ginx.NewRender(c).Data(gin.H{"version": v, "github_verison": ""}, nil)
		}
	})

	if rt.HTTP.APIForService.Enable {
		service := r.Group("/v1/n9e")
		if len(rt.HTTP.APIForService.BasicAuth) > 0 {
			// TODO
			service.Use(gin.BasicAuth(rt.ApolloProperties.BasicAuthAccounts))
		}
		{
			service.Any("/prometheus/*url", rt.dsProxy)
			service.POST("/users", rt.userAddPost)
			service.GET("/users", rt.userFindAll)

			service.GET("/user-groups", rt.userGroupGetsByService)
			service.GET("/user-group-members", rt.userGroupMemberGetsByService)

			service.GET("/targets", rt.targetGetsByService)
			service.GET("/targets/tags", rt.targetGetTags)
			service.POST("/targets/tags", rt.targetBindTagsByService)
			service.DELETE("/targets/tags", rt.targetUnbindTagsByService)
			service.PUT("/targets/note", rt.targetUpdateNoteByService)

			service.POST("/alert-rule", rt.alertRuleAddByService)
			service.POST("/alert-rules", rt.alertRulesAddByService)
			service.DELETE("/alert-rule/:arid", rt.alertRuleDelByService)
			service.PUT("/alert-rule/:arid", rt.alertRulePutByService)
			service.GET("/alert-rule/:arid", rt.alertRuleGet)
			service.GET("/alert-rule/list", rt.alertRulesGetByService)

			service.GET("/alert-subscribes", rt.alertSubscribeGetsByService)

			service.GET("/busi-groups", rt.busiGroupGetsByService)

			service.GET("/datasources", rt.datasourceGetsByService)
			service.GET("/datasource-ids", rt.getDatasourceIds)
			service.POST("/server-heartbeat", rt.serverHeartbeat)
			service.GET("/servers-active", rt.serversActive)

			service.GET("/recording-rules", rt.recordingRuleGetsByService)

			service.GET("/alert-mutes", rt.alertMuteGets)
			service.POST("/alert-mutes", rt.alertMuteAddByService)
			service.DELETE("/alert-mutes", rt.alertMuteDel)

			service.GET("/alert-cur-events", rt.alertCurEventsList)
			service.GET("/alert-cur-events-get-by-rid", rt.alertCurEventsGetByRid)
			service.GET("/alert-his-events", rt.alertHisEventsList)
			service.GET("/alert-his-event/:eid", rt.alertHisEventGet)

			service.GET("/task-tpl/:tid", rt.taskTplGetByService)

			service.GET("/config/:id", rt.configGet)
			service.GET("/configs", rt.configsGet)
			service.GET("/config", rt.configGetByKey)
			service.PUT("/configs", rt.configsPut)
			service.POST("/configs", rt.configsPost)
			service.DELETE("/configs", rt.configsDel)

			service.POST("/conf-prop/encrypt", rt.confPropEncrypt)
			service.POST("/conf-prop/decrypt", rt.confPropDecrypt)

			service.GET("/statistic", rt.statistic)

			service.GET("/notify-tpls", rt.notifyTplGets)

			service.POST("/task-record-add", rt.taskRecordAdd)

			service.GET("/user-variable/decrypt", rt.userVariableGetDecryptByService)
		}
	}

	if rt.HTTP.APIForAgent.Enable {
		heartbeat := r.Group("/v1/n9e")
		{
			if len(rt.HTTP.APIForAgent.BasicAuth) > 0 {
				heartbeat.Use(gin.BasicAuth(rt.HTTP.APIForAgent.BasicAuth))
			}
			heartbeat.POST("/heartbeat", rt.heartbeat)
		}
	}

	rt.configNoRoute(r, &statikFS)

}

func Render(c *gin.Context, data, msg interface{}) {
	if msg == nil {
		if data == nil {
			data = struct{}{}
		}
		c.JSON(http.StatusOK, gin.H{"data": data, "error": ""})
	} else {
		c.JSON(http.StatusOK, gin.H{"error": gin.H{"message": msg}})
	}
}

func Dangerous(c *gin.Context, v interface{}, code ...int) {
	if v == nil {
		return
	}

	switch t := v.(type) {
	case string:
		if t != "" {
			c.JSON(http.StatusOK, gin.H{"error": v})
		}
	case error:
		c.JSON(http.StatusOK, gin.H{"error": t.Error()})
	}
}
