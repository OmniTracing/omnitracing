package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
)

// ProbabilitySamplingPolicy 概率采样策略
type ProbabilitySamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	Probabilistic      struct {
		SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
	} `yaml:"probabilistic" json:"probabilistic"`
}

// GenDescription 返回概率采样策略描述
func (p *ProbabilitySamplingPolicy) GenDescription() string {
	p.Description = fmt.Sprintf("根据traceId计算概率，采样率%.2f%%", p.Probabilistic.SamplingPercentage)
	return p.Description
}

// Validate 验证概率采样策略参数
func (p *ProbabilitySamplingPolicy) Validate(scope string) error {
	if err := p.ValidateBase(scope); err != nil {
		return err
	}

	if p.Probabilistic.SamplingPercentage < 0 || p.Probabilistic.SamplingPercentage > 100 {
		return fmt.Errorf("sampling_rate must be between 0 and 1")
	}

	return nil
}

// ToYAML 将策略转换为YAML格式
func (p *ProbabilitySamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(p)
	if err != nil {
		return "", fmt.Errorf("failed to marshal probability sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析策略
func (p *ProbabilitySamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), p)
}

// FromJSON 从JSON格式解析策略
func (p *ProbabilitySamplingPolicy) FromJSON(jsonContent string) error {
	return json.Unmarshal([]byte(jsonContent), p)
}
