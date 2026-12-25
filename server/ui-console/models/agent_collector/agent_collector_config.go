package agent_collector

import (
	"context"
	"fmt"

	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/storage"
	"github.com/toolkits/pkg/logger"
	"gopkg.in/yaml.v3"
	"strconv"
	"time"
)

const (
	DynamicConfig                  string = "dynamic"
	StaticConfig                   string = "static"
	ActiveDynamicConfig            string = "active_dynamic"
	ActiveDefaultDynamicConfig     string = "active_default"
	DraftDynamicConfig             string = "draft_at_dynamic"
	AgentCollectorDefaultConfigKey string = "collector:default:config"
	NamespaceUat                   string = "uat"
	NamespaceProd                  string = "prod"
	NamespacePre                   string = "pre"
	NamespaceGrey                  string = "grey"
)

type AgentCollectorConfig struct {
	Id            int64     `json:"id" gorm:"primary_key"`
	ServiceName   string    `json:"service_name" gorm:"service_name"`
	ConfigContent string    `json:"config_content" gorm:"config_content"`
	ConfigType    string    `json:"config_type" gorm:"config_type"`
	Version       int64     `json:"-" gorm:"version"`
	VersionStr    string    `json:"version" gorm:"-"`
	Namespace     string    `json:"namespace" gorm:"namespace"`
	ReloadUpdate  bool      `json:"reload_update" gorm:"reload_update"`
	Modifier      string    `json:"modifier" gorm:"modifier"`
	CreateAt      time.Time `json:"create_at" gorm:"default:CURRENT_TIMESTAMP"`
	UpdateAt      time.Time `json:"update_at" gorm:"default:CURRENT_TIMESTAMP"`
}

var AgentCollectorRedisConfigKeyPrefix = "collector:config:"

func (cc *AgentCollectorConfig) TableName() string {
	return "agent_collector_config"
}

func (cc *AgentCollectorConfig) SetVersion() {
	cc.VersionStr = fmt.Sprintf("V%d", cc.Version)
}

func (cc *AgentCollectorConfig) Verify() error {
	if cc.ServiceName == "" {
		return fmt.Errorf("serviceName is empty")
	}
	if cc.ConfigType == "" {
		return fmt.Errorf("configType is empty")
	}
	if cc.ConfigType != DynamicConfig && cc.ConfigType != StaticConfig && cc.ConfigType != ActiveDynamicConfig {
		return fmt.Errorf("configType is invalid, must dynamic or static")
	}
	if cc.ConfigContent == "" {
		return fmt.Errorf("ConfigContent is empty")
	}
	if cc.Namespace == "" {
		return fmt.Errorf("namespace is empty")
	}
	if cc.Namespace != NamespaceUat && cc.Namespace != NamespaceProd && cc.Namespace != NamespacePre && cc.Namespace != NamespaceGrey {
		return fmt.Errorf("namespace is invalid, must be 'uat', 'prod' , 'grey' or 'pre'")
	}
	if cc.ConfigType != ActiveDynamicConfig {
		if err := CheckYAMLSyntax(cc.ConfigContent); err != nil {
			return fmt.Errorf("yaml语法错误, err : " + err.Error())
		}
	}
	if cc.Modifier == "" {
		return fmt.Errorf("modifier is empty")
	}
	return nil
}

// Add 版本号通过查库最新版本号+1 暂时不考虑并发情况,需要加分布式锁
func (cc *AgentCollectorConfig) Add(ctx *ctx.Context) error {
	if err := cc.Verify(); err != nil {
		return err
	}

	// 获取最新版本号
	lastCfg, err := AgentCollectorConfigGetLast(ctx, cc.ServiceName, cc.ConfigType, cc.Namespace)
	if err != nil {
		return err
	}

	lastVersion := int64(1)
	if lastCfg != nil {
		lastVersion = lastCfg.Version + 1
	}
	cc.Version = lastVersion

	now := time.Now()
	cc.CreateAt = now
	cc.UpdateAt = now
	return models.Insert(ctx, cc)
}

// UpdateFields 只更新指定字段，不更新版本号
// 按 service_name、namespace、config_type 条件，更新最新的一条记录
func (cc *AgentCollectorConfig) UpdateFields(ctx *ctx.Context, fields map[string]interface{}) error {
	lstAgent, err := AgentCollectorConfigGetLast(ctx, cc.ServiceName, cc.ConfigType, cc.Namespace)
	if err != nil {
		return err
	}
	if lstAgent == nil {
		return fmt.Errorf("no record found for service_name=%s, config_type=%s, namespace=%s", cc.ServiceName, cc.ConfigType, cc.Namespace)
	}

	fields["update_at"] = time.Now()
	return models.DB(ctx).Model(&AgentCollectorConfig{}).Where("id = ?", lstAgent.Id).Updates(fields).Error
}

func AgentCollectorConfigGets(ctx *ctx.Context, serviceName string, configType string, namespace string) ([]*AgentCollectorConfig, error) {
	var lst []*AgentCollectorConfig

	err := models.DB(ctx).Where("service_name = ? and config_type = ? and namespace = ?", serviceName, configType, namespace).Order("id DESC").Find(&lst).Error

	if err != nil {
		return nil, err
	}

	return lst, nil
}

func AgentCollectorConfigGetLast(ctx *ctx.Context, serviceName string, configType string, namespace string) (*AgentCollectorConfig, error) {
	lst, err := AgentCollectorConfigGets(ctx, serviceName, configType, namespace)
	if err != nil {
		return nil, err
	}
	if len(lst) == 0 {
		return nil, nil
	}

	return lst[0], nil
}

// CheckYAMLSyntax 检查配置yaml语法是否错误
func CheckYAMLSyntax(input string) error {
	var yamlData interface{}
	err := yaml.Unmarshal([]byte(input), &yamlData)
	if err != nil {
		return err
	}
	return nil
}

type AgentCollectorConfigRedisStore struct {
	CoordRedis           storage.Redis
	DynamicDefaultConfig string
	StaticDefaultConfig  string
}

var redisStore *AgentCollectorConfigRedisStore = nil

func InitAgentCollectorConfigRedisStore(coordRedis storage.Redis, dynamicConfig string, staticConfig string) {
	redisStore = &AgentCollectorConfigRedisStore{
		CoordRedis:           coordRedis,
		DynamicDefaultConfig: dynamicConfig,
		StaticDefaultConfig:  staticConfig,
	}
	// Initial static/dynamic collector defaults are loaded from TOML/env at startup.
}

func UpdateAgentCollectorDefaultConfig(dynamicConfig string, staticConfig string) {
	if dynamicConfig == "" {
		logger.Errorf("DynamicConfig is empty")
		return
	}

	err := CheckYAMLSyntax(dynamicConfig)
	if err != nil {
		logger.Errorf("DynamicConfig syntax error, %s", err.Error())
		return
	}
	redisStore.DynamicDefaultConfig = dynamicConfig

	if staticConfig == "" {
		logger.Errorf("staticConfig is empty")
		return
	}
	err = CheckYAMLSyntax(staticConfig)
	if err != nil {
		logger.Errorf("StaticConfig syntax error, %s", err.Error())
		return
	}
	redisStore.StaticDefaultConfig = staticConfig

	// 从Redis中获取当前动态配置的默认版本号，并+1
	versionStr, err := redisStore.CoordRedis.HGet(context.Background(), AgentCollectorDefaultConfigKey, "dynamicVersion").Result()
	if err != nil {
		logger.Errorf("Get dynamicVersion from redis error, %s", err.Error())
		return
	}
	v, parseErr := strconv.ParseInt(versionStr, 10, 64)
	if parseErr != nil {
		logger.Errorf("Parse dynamicVersion from redis error, %s", parseErr.Error())
		return
	}

	UpdateRedisAgentCollectorConfig(AgentCollectorDefaultConfigKey,
		redisStore.DynamicDefaultConfig, v+1, redisStore.StaticDefaultConfig, 1, false)
}

func UpdateRedisAgentCollectorConfig(key string, dynamicConfig string, dynamicVersion int64, staticConfig string, staticVersion int64, reloadUpdate bool) {
	redisConfig := make(map[string]interface{})
	if dynamicConfig != "" {
		redisConfig["dynamicConfig"] = dynamicConfig
		redisConfig["dynamicVersion"] = dynamicVersion
	}

	if staticConfig != "" {
		redisConfig["staticConfig"] = staticConfig
		redisConfig["staticVersion"] = staticVersion
	}

	redisConfig["reloadUpdate"] = fmt.Sprintf("%t", reloadUpdate)
	redisStore.CoordRedis.HSet(context.Background(), key, redisConfig)
}

func GetAgentCollectorDefaultDynamicConfig() string {
	return redisStore.DynamicDefaultConfig
}

func GetAgentCollectorDefaultStaticConfig() string {
	return redisStore.StaticDefaultConfig
}

// UpdateAgentConfig 添加动态策略配置
func UpdateAgentConfig(ctx *ctx.Context, agentCollectorConfig *AgentCollectorConfig) error {
	err := agentCollectorConfig.Add(ctx)
	if err != nil {
		return err
	}

	// 获取id,并获取最新静态配置，更新到redis
	var configTypeMap = make(map[string]*AgentCollectorConfig)
	configTypeMap[agentCollectorConfig.ConfigType] = agentCollectorConfig

	if configTypeMap[StaticConfig] == nil {
		staticConfig, err := AgentCollectorConfigGetLast(ctx, agentCollectorConfig.ServiceName, StaticConfig, agentCollectorConfig.Namespace)
		if err != nil {
			return err
		}
		configTypeMap[StaticConfig] = staticConfig
	} else {
		dynamicConfig, err := AgentCollectorConfigGetLast(ctx, agentCollectorConfig.ServiceName, DynamicConfig, agentCollectorConfig.Namespace)
		if err != nil {
			return err
		}
		configTypeMap[DynamicConfig] = dynamicConfig
	}

	dynamicConfig := ""
	dynamicVersion := int64(1)
	if configTypeMap[DynamicConfig] != nil {
		dynamicConfig = configTypeMap[DynamicConfig].ConfigContent
		dynamicVersion = configTypeMap[DynamicConfig].Version
	}
	staticConfig := ""
	staticVersion := int64(1)
	if configTypeMap[StaticConfig] != nil {
		staticConfig = configTypeMap[StaticConfig].ConfigContent
		staticVersion = configTypeMap[StaticConfig].Version
	}

	redisKey := fmt.Sprintf("%s%s:%s", AgentCollectorRedisConfigKeyPrefix, agentCollectorConfig.ServiceName, agentCollectorConfig.Namespace)
	UpdateRedisAgentCollectorConfig(redisKey,
		dynamicConfig, dynamicVersion, staticConfig, staticVersion, agentCollectorConfig.ReloadUpdate)
	return nil
}

type TraceAgentMonitorQueryQl struct {
	Title   string `json:"title"`
	QueryQL string `json:"queryQL"`
	Unit    string `json:"unit"`
}
