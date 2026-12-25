package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
	"strings"
)

type AndSamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	And                struct {
		// JSON 反序列化时使用 RawMessage 保留原始数据
		AndSubPolicyRaw []json.RawMessage `yaml:"-" json:"and_sub_policy"`
		// 解析后的子策略列表，不参与 JSON/YAML 序列化
		SubPolicies []SamplingPolicy `yaml:"and_sub_policy" json:"-"`
	} `yaml:"and" json:"and"`
}

// GenDescription 返回 AND 组合采样策略描述
func (as *AndSamplingPolicy) GenDescription() string {
	if len(as.And.SubPolicies) == 0 {
		as.Description = "AND 组合策略（无子策略）"
		return as.Description
	}
	descs := make([]string, 0, len(as.And.SubPolicies))
	for _, sub := range as.And.SubPolicies {
		descs = append(descs, sub.GenDescription())
	}
	as.Description = fmt.Sprintf("AND 组合策略，同时满足：[%s]", strings.Join(descs, " && "))
	return as.Description
}

// Validate 验证 AND 组合采样策略参数
func (as *AndSamplingPolicy) Validate(scope string) error {
	if err := as.ValidateBase(scope); err != nil {
		return err
	}

	if len(as.And.SubPolicies) == 0 {
		return fmt.Errorf("and.and_sub_policy cannot be empty")
	}

	for i, sub := range as.And.SubPolicies {
		if err := sub.Validate(scope); err != nil {
			return fmt.Errorf("and sub policy[%d] validation failed: %v", i, err)
		}
	}

	return nil
}

// ToYAML 将 AND 组合采样策略转换为 YAML 格式
func (as *AndSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(as)
	if err != nil {
		return "", fmt.Errorf("failed to marshal and sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从 YAML 格式解析 AND 组合采样策略
func (as *AndSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), as)
}

func (as *AndSamplingPolicy) FromJSON(jsonContent string) error {
	// 先反序列化基础结构（AndSubPolicyRaw 会接收原始 JSON）
	if err := json.Unmarshal([]byte(jsonContent), as); err != nil {
		return fmt.Errorf("failed to unmarshal and policy: %v", err)
	}

	// 没有子策略则直接返回
	if len(as.And.AndSubPolicyRaw) == 0 {
		return nil
	}

	// 将 RawMessage 数组重新序列化为 JSON 数组字符串，递归解析子策略
	subJSON, err := json.Marshal(as.And.AndSubPolicyRaw)
	if err != nil {
		return fmt.Errorf("failed to marshal and_sub_policy raw: %v", err)
	}

	subPolicies, err := JSONToPolicies(string(subJSON))
	if err != nil {
		return fmt.Errorf("failed to parse and sub policies: %v", err)
	}

	for _, policy := range subPolicies {
		// 前端不会将and策略的开始结束时间携带到子策略中，这里将时间赋值给子策略避免参数验证失败
		if setter, ok := policy.(interface{ SetDateRange(int64, int64) }); ok {
			setter.SetDateRange(as.StartDate, as.EndDate)
		}
	}

	as.And.SubPolicies = subPolicies
	return nil
}
