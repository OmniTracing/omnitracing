package service

import (
	"context"
	pb "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/data"
	"fmt"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/redis/go-redis/v9"
	"gopkg.in/yaml.v3"
	"strconv"
)

var CollectKeyPrefix = "collector:config:"

type ConfigType string

const (
	DynamicConfig           ConfigType = "dynamic"
	StaticConfig            ConfigType = "static"
	DefaultCollectorConfKey string     = "collector:default:config"
	DefaultDynamicVersion   string     = "dynamicVersion"
)

type AgentCollectorConfigService struct {
	redisClient redis.UniversalClient

	pb.UnimplementedAgentCollectorConfigServer
}

type AppConfig struct {
	appName            string
	version            int32
	configType         ConfigType
	config             []byte
	reloadUpdate       bool
	dynamicFirstUpdate bool
}

func NewAgentCollectorConfigService(bc *conf.Application) *AgentCollectorConfigService {
	return &AgentCollectorConfigService{
		redisClient: data.NewRedisClient(bc.Data.Redis),
	}
}

func (s *AgentCollectorConfigService) GetConfig(ctx context.Context, req *pb.AgentCollectorConfigRequest) (*pb.AgentCollectorConfigResponse, error) {
	dynamicUpdate := false
	allAppPolicy := make([]interface{}, 0)
	for _, scv := range req.ServiceConfigVersions {
		var dynamicAppConfig *AppConfig
		// 获取动态配置
		dynamicAppConfig = s.checkAndGetLastConfig(ctx, scv.GetServicesName(), DynamicConfig, scv.GetDVersion(), req.UpdateStaticConfig, scv.GetNamespace())
		allAppPolicy = append(allAppPolicy, appendPolicyAppName(yamlUnmarshal(dynamicAppConfig.config), scv.GetServicesName())...)
		if dynamicAppConfig.dynamicFirstUpdate || (dynamicAppConfig.version > scv.GetDVersion() && len(dynamicAppConfig.config) > 0) {
			dynamicUpdate = true
			scv.DVersion = dynamicAppConfig.version
		}
	}
	if !dynamicUpdate {
		// 动态配置没有更新
		allAppPolicy = nil
	}

	staticAppConfig := &AppConfig{
		config: nil,
	}
	// 静态配置更新只适用于单个服务collector
	if req.GetUpdateStaticConfig() && len(req.ServiceConfigVersions) == 1 {
		scv := req.ServiceConfigVersions[0]
		staticAppConfig = s.checkAndGetLastConfig(ctx, scv.GetServicesName(), StaticConfig, scv.GetSVersion(), req.UpdateStaticConfig, scv.GetNamespace())
		// 静态配置立即更新，直接返回, version为0则表示刚启动，此时不reload，静态配置需要返回
		if staticAppConfig.reloadUpdate && scv.GetSVersion() > 0 {
			return &pb.AgentCollectorConfigResponse{
				ServiceConfigVersion: req.GetServiceConfigVersions(),
				Config:               nil,
				ReloadUpdate:         true,
			}, nil
		}
		// 静态配置，没有立即更新的情况下默认都不更新，只更新版本号
		if scv.GetSVersion() >= 0 {
			staticAppConfig.config = nil
		}
		scv.SVersion = staticAppConfig.version
	}

	// 合并静态动态配置为完整yaml配置
	yamlConfMap := mergeDynamicToStaticConfig(staticAppConfig.config, allAppPolicy)

	var lastConfig []byte
	if yamlConfMap != nil {
		var err error
		lastConfig, err = yaml.Marshal(yamlConfMap)
		if err != nil {
			log.Error("yaml marshal yamlConfMap err, err:", err.Error())
		}
		log.Info(fmt.Sprintf("config update, req:%s, last config : %s, ", req.GetServiceConfigVersions(), lastConfig))
	}

	return &pb.AgentCollectorConfigResponse{
		ServiceConfigVersion: req.GetServiceConfigVersions(),
		Config:               lastConfig,
		ReloadUpdate:         false,
	}, nil
}

// 返回服务对于类型配置类型的配置和版本信息，除非配置不存在，返回配置为nil
func (s *AgentCollectorConfigService) checkAndGetLastConfig(_ context.Context, appName string, configType ConfigType, version int32, updateStaticConfig bool, namespace string) *AppConfig {
	appConfig := &AppConfig{
		appName:      appName,
		version:      version,
		configType:   configType,
		config:       nil,
		reloadUpdate: false,
	}
	result, err := s.getRedisConfig(context.Background(), fmt.Sprintf("%s%s:%s", CollectKeyPrefix, appName, namespace), configType, version, updateStaticConfig)
	if err != nil {
		log.Warnf("Failed to get last config, appName: %s, err : %s ", appName, err)
		return appConfig
	}

	if result[0] == "" {
		// 最新版本为空，说明不存在配置，使用本地的默认文件配置
		return appConfig
	}

	versionInt, err := strconv.Atoi(result[0].(string))
	if err != nil {
		log.Errorf("Failed to get int version from redis, appName: %s, err : %s", appName, err)
		return appConfig
	}
	reloadUpdate, err := strconv.ParseBool(result[2].(string))
	if err != nil {
		log.Errorf("Failed to get bool reloadUpdate from redis, appName: %s, err : %s", appName, err)
		return appConfig
	}

	appConfig.version = int32(versionInt)
	appConfig.reloadUpdate = reloadUpdate
	if result[1] != nil {
		appConfig.config = []byte(result[1].(string))
	}
	if len(result) == 4 && result[3] != nil {
		appConfig.dynamicFirstUpdate = result[3].(bool)
	}
	return appConfig
}

func (s *AgentCollectorConfigService) getRedisConfig(ctx context.Context, key string, configType ConfigType, oldVersion int32, updateStaticConfig bool) ([]interface{}, error) {
	configField := fmt.Sprintf("%sConfig", configType)
	versionField := fmt.Sprintf("%sVersion", configType)

	reloadUpdateStr := "false"

	confMap, err := s.redisClient.HGetAll(ctx, key).Result()
	if err != nil {
		log.Errorf("Failed to get last config, err : %s, key: %s", err, key)
		return nil, err
	}

	if len(confMap) == 0 || confMap[configField] == "" || confMap[versionField] == "" {
		// 配置为空，获取默认配置
		defaultConfMap, err := s.redisClient.HGetAll(ctx, DefaultCollectorConfKey).Result()
		if err != nil {
			log.Errorf("Failed to get default config, err : %s, key: %s", err, key)
			return nil, err
		}
		if len(defaultConfMap) == 0 || defaultConfMap[configField] == "" || defaultConfMap[versionField] == "" {
			log.Warnf("Default config is empty, appName: %s", key)
			return []interface{}{"", "", reloadUpdateStr}, nil
		} else {
			// 默认配置版本为0，后续第一个版本的配置才能正常更新
			//defaultConfMap[versionField] = "0"
			return []interface{}{defaultConfMap[versionField], defaultConfMap[configField], reloadUpdateStr}, nil
		}
	}
	versionInt, err := strconv.Atoi(confMap[versionField])
	if err != nil {
		log.Error("Failed to get int version from redis, err : ", err)
		return nil, err
	}

	serviceUpdateFirst := false
	// 动态配置中，如果服务版本为1，说明第一次配置，并且传递的版本号大于当前版本号，说明是默认版本号，则需要更新配置为服务配置
	if configType == DynamicConfig && versionInt == 1 && versionInt < int(oldVersion) {
		defaultDynamicVersion, err := s.redisClient.HGet(ctx, DefaultCollectorConfKey, DefaultDynamicVersion).Result()
		if err != nil {
			log.Errorf("Failed to get default dynamic version, err : %s, key: %s", err, key)
			return nil, err
		}
		defaultDynamicVersionInt, err := strconv.Atoi(defaultDynamicVersion)
		if err != nil {
			log.Error("Failed to get int default dynamic version from redis, err : ", err)
			return nil, err
		}
		// 确认是默认版本号
		if defaultDynamicVersionInt == int(oldVersion) {
			serviceUpdateFirst = true
		}
	}

	if int32(versionInt) > oldVersion && configType == StaticConfig && updateStaticConfig {
		return []interface{}{confMap[versionField], confMap[configField], confMap["reloadUpdate"]}, nil
	} else {
		return []interface{}{confMap[versionField], confMap[configField], reloadUpdateStr, serviceUpdateFirst}, nil
	}
}

func yamlUnmarshal(content []byte) []interface{} {
	if len(content) == 0 {
		return []interface{}{}
	}

	var yamlData map[string]interface{}
	err := yaml.Unmarshal(content, &yamlData)
	if err != nil {
		log.Error("Failed to unmarshal yaml, err : ", err)
		return []interface{}{}
	}
	return yamlData["policies"].([]interface{})
}

func appendPolicyAppName(policiesConfig []interface{}, serviceName string) []interface{} {
	for _, p := range policiesConfig {
		policy := p.(map[string]interface{})
		policy["app_name"] = serviceName
	}
	return policiesConfig
}

func mergeDynamicToStaticConfig(staticConfig []byte, policies []interface{}) map[string]interface{} {
	if staticConfig == nil && policies == nil {
		return nil
	}

	intactConfigMap := make(map[string]interface{})
	if staticConfig != nil {
		err := yaml.Unmarshal(staticConfig, &intactConfigMap)
		if err != nil {
			log.Error("Failed to unmarshal static config, err : ", err)
			return nil
		}
		processorsMap := intactConfigMap["processors"].(map[string]interface{})
		retroactiveMap := processorsMap["retroactive_sampling"].(map[string]interface{})
		retroactiveMap["policies"] = policies
	} else {
		processorsMap := make(map[string]interface{})
		retroactiveMap := make(map[string]interface{})
		retroactiveMap["policies"] = policies
		processorsMap["retroactive_sampling"] = retroactiveMap
		intactConfigMap["processors"] = processorsMap
	}

	return intactConfigMap
}
