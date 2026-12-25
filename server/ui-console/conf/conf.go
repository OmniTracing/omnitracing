package conf

import (
	"fmt"
	"net"
	"os"
	"strconv"
	"strings"

	"github.com/ccfos/nightingale/v6/alert/aconf"
	"github.com/ccfos/nightingale/v6/center/cconf"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/pkg/cfg"
	"github.com/ccfos/nightingale/v6/pkg/es/config"
	"github.com/ccfos/nightingale/v6/pkg/httpx"
	"github.com/ccfos/nightingale/v6/pkg/logx"
	"github.com/ccfos/nightingale/v6/pkg/ormx"
	"github.com/ccfos/nightingale/v6/pushgw/pconf"
	"github.com/ccfos/nightingale/v6/storage"
	"github.com/ccfos/nightingale/v6/storage/nebula"
)

var WoaConf WOAConfig
var TppConf TppConfig
var OpenApiConf OpenApiConfig

type ConfigType struct {
	Global     GlobalConfig
	Log        logx.Config
	HTTP       httpx.Config
	DB         ormx.DBConfig
	Redis      storage.RedisConfig
	CoordRedis storage.RedisConfig
	CenterApi  CenterApi

	Pushgw               pconf.Pushgw
	Alert                aconf.Alert
	Center               cconf.Center
	Woa                  WOAConfig
	Tpp                  TppConfig
	OpenApi              OpenApiConfig
	AgentCollectorConfig AgentCollectorDefaultConfig
	ApolloProperties     ApolloProperties
}

type CenterApi struct {
	Addrs         []string
	BasicAuthUser string
	BasicAuthPass string
	Timeout       int64
}

type GlobalConfig struct {
	RunMode string
}

type OpenApiConfig struct {
	Token string
}

type AgentCollectorDefaultConfig struct {
	DynamicConfig string
	StaticConfig  string
}

type WOAConfig struct {
	TOKEN string
}

type TppConfig struct {
	AppSecret string
}

type EsConfig struct {
	Host              string
	User              string
	Password          string
	BulkFlushInterval int
}

type MetricRegistryConfig struct {
	MetricUnit                   string
	SystemDefaultLabels          string
	MetricGroupCategory          string
	MetricMaskOffLabels          string
	ConditionMetricGroupCategory string
}

type ObserveDataServer struct {
	Host      string
	Namespace string
}

// ApolloProperties retains the TOML/env-backed runtime configuration struct.
type ApolloProperties struct {
	DefaultDatasourceId int64
	BasicAuthAccounts   map[string]string
	BasicAuthUser       string
	BasicAuthPass       string
	OpsYaml             string
	KafkaBootstrapServers string

	TraceStoreConfiguration config.Configuration
	Nebula                  nebula.NebulaConfig
	PaasNodeIconConfig      string
	PaasQueryOptionConfig   string
	PrometheusQueryApi      string
	PrometheusRangeQueryApi string
	PaasMonitorGuideJumpUrl string
	PaasNodeDetailJumpUrl   string
	MetricsDataCollectorEnv string

	Env                     string
	PaasPromQl              string
	TraceMonitorQueryQLJson string
	AlertRuleEsIndex        string
	EsConfig                EsConfig
	MetricRegistryConfig    MetricRegistryConfig
	ObserveDataServer       ObserveDataServer

	DbInstanceUrl            string
	TraceDetailUrl           string
	AlertHubUrl              string
	DataCollectorUrl         string
	HttpProxyUrl             string
	ListInstanceByIpUrl      string
	SlowSqlTimeCostThreshold int64
	OtlpTagKeyMapString      string
	LogFormatPatterns        string
	LogFormatPatternsSort    string

	FrontendTraceSessionIdLimit int
}

func InitConfig(configDir, cryptoKey string) (*ConfigType, error) {
	config := new(ConfigType)
	if err := cfg.LoadConfigByDir(configDir, config); err != nil {
		return nil, fmt.Errorf("failed to load configs of directory: %s error: %s", configDir, err)
	}

	config.Pushgw.PreCheck()
	config.Alert.PreCheck(configDir)
	config.Center.PreCheck()

	if err := decryptConfig(config, cryptoKey); err != nil {
		return nil, err
	}

	applyHeartbeatDefaults(config)
	applyEnvOverrides(config)

	WoaConf = config.Woa
	TppConf = config.Tpp
	OpenApiConf = config.OpenApi
	if config.ApolloProperties.BasicAuthAccounts == nil {
		config.ApolloProperties.BasicAuthAccounts = make(map[string]string)
	}
	if len(config.ApolloProperties.BasicAuthUser) > 0 && len(config.ApolloProperties.BasicAuthPass) > 0 {
		config.CenterApi.BasicAuthUser = config.ApolloProperties.BasicAuthUser
		config.CenterApi.BasicAuthPass = config.ApolloProperties.BasicAuthPass
	}
	if config.ApolloProperties.MetricRegistryConfig.MetricUnit != "" {
		enum.SetUnitMap(config.ApolloProperties.MetricRegistryConfig.MetricUnit)
	}
	return config, nil
}

func applyHeartbeatDefaults(config *ConfigType) {
	if config.Alert.Heartbeat.IP == "" {
		config.Alert.Heartbeat.IP = fmt.Sprint(GetOutboundIP())
		if config.Alert.Heartbeat.IP == "" {
			hostname, err := os.Hostname()
			if err != nil {
				fmt.Println("failed to get hostname:", err)
				os.Exit(1)
			}
			config.Alert.Heartbeat.IP = hostname
		}
	}
	config.Alert.Heartbeat.Endpoint = fmt.Sprintf("%s:%d", config.Alert.Heartbeat.IP, config.HTTP.Port)
}

func applyEnvOverrides(config *ConfigType) {
	p := &config.ApolloProperties
	overrideStr(&config.DB.DSN, "N9E_DB_DSN")
	overrideStr(&config.Redis.Address, "REDIS_ADDRESS")
	overrideStr(&config.Redis.Password, "REDIS_PASSWORD")
	overrideStr(&config.CoordRedis.Address, "COORD_REDIS_ADDRESS")
	overrideStr(&config.CoordRedis.Password, "COORD_REDIS_PASSWORD")
	if config.CoordRedis.Address == "" {
		config.CoordRedis = config.Redis
	}
	overrideStr(&config.OpenApi.Token, "OPENAPI_TOKEN")
	overrideStr(&config.Woa.TOKEN, "PROXY_AUTH_TOKEN")
	overrideStr(&p.ObserveDataServer.Host, "OBSERVE_DATA_SERVER_URL")
	defaultStr(&p.ObserveDataServer.Host, "http://observe-data-server:8080")
	defaultStr(&p.ObserveDataServer.Namespace, "default")
	overrideStr(&p.AlertHubUrl, "ALERTHUB_URL")
	defaultStr(&p.AlertHubUrl, "http://alerthub:8080")
	overrideStr(&p.DataCollectorUrl, "DATA_COLLECTOR_URL")
	defaultStr(&p.DataCollectorUrl, "http://data-collector:8080")
	overrideStr(&p.HttpProxyUrl, "HTTP_PROXY")
	overrideStr(&p.KafkaBootstrapServers, "KAFKA_BOOTSTRAP_SERVERS")
	overrideStr(&p.Env, "OMNITRACING_ENV")
	defaultStr(&p.Env, "demo")
	overrideStr(&p.AlertRuleEsIndex, "ALERT_RULE_ES_INDEX")
	defaultStr(&p.AlertRuleEsIndex, "n9e-alert-rule")
	overrideStr(&p.PrometheusQueryApi, "PROMETHEUS_QUERY_API")
	defaultStr(&p.PrometheusQueryApi, "http://victoria-metrics:8428/api/v1/query")
	overrideStr(&p.PrometheusRangeQueryApi, "PROMETHEUS_RANGE_QUERY_API")
	defaultStr(&p.PrometheusRangeQueryApi, "http://victoria-metrics:8428/api/v1/query_range")
	overrideStr(&p.EsConfig.Host, "ELASTICSEARCH_URL")
	defaultStr(&p.EsConfig.Host, "http://elasticsearch:9200")
	overrideStr(&p.EsConfig.User, "ELASTICSEARCH_USERNAME")
	overrideStr(&p.EsConfig.Password, "ELASTICSEARCH_PASSWORD")
	if p.EsConfig.BulkFlushInterval <= 0 {
		p.EsConfig.BulkFlushInterval = 100
	}
	if len(p.TraceStoreConfiguration.Servers) == 0 {
		p.TraceStoreConfiguration.Servers = strings.Split(p.EsConfig.Host, ",")
	}
	overrideStr(&p.Nebula.Address, "NEBULA_HOST")
	overrideInt(&p.Nebula.Port, "NEBULA_PORT", 9669)
	overrideStr(&p.Nebula.User, "NEBULA_USERNAME")
	defaultStr(&p.Nebula.User, "root")
	overrideStr(&p.Nebula.Password, "NEBULA_PASSWORD")
	defaultStr(&p.Nebula.Password, "nebula")
	overrideStr(&p.Nebula.Space, "NEBULA_SPACE")
	defaultStr(&p.Nebula.Space, "common")
	if p.SlowSqlTimeCostThreshold <= 0 {
		p.SlowSqlTimeCostThreshold = 50
	}
	if p.FrontendTraceSessionIdLimit <= 0 {
		p.FrontendTraceSessionIdLimit = 200
	}
}

func overrideStr(target *string, envKey string) {
	if v := strings.TrimSpace(os.Getenv(envKey)); v != "" {
		*target = v
	}
}

func defaultStr(target *string, fallback string) {
	if strings.TrimSpace(*target) == "" {
		*target = fallback
	}
}

func overrideInt(target *int, envKey string, fallback int) {
	if v := strings.TrimSpace(os.Getenv(envKey)); v != "" {
		if parsed, err := strconv.Atoi(v); err == nil {
			*target = parsed
			return
		}
	}
	if *target <= 0 {
		*target = fallback
	}
}

func GetOutboundIP() net.IP {
	conn, err := net.Dial("udp", "223.5.5.5:80")
	if err != nil {
		return []byte{}
	}
	defer conn.Close()
	return conn.LocalAddr().(*net.UDPAddr).IP
}

func (mc *MetricRegistryConfig) GetMetricMaskOffLabelMap() map[string]any {
	if mc.MetricMaskOffLabels == "" {
		return map[string]any{}
	}
	labels := strings.Split(mc.MetricMaskOffLabels, ",")
	labelMap := map[string]any{}
	for _, label := range labels {
		if label != "" {
			labelMap[label] = nil
		}
	}
	return labelMap
}
