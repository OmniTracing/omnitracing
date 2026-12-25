package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
)

// LatencySamplingPolicy 耗时采样策略
type LatencySamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	Latency            struct {
		ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
	} `yaml:"latency" json:"latency"`
}

// GenDescription 返回耗时采样策略描述
func (l *LatencySamplingPolicy) GenDescription() string {
	l.Description = fmt.Sprintf("采集耗时超过 %d ms的trace", l.Latency.ThresholdMs)
	return l.Description
}

// Validate 验证耗时采样策略参数
func (l *LatencySamplingPolicy) Validate(scope string) error {
	if err := l.ValidateBase(scope); err != nil {
		return err
	}

	if l.Latency.ThresholdMs <= 0 {
		return fmt.Errorf("latency.threshold_ms must be greater than 0")
	}

	return nil
}

// ToYAML 将策略转换为YAML格式
func (l *LatencySamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(l)
	if err != nil {
		return "", fmt.Errorf("failed to marshal latency sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析策略
func (l *LatencySamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), l)
}

// FromJSON 从JSON格式解析策略
func (l *LatencySamplingPolicy) FromJSON(jsonContent string) error {
	return json.Unmarshal([]byte(jsonContent), l)
}
