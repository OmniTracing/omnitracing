package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
)

// RateGuaranteeSamplingPolicy 低频接口保底采样策略
// 对低频接口按固定时间间隔进行保底采样，确保低频接口不会被完全丢弃
type RateGuaranteeSamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	RateGuarantee      struct {
		// Interval 采样间隔（秒），每隔 Interval 秒对接口进行一次保底采样
		Interval int64 `yaml:"interval" json:"interval"`
	} `yaml:"rate_guarantee" json:"rate_guarantee"`
}

// GenDescription 返回低频接口保底采样策略描述
func (r *RateGuaranteeSamplingPolicy) GenDescription() string {
	r.Description = fmt.Sprintf("低频接口保底采样，每 %d 秒采样一次", r.RateGuarantee.Interval)
	return r.Description
}

// Validate 验证低频接口保底采样策略参数
func (r *RateGuaranteeSamplingPolicy) Validate(scope string) error {
	if err := r.ValidateBase(scope); err != nil {
		return err
	}

	if r.RateGuarantee.Interval <= 0 {
		return fmt.Errorf("rate_guarantee.interval must be greater than 0")
	}

	return nil
}

// ToYAML 将策略转换为 YAML 格式
func (r *RateGuaranteeSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(r)
	if err != nil {
		return "", fmt.Errorf("failed to marshal rate_guarantee sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从 YAML 格式解析策略
func (r *RateGuaranteeSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), r)
}

// FromJSON 从 JSON 格式解析策略
func (r *RateGuaranteeSamplingPolicy) FromJSON(jsonContent string) error {
	return json.Unmarshal([]byte(jsonContent), r)
}
