package agent_collector

import (
	"encoding/json"
	"errors"
	"fmt"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/toolkits/pkg/logger"
	"gopkg.in/yaml.v3"
	"strings"
)

// SamplingPolicyType 采样策略类型枚举
type SamplingPolicyType string

const (
	SamplingPolicyTypeProbability     SamplingPolicyType = "probabilistic"
	SamplingPolicyTypeLatency         SamplingPolicyType = "latency"
	SamplingPolicyTypeStringAttribute SamplingPolicyType = "string_attribute"
	SamplingPolicyTypeStatusCode      SamplingPolicyType = "status_code"
	SamplingPolicyOttlCondition       SamplingPolicyType = "ottl_condition"
	SamplingPolicyAnd                 SamplingPolicyType = "and"
	SamplingPolicyRateGuarantee       SamplingPolicyType = "rate_guarantee"
)

// PolicyScope 策略作用域
type PolicyScope string

const (
	PolicyScopeDefault PolicyScope = "default" // 默认策略，对所有服务生效
	PolicyScopeService PolicyScope = "service" // 服务策略，针对特定target生效
)

type SamplingPolicyStatus string

const (
	PolicyActive   SamplingPolicyStatus = "active"   // 生效中
	PolicyDisabled SamplingPolicyStatus = "disabled" // 已禁用
	PolicyPending  SamplingPolicyStatus = "pending"  // 待生效
	PolicyExpired  SamplingPolicyStatus = "expired"  // 已过期
)

// SamplingPolicy 采样策略基类接口
type SamplingPolicy interface {
	// GetType 返回策略类型
	GetType() SamplingPolicyType

	// GetName 返回策略名称
	GetName() string

	// GenDescription 生成并返回策略描述
	GenDescription() string

	// GetStatus 获取策略具体状态
	GetStatus() SamplingPolicyStatus

	SetStatus()

	// Validate 验证策略参数是否有效
	Validate(scope string) error

	// ToYAML 将策略转换为YAML格式
	ToYAML() (string, error)

	// FromYAML 从YAML格式解析策略
	FromYAML(yamlContent string) error

	// FromJSON 从JSON格式解析策略
	FromJSON(jsonContent string) error

	// 根据配置时间范围激活策略
	active(ctx *ctx.Context, targetId, namespace string) error

	setScope()
}

func InitActivePolicyScheduleJob(ctx *ctx.Context) {
	agentConfig, err := GetAllServiceLastPolicy(ctx)
	if err != nil {
		logger.Errorf("init active policy schedule job failed: %v", err)
		return
	}
	if len(agentConfig) == 0 {
		return
	}

	for _, config := range agentConfig {
		polices, err := JSONToPolicies(config.ConfigContent)
		if err != nil {
			logger.Errorf("init active policy, JSONToPolicies fail: %v", err)
			continue
		}
		for _, police := range polices {
			if err := police.active(ctx, config.ServiceName, config.Namespace); err != nil {
				logger.Errorf("init active policy, active fail: %v", err)
				continue
			}
		}
	}
}

func GetDefaultPolicy(ctx *ctx.Context) ([]SamplingPolicy, error) {
	var agentCollectorConfig AgentCollectorConfig
	err := models.DB(ctx).Where("config_type = ?", ActiveDefaultDynamicConfig).Order("id DESC").Limit(1).Find(&agentCollectorConfig).Error
	if err != nil {
		return nil, err
	}
	if agentCollectorConfig.Id == 0 || strings.TrimSpace(agentCollectorConfig.ConfigContent) == "" {
		return []SamplingPolicy{}, nil
	}
	policies, err := JSONToPolicies(agentCollectorConfig.ConfigContent)
	if err != nil {
		return nil, err
	}

	return policies, nil
}

func GetAllServiceLastPolicy(ctx *ctx.Context) ([]*AgentCollectorConfig, error) {
	// 获取每个服务最新的一条配置（按 service_name 分组取最大 id）
	var configs []*AgentCollectorConfig
	subQuery := models.DB(ctx).Model(&AgentCollectorConfig{}).
		Select("MAX(id)").
		Where("config_type = ?", ActiveDynamicConfig).
		Group("service_name")

	err := models.DB(ctx).Where("id IN (?)", subQuery).Find(&configs).Error
	if err != nil {
		return nil, err
	}

	return configs, nil
}

func GetSamplingPolicy(ctx *ctx.Context, scope, namespace, targetId string) ([]SamplingPolicy, error) {
	defaultPolicy, err := GetDefaultPolicy(ctx)
	if err != nil {
		return nil, err
	}

	if scope == string(PolicyScopeDefault) {
		return defaultPolicy, nil
	}

	if namespace == "" || targetId == "" {
		return nil, errors.New("namespace and target_id cannot be empty")
	}

	config, err := AgentCollectorConfigGetLast(ctx, targetId, ActiveDynamicConfig, namespace)
	if err != nil {
		return nil, err
	}

	policies := make([]SamplingPolicy, 0)
	if config != nil {
		policies, err = JSONToPolicies(config.ConfigContent)
		if err != nil {
			return nil, err
		}
	}

	policies = append(policies, defaultPolicy...)

	return policies, nil
}

func ListSamplingPolicyRecord(ctx *ctx.Context, namespace, targetId string, pageNo, pageSize int) ([]*AgentCollectorConfig, int64, error) {
	session := models.DB(ctx).Model(&AgentCollectorConfig{}).
		Where("config_type = ? and namespace = ?", ActiveDynamicConfig, namespace)
	if targetId != "" {
		session = session.Where("service_name = ?", targetId)
	}
	var cnt int64
	if err := session.Count(&cnt).Error; err != nil {
		return nil, 0, err
	}
	var lst []*AgentCollectorConfig
	err := session.Order("id DESC").Limit(pageSize).Offset((pageNo - 1) * pageSize).Find(&lst).Error
	return lst, cnt, err
}

// PoliciesToYAMLArray 将SamplingPolicy切片转换为YAML数组格式
func PoliciesToYAMLArray(policies []SamplingPolicy) (string, error) {
	if len(policies) == 0 {
		return "policies: []", nil
	}

	var sb strings.Builder
	sb.WriteString("policies:\n")
	for _, policy := range policies {
		yamlStr, err := policy.ToYAML()
		if err != nil {
			return "", fmt.Errorf("failed to get YAML from policy: %v", err)
		}

		// 标准 YAML 列表格式：第一行加 "- "，后续行缩进两个空格
		lines := strings.Split(strings.TrimSpace(yamlStr), "\n")
		for i, line := range lines {
			if i == 0 {
				sb.WriteString("  - " + line + "\n")
			} else {
				sb.WriteString("    " + line + "\n")
			}
		}
	}

	return sb.String(), nil
}

// YAMLToPoliciesArray 将 PoliciesToYAMLArray 序列化的 YAML 字符串解析回 SamplingPolicy 切片
func YAMLToPoliciesArray(yamlStr string) ([]SamplingPolicy, error) {
	trimmed := strings.TrimSpace(yamlStr)
	if trimmed == "" || trimmed == "policies: []" {
		return []SamplingPolicy{}, nil
	}

	// 解析顶层结构，获取 policies 列表
	var root struct {
		Policies []map[string]interface{} `yaml:"policies"`
	}
	if err := yaml.Unmarshal([]byte(yamlStr), &root); err != nil {
		return nil, fmt.Errorf("failed to unmarshal YAML to raw policies: %v", err)
	}

	policies := make([]SamplingPolicy, 0, len(root.Policies))
	for _, rawPolicy := range root.Policies {
		// 获取策略类型
		typeVal, ok := rawPolicy["type"]
		if !ok {
			return nil, fmt.Errorf("policy type field is missing")
		}
		typeStr, ok := typeVal.(string)
		if !ok {
			return nil, fmt.Errorf("policy type is not a string")
		}

		// 根据类型创建对应策略实例
		var policy SamplingPolicy
		switch SamplingPolicyType(typeStr) {
		case SamplingPolicyTypeProbability:
			policy = &ProbabilitySamplingPolicy{}
		case SamplingPolicyTypeLatency:
			policy = &LatencySamplingPolicy{}
		case SamplingPolicyTypeStringAttribute:
			policy = &StringAttributeSamplingPolicy{}
		case SamplingPolicyTypeStatusCode:
			policy = &StatusCodeSamplingPolicy{}
		case SamplingPolicyOttlCondition:
			policy = &OttlSamplingPolicy{}
		case SamplingPolicyAnd:
			policy = &AndSamplingPolicy{}
		case SamplingPolicyRateGuarantee:
			policy = &RateGuaranteeSamplingPolicy{}
		default:
			return nil, fmt.Errorf("unknown policy type: %s", typeStr)
		}

		// 将当前策略的 map 重新序列化为 YAML，再用 FromYAML 解析
		policyYAML, err := yaml.Marshal(rawPolicy)
		if err != nil {
			return nil, fmt.Errorf("failed to marshal policy to YAML: %v", err)
		}
		if err := policy.FromYAML(string(policyYAML)); err != nil {
			return nil, fmt.Errorf("failed to parse policy from YAML: %v", err)
		}

		policies = append(policies, policy)
	}

	return policies, nil
}

// PoliciesToJSONArray 将SamplingPolicy切片转换为JSON数组格式
func PoliciesToJSONArray(policies []SamplingPolicy) (string, error) {
	if len(policies) == 0 {
		return "[]", nil
	}

	// 将策略切片直接序列化为JSON数组
	jsonBytes, err := json.MarshalIndent(policies, "", "  ")
	if err != nil {
		return "", fmt.Errorf("failed to marshal policies to JSON: %v", err)
	}

	return string(jsonBytes), nil
}

// JSONToPolicies 将JSON数组字符串解析回SamplingPolicy切片
func JSONToPolicies(jsonStr string) ([]SamplingPolicy, error) {
	if strings.TrimSpace(jsonStr) == "[]" || strings.TrimSpace(jsonStr) == "" {
		return []SamplingPolicy{}, nil
	}

	// 首先解析为[]map[string]interface{}来获取每个策略的类型
	var rawPolicies []map[string]interface{}
	if err := json.Unmarshal([]byte(jsonStr), &rawPolicies); err != nil {
		return nil, fmt.Errorf("failed to unmarshal JSON to raw policies: %v", err)
	}

	policies := make([]SamplingPolicy, 0, len(rawPolicies))

	for _, rawPolicy := range rawPolicies {
		// 获取策略类型
		typeStr, ok := rawPolicy["type"].(string)
		if !ok {
			return nil, fmt.Errorf("policy type is missing or invalid")
		}

		policyType := SamplingPolicyType(typeStr)

		// 根据类型创建对应的策略实例
		var policy SamplingPolicy
		// 新添加的类型要在这里添加反序列化
		switch policyType {
		case SamplingPolicyTypeProbability:
			policy = &ProbabilitySamplingPolicy{}
		case SamplingPolicyTypeLatency:
			policy = &LatencySamplingPolicy{}
		case SamplingPolicyTypeStringAttribute:
			policy = &StringAttributeSamplingPolicy{}
		case SamplingPolicyTypeStatusCode:
			policy = &StatusCodeSamplingPolicy{}
		case SamplingPolicyOttlCondition:
			policy = &OttlSamplingPolicy{}
		case SamplingPolicyAnd:
			policy = &AndSamplingPolicy{}
		case SamplingPolicyRateGuarantee:
			policy = &RateGuaranteeSamplingPolicy{}
		default:
			return nil, fmt.Errorf("unknown policy type: %s", policyType)
		}

		// 将当前策略的JSON重新序列化，然后解析到对应的策略实例
		policyJSON, err := json.Marshal(rawPolicy)
		if err != nil {
			return nil, fmt.Errorf("failed to marshal policy to JSON: %v", err)
		}

		// 使用策略的FromJSON方法进行解析
		if err := policy.FromJSON(string(policyJSON)); err != nil {
			return nil, fmt.Errorf("failed to parse policy from JSON: %v", err)
		}

		policy.SetStatus()
		policy.setScope()

		policies = append(policies, policy)
	}

	return policies, nil
}

// PublishSamplingPolicy 发布采样策略
func PublishSamplingPolicy(ctx *ctx.Context, configJson, user, scope, targetId, namespace string) error {
	if scope == string(PolicyScopeDefault) {
		return publishDefaultSamplingPolicy(ctx, configJson, namespace, scope)
	}

	return publishServiceSamplingPolicy(ctx, configJson, user, true, targetId, namespace, scope)
}

func SaveSamplingPolicyDraft(ctx *ctx.Context, configJson, user, scope, targetId, namespace string) error {
	// 默认策略不支持草稿
	if scope == string(PolicyScopeDefault) {
		return nil
	}

	activeConfig, err := AgentCollectorConfigGetLast(ctx, targetId, ActiveDynamicConfig, namespace)
	if err != nil {
		return err
	}

	activeVersion := int64(0)
	if activeConfig != nil {
		activeVersion = activeConfig.Version
	}
	activeVersion = activeVersion + 1

	draft := &AgentCollectorConfig{
		ServiceName:   targetId,
		ConfigContent: configJson,
		ConfigType:    DraftDynamicConfig,
		Namespace:     namespace,
		Version:       activeVersion,
		ReloadUpdate:  false,
		Modifier:      user,
	}

	return models.Insert(ctx, draft)
}

func GetSamplingPolicyDraft(ctx *ctx.Context, scope, namespace, targetId string) ([]SamplingPolicy, error) {
	defaultPolicy, err := GetDefaultPolicy(ctx)
	if err != nil {
		return nil, err
	}

	if scope == string(PolicyScopeDefault) {
		return defaultPolicy, nil
	}

	// 查询最新草稿
	draftConfig, err := AgentCollectorConfigGetLast(ctx, targetId, DraftDynamicConfig, namespace)
	if err != nil {
		return nil, err
	}

	// 查询最新正式配置
	activeConfig, err := AgentCollectorConfigGetLast(ctx, targetId, ActiveDynamicConfig, namespace)
	if err != nil {
		return nil, err
	}

	// 草稿存在且版本比正式配置更高，说明草稿尚未发布，返回草稿内容
	if draftConfig != nil && (activeConfig == nil || draftConfig.Version > activeConfig.Version) {
		activeConfig = draftConfig
	}

	policies := make([]SamplingPolicy, 0)
	if activeConfig != nil {
		policies, err = JSONToPolicies(activeConfig.ConfigContent)
		if err != nil {
			return nil, err
		}
	}

	policies = append(policies, defaultPolicy...)

	return policies, nil
}

func publishServiceSamplingPolicy(ctx *ctx.Context, configJson string, user string, updateVersion bool, targetId, namespace, scope string) error {
	policies, err := JSONToPolicies(configJson)
	if err != nil {
		return err
	}

	activePolices := make([]SamplingPolicy, 0)

	for _, policy := range policies {
		if err = policy.Validate(scope); err != nil {
			return err
		}

		if err = policy.active(ctx, targetId, namespace); err != nil {
			return err
		}

		if policy.GetStatus() == PolicyActive {
			activePolices = append(activePolices, policy)
		}

	}

	// 默认策略更新，最新的动态配置版本不变，但是要拿出来然后在拼装更新到最懂的动态配置中
	jsonConfig, err := PoliciesToJSONArray(policies)
	if err != nil {
		return err
	}

	// 先添加新的动态配置到库中
	agentCollectorConfig := &AgentCollectorConfig{
		ServiceName:   targetId,
		ConfigContent: jsonConfig,
		ConfigType:    ActiveDynamicConfig,
		Namespace:     namespace,
		ReloadUpdate:  true,
		Modifier:      user,
	}

	if updateVersion {
		if err = agentCollectorConfig.Add(ctx); err != nil {
			return err
		}
	} else {
		files := map[string]interface{}{
			"config_content": jsonConfig,
		}
		if err = agentCollectorConfig.UpdateFields(ctx, files); err != nil {
			return err
		}
	}

	defaultPolicies, err := GetDefaultPolicy(ctx)
	if err != nil {
		return err
	}
	if len(defaultPolicies) != 0 {
		activePolices = append(activePolices, defaultPolicies...)
	}

	// 更新前判断一下有没有变化在确定是否要更新？
	err = updateDynamicConfig(ctx, activePolices, user, targetId, namespace)
	if err != nil {
		return err
	}

	return nil
}

func publishDefaultSamplingPolicy(ctx *ctx.Context, configJson, namespace, scope string) error {
	defaultPolicies, err := JSONToPolicies(configJson)
	if err != nil {
		return err
	}

	if len(defaultPolicies) == 0 {
		return errors.New("采样策略不能为空")
	}

	for _, policy := range defaultPolicies {
		if err = policy.Validate(scope); err != nil {
			return err
		}
	}

	// 默认策略更新，最新的动态配置版本不变，取出来然后在拼装更新到最新的动态配置中
	jsonConfig, err := PoliciesToJSONArray(defaultPolicies)
	if err != nil {
		return err
	}
	if err = upsertDefaultSamplingPolicy(ctx, jsonConfig, namespace); err != nil {
		return err
	}
	// 更新所有已有服务采样策略配置
	agentConfigs, err := GetAllServiceLastPolicy(ctx)
	if err != nil {
		return err
	}
	for _, config := range agentConfigs {
		if err = refreshServiceWithDefaultPolicies(ctx, config, defaultPolicies); err != nil {
			return err
		}
	}
	// 更新原底层默认配置
	defaultYaml, err := PoliciesToYAMLArray(defaultPolicies)
	if err != nil {
		return err
	}

	UpdateAgentCollectorDefaultConfig(defaultYaml, redisStore.StaticDefaultConfig)
	return nil
}

func upsertDefaultSamplingPolicy(ctx *ctx.Context, jsonConfig, namespace string) error {
	var existing AgentCollectorConfig
	if err := models.DB(ctx).Where("config_type = ?", ActiveDefaultDynamicConfig).Order("id DESC").Limit(1).Find(&existing).Error; err != nil {
		return err
	}
	if existing.Id == 0 {
		return models.Insert(ctx, &AgentCollectorConfig{
			ServiceName:   "default",
			ConfigContent: jsonConfig,
			ConfigType:    ActiveDefaultDynamicConfig,
			Version:       1,
			Namespace:     namespace,
			ReloadUpdate:  false,
			Modifier:      "root",
		})
	}
	return models.DB(ctx).Model(&AgentCollectorConfig{}).Where("id = ?", existing.Id).Update("config_content", jsonConfig).Error
}

func refreshServiceWithDefaultPolicies(ctx *ctx.Context, config *AgentCollectorConfig, defaultPolicies []SamplingPolicy) error {
	svcPolicies, err := JSONToPolicies(config.ConfigContent)
	if err != nil {
		return err
	}
	activePolices := make([]SamplingPolicy, 0, len(svcPolicies)+len(defaultPolicies))
	for _, policy := range svcPolicies {
		if policy.GetStatus() == PolicyActive {
			activePolices = append(activePolices, policy)
		}
	}
	activePolices = append(activePolices, defaultPolicies...)
	return updateDynamicConfig(ctx, activePolices, config.Modifier, config.ServiceName, config.Namespace)
}

// 更新实际collector配置
func updateDynamicConfig(ctx *ctx.Context, policies []SamplingPolicy, user string, targetId, namespace string) error {
	yamlConfig, err := PoliciesToYAMLArray(policies)
	if err != nil {
		return err
	}

	// 检查与当前生效配置是否一致，一致则跳过更新
	//if !checkUpdateDynamicConfig(ctx, targetId, namespace, yamlConfig) {
	//	return nil
	//}

	// 先添加新的动态配置到库中
	agentCollectorConfig := &AgentCollectorConfig{
		ServiceName:   targetId,
		ConfigContent: yamlConfig,
		ConfigType:    DynamicConfig,
		Namespace:     namespace,
		ReloadUpdate:  true,
		Modifier:      user,
	}

	err = UpdateAgentConfig(ctx, agentCollectorConfig)
	if err != nil {
		return err
	}

	return nil
}

// checkUpdateDynamicConfig 检查当前生效配置跟新版本当前配置是否一致，一致不更新。
// 因为新版本配置可能滞后生效，所以当前配置可能一样，减少无意义更新
func checkUpdateDynamicConfig(ctx *ctx.Context, targetId, namespace, yamlConfig string) bool {
	lstAgentConfig, err := AgentCollectorConfigGetLast(ctx, targetId, DynamicConfig, namespace)
	if err != nil {
		logger.Errorf("checkUpdateDynamicConfig, AgentCollectorConfigGetLast fail: %v", err)
		return true
	}
	if lstAgentConfig == nil {
		return true
	}

	return !yamlConfigEqual(lstAgentConfig.ConfigContent, yamlConfig)
}

// yamlConfigEqual 比较两段 YAML 内容是否一致（无序行比较） 不一致返回false
func yamlConfigEqual(stored, incoming string) bool {
	countMap := make(map[string]int)
	for _, line := range strings.Split(stored, "\n") {
		countMap[line]++
	}
	for _, line := range strings.Split(incoming, "\n") {
		countMap[line]--
		if countMap[line] < 0 {
			return false
		}
	}
	return true
}

func UpdateActiveSamplingPolicy(ctx *ctx.Context, targetId, namespace string) error {
	// 获取每个服务最新的一条配置（按 service_name 分组取最大 id）
	agentConfig, err := AgentCollectorConfigGetLast(ctx, targetId, ActiveDynamicConfig, namespace)
	if err != nil {
		return err
	}
	err = publishServiceSamplingPolicy(ctx, agentConfig.ConfigContent, agentConfig.Modifier, false, targetId, namespace, string(PolicyScopeService))
	if err != nil {
		return err
	}
	return nil
}

func GetAllSamplingPolicyTypeOption() []map[string]string {
	return []map[string]string{
		{"code": string(SamplingPolicyTypeProbability), "name": "概率采样"},
		{"code": string(SamplingPolicyTypeLatency), "name": "延迟采样"},
		{"code": string(SamplingPolicyTypeStringAttribute), "name": "属性匹配采样"},
		{"code": string(SamplingPolicyTypeStatusCode), "name": "状态码采样"},
		{"code": string(SamplingPolicyOttlCondition), "name": "OTTL条件采样"},
		{"code": string(SamplingPolicyAnd), "name": "AND采样"},
		{"code": string(SamplingPolicyRateGuarantee), "name": "低频采样"},
	}
}
