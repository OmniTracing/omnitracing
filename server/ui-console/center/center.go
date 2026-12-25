package center

import (
	"context"
	"fmt"
	"github.com/ccfos/nightingale/v6/models/agent_collector"
	"github.com/ccfos/nightingale/v6/pkg/quartz"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/center/trace/elasticsearch"
	"github.com/ccfos/nightingale/v6/pkg/observe"

	"github.com/ccfos/nightingale/v6/alert"
	"github.com/ccfos/nightingale/v6/alert/astats"
	"github.com/ccfos/nightingale/v6/alert/process"
	"github.com/ccfos/nightingale/v6/center/cconf"
	"github.com/ccfos/nightingale/v6/center/cconf/rsa"
	"github.com/ccfos/nightingale/v6/center/cstats"
	"github.com/ccfos/nightingale/v6/center/metas"
	"github.com/ccfos/nightingale/v6/center/sso"
	"github.com/ccfos/nightingale/v6/center/trace/query/querysvc"
	"github.com/ccfos/nightingale/v6/conf"
	esconfig "github.com/ccfos/nightingale/v6/pkg/es/config"
	"github.com/ccfos/nightingale/v6/storage/es"
	"github.com/ccfos/nightingale/v6/storage/nebula"
	"github.com/ccfos/nightingale/v6/storage/prometheus"
	"go.uber.org/zap"
	//"github.com/ccfos/nightingale/v6/conf"
	"github.com/ccfos/nightingale/v6/dumper"
	"github.com/ccfos/nightingale/v6/memsto"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/httpx"
	"github.com/ccfos/nightingale/v6/pkg/i18nx"
	"github.com/ccfos/nightingale/v6/pkg/logx"
	"github.com/ccfos/nightingale/v6/prom"
	"github.com/ccfos/nightingale/v6/pushgw/idents"
	"github.com/ccfos/nightingale/v6/pushgw/writer"
	"github.com/ccfos/nightingale/v6/storage"
	"github.com/ccfos/nightingale/v6/tdengine"

	alertrt "github.com/ccfos/nightingale/v6/alert/router"
	centerrt "github.com/ccfos/nightingale/v6/center/router"
	pushgwrt "github.com/ccfos/nightingale/v6/pushgw/router"
)

func Initialize(configDir string, cryptoKey string) (func(), error) {
	config, err := conf.InitConfig(configDir, cryptoKey)
	if err != nil {
		return nil, fmt.Errorf("failed to init config: %v", err)
	}

	cconf.LoadMetricsYaml(configDir, config.Center.MetricsYamlFile)
	cconf.LoadOpsYaml(configDir, config.Center.OpsYamlFile, config.ApolloProperties.OpsYaml)

	cconf.MergeOperationConf()

	logxClean, err := logx.Init(config.Log)
	if err != nil {
		return nil, err
	}

	i18nx.Init(configDir)
	cstats.Init()

	db, err := storage.New(config.DB)
	if err != nil {
		return nil, err
	}
	ctx := ctx.NewContext(context.Background(), db, true)
	//migrate.Migrate(db)
	models.InitRoot(ctx)

	// apollo
	ctx.ApolloProperties = config.ApolloProperties

	// 获取observe client
	observerClient, err := observe.NewObservDataServerClient(config.ApolloProperties.ObserveDataServer.Host, config.ApolloProperties.ObserveDataServer.Namespace)
	if err != nil {
		return nil, err
	}
	ctx.ObservDataServerClient = observerClient

	samplingScheduler, err := quartz.InitScheduler()
	if err != nil {
		return nil, err
	}
	ctx.SamplingScheduler = samplingScheduler

	err = rsa.InitRSAConfig(ctx, &config.HTTP.RSA)
	if err != nil {
		return nil, err
	}

	var redis storage.Redis
	redis, err = storage.NewRedis(config.Redis)
	if err != nil {
		return nil, err
	}

	var coordRedis storage.Redis
	coordRedis, err = storage.NewRedis(config.CoordRedis)
	if err != nil {
		return nil, err
	}

	metas := metas.New(redis)
	idents := idents.New(ctx)

	syncStats := memsto.NewSyncStats()
	alertStats := astats.NewSyncStats()

	sso := sso.Init(config.Center, ctx)

	configCache := memsto.NewConfigCache(ctx, syncStats, config.HTTP.RSA.RSAPrivateKey, config.HTTP.RSA.RSAPassWord)
	busiGroupCache := memsto.NewBusiGroupCache(ctx, syncStats)
	targetCache := memsto.NewTargetCache(ctx, syncStats, redis)
	dsCache := memsto.NewDatasourceCache(ctx, syncStats)
	alertMuteCache := memsto.NewAlertMuteCache(ctx, syncStats)
	alertRuleCache := memsto.NewAlertRuleCache(ctx, syncStats)
	alertMetricAliasCache := memsto.NewAlertMetricAliasCache(ctx, syncStats)
	notifyConfigCache := memsto.NewNotifyConfigCache(ctx, configCache)
	userCache := memsto.NewUserCache(ctx, syncStats)
	userGroupCache := memsto.NewUserGroupCache(ctx, syncStats)

	promClients := prom.NewPromClient(ctx)
	tdengineClients := tdengine.NewTdengineClient(ctx, config.Alert.Heartbeat)

	externalProcessors := process.NewExternalProcessors()
	alert.Start(
		config.Alert,
		config.Pushgw,
		syncStats,
		alertStats,
		externalProcessors,
		targetCache,
		busiGroupCache,
		alertMuteCache,
		alertRuleCache,
		notifyConfigCache,
		dsCache,
		ctx,
		promClients,
		tdengineClients,
		userCache,
		userGroupCache,
		alertMetricAliasCache,
		observerClient)

	writers := writer.NewWriters(config.Pushgw)

	// 停止版本检测（非必要）
	// go version.GetGithubVersion()

	alertrtRouter := alertrt.New(config.HTTP, config.Alert, alertMuteCache, targetCache, busiGroupCache, alertStats, ctx, externalProcessors)

	// TODO 初始化queryService
	cfg := esconfig.Configuration{
		Servers:              config.ApolloProperties.TraceStoreConfiguration.Servers,
		Username:             config.ApolloProperties.TraceStoreConfiguration.Username,
		Password:             config.ApolloProperties.TraceStoreConfiguration.Password,
		LogLevel:             "error",
		UseReadWriteAliases:  true,
		CreateIndexTemplates: false,
	}
	// ES
	factory, err := es.NewFactoryWithConfig(cfg, zap.NewNop())
	if err != nil {
		return nil, err
	}
	reader, err := factory.CreateSpanReader()
	if err != nil {
		return nil, err
	}
	queryService := *querysvc.NewQueryService(reader, nil, querysvc.QueryServiceOptions{})
	ctx.ObservableEsClient = factory.Client
	// 所有可观测的es查询收拢在这里
	elasticsearch.NewObservableEsClient(factory.Client)
	// 非可观测的ES
	esCfg := esconfig.Configuration{
		Servers:              strings.Split(config.ApolloProperties.EsConfig.Host, ","),
		Username:             config.ApolloProperties.EsConfig.User,
		Password:             config.ApolloProperties.EsConfig.Password,
		BulkFlushInterval:    time.Duration(config.ApolloProperties.EsConfig.BulkFlushInterval) * time.Millisecond,
		LogLevel:             "error",
		UseReadWriteAliases:  true,
		CreateIndexTemplates: false,
	}
	// ES
	esFactory, err := es.NewFactoryWithConfig(esCfg, zap.NewNop())
	if err != nil {
		return nil, err
	}
	// 将ES 放到上下文
	ctx.EsClient = esFactory.Client

	centerRouter := centerrt.New(
		config.HTTP,
		config.Center,
		cconf.Operations,
		dsCache,
		notifyConfigCache,
		promClients,
		tdengineClients,
		redis, sso, ctx, metas, idents, targetCache, userCache, userGroupCache,
		&config.ApolloProperties,
		queryService, observerClient)

	pushgwRouter := pushgwrt.New(config.HTTP, config.Pushgw, targetCache, busiGroupCache, idents, writers, ctx)

	r := httpx.GinEngine(config.Global.RunMode, config.HTTP)

	centerRouter.Config(r)
	alertrtRouter.Config(r)
	pushgwRouter.Config(r)
	dumper.ConfigRouter(r)

	httpClean := httpx.Init(config.HTTP, r)

	nebula.InitSessionPool(config.ApolloProperties.Nebula)
	prometheus.InitPrometheusConfig(config.ApolloProperties)
	agent_collector.InitAgentCollectorConfigRedisStore(coordRedis, config.AgentCollectorConfig.DynamicConfig, config.AgentCollectorConfig.StaticConfig)
	return func() {
		logxClean()
		httpClean()
	}, nil
}
