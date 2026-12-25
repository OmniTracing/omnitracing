package coordinatorprovider

// 本文件承接原 opentelemetry-agent-collector/confmap/provider/fileprovider 的二开逻辑。
//
// 背景（方案 §3.1）：自研 fileprovider 与上游 fileprovider 的差异只有"启动期把运行态
// 信息注入配置"，与 coordinatorprovider 职责同源，因此按计划合并到此处，删除自研
// fileprovider、改用上游实现。
//
// 注入内容：
//  1. processors.retroactive_sampling.services        = 逗号拼接的服务名
//  2. processors.retroactive_sampling.policies[*].app_name = 每个服务 × 每条策略展开
//  3. service.telemetry.resource.service.name / service.namespace
//  4. service.telemetry.resource.*                    = OTEL_RESOURCE_ATTRIBUTES 里的键值
//
// 注意：原有实现里有若干 `x.(map[string]interface{})` 无保护断言，配置形状不符会 panic。
// 迁移期保持等价行为（Q4 不改逻辑），仅把 4 处必然 panic 的断言改为返回值错误，
// 避免 agent 侧因配置笔误整机崩溃。

import (
	"flag"
	"fmt"
	"os"
	"strings"

	"go.opentelemetry.io/collector/featuregate"
	"gopkg.in/yaml.v3"
)

const (
	OsEnvAppNameKey             = "APP_NAME"
	OTEL_ENV                    = "OTEL_ENV"
	OTEL_RESOURCE_ATTRIBUTES    = "OTEL_RESOURCE_ATTRIBUTES"
	servicesFlag                = "services"
)

var (
	services        []string
	ServiceVar      string
	servicesFlagSet *flag.FlagSet
	// Namespace 环境参数，默认 uat（与内部惯例一致）
	Namespace = "uat"
)

// Flags 注册 --services 启动参数。
func Flags(reg *featuregate.Registry) *flag.FlagSet {
	servicesFlagSet = new(flag.FlagSet)
	servicesFlagSet.String(servicesFlag, "", "Which service data does the collector collect,eg:service1,service2")
	reg.RegisterFlags(servicesFlagSet)
	return servicesFlagSet
}

// InitRuntimeInfo 在 provider 构造期调用：解析 --services / APP_NAME / OTEL_ENV。
// 原先由自研 fileprovider 的 newProvider 完成。
func InitRuntimeInfo() {
	if servicesFlagSet != nil {
		if f := servicesFlagSet.Lookup(servicesFlag); f != nil {
			ServiceVar = f.Value.String()
		}
	}

	services = make([]string, 0, 1)
	appName := os.Getenv(OsEnvAppNameKey)
	if ServiceVar == "" {
		services = append(services, appName)
	} else {
		for _, service := range strings.Split(ServiceVar, ",") {
			if s := strings.TrimSpace(service); s != "" {
				services = append(services, s)
			}
		}
	}

	if ns := os.Getenv(OTEL_ENV); ns != "" {
		Namespace = ns
	}
}

func GetServices() []string { return services }

func GetNamespace() string { return Namespace }

// GetEnvResourceAttributes 解析 OTEL_RESOURCE_ATTRIBUTES（形如 k1=v1,k2=v2）。
func GetEnvResourceAttributes() map[string]string {
	raw := os.Getenv(OTEL_RESOURCE_ATTRIBUTES)
	if raw == "" {
		return nil
	}
	res := make(map[string]string)
	for _, kv := range strings.Split(raw, ",") {
		kv = strings.TrimSpace(kv)
		if kv == "" {
			continue
		}
		parts := strings.SplitN(kv, "=", 2)
		if len(parts) != 2 {
			continue
		}
		res[parts[0]] = parts[1]
	}
	return res
}

// AppendSamplePolicyAppNameAndResourceAttr 把运行态信息注入 collector 配置。
// 与原 fileprovider 的同名函数行为一致。
func AppendSamplePolicyAppNameAndResourceAttr(content []byte) ([]byte, error) {
	var data map[string]interface{}
	if err := yaml.Unmarshal(content, &data); err != nil {
		return nil, err
	}

	servicesJoin := strings.Join(GetServices(), ",")

	// ---- retroactive_sampling: 注入 services 与逐服务展开的 policies ----
	if processorsCfg, ok := data["processors"].(map[string]interface{}); ok {
		if retroactiveSamplingCfg, ok := processorsCfg["retroactive_sampling"]; ok {
			retroactive, ok := retroactiveSamplingCfg.(map[string]interface{})
			if !ok {
				return nil, fmt.Errorf("processors.retroactive_sampling 必须是 map，实际为 %T", retroactiveSamplingCfg)
			}
			retroactive["services"] = servicesJoin

			appPolicies := make([]interface{}, 0)
			if policiesConfig, ok := retroactive["policies"]; ok && policiesConfig != nil {
				policies, ok := policiesConfig.([]interface{})
				if !ok {
					return nil, fmt.Errorf("retroactive_sampling.policies 必须是数组，实际为 %T", policiesConfig)
				}
				for _, service := range GetServices() {
					for _, p := range policies {
						policy, ok := p.(map[string]interface{})
						if !ok {
							return nil, fmt.Errorf("retroactive_sampling.policies[] 元素必须是 map，实际为 %T", p)
						}
						newPolicy := make(map[string]interface{}, len(policy)+1)
						newPolicy["app_name"] = service
						for k, v := range policy {
							newPolicy[k] = v
						}
						appPolicies = append(appPolicies, newPolicy)
					}
				}
			}
			retroactive["policies"] = appPolicies
		}
	}

	// ---- telemetry.resource: 注入 service.name / namespace / 环境变量标签 ----
	resourceAttributesMap := GetEnvResourceAttributes()
	if serviceCfg, ok := data["service"].(map[string]interface{}); ok {
		if telemetryCfg, ok := serviceCfg["telemetry"].(map[string]interface{}); ok {
			resourceCfg, ok := telemetryCfg["resource"].(map[string]interface{})
			if !ok {
				resourceCfg = make(map[string]interface{})
				telemetryCfg["resource"] = resourceCfg
			}
			resourceCfg["service.name"] = servicesJoin
			resourceCfg["service.namespace"] = GetNamespace()
			// OTEL_RESOURCE_ATTRIBUTES 只影响"收到的"数据标签，对 collector 自身指标无效，
			// 因此需显式并入配置 resource。
			for k, v := range resourceAttributesMap {
				resourceCfg[k] = v
			}
		}
	}

	return yaml.Marshal(data)
}
