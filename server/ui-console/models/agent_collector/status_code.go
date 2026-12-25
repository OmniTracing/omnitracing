package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
	"strings"
)

// StatusCodeSamplingPolicy 状态码采样策略
type StatusCodeSamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	StatusCode         struct {
		StatusCodes []string `yaml:"status_codes" json:"status_codes"`
	} `yaml:"status_code" json:"status_code"`
}

// GenDescription 返回状态码采样策略描述
func (s *StatusCodeSamplingPolicy) GenDescription() string {
	s.Description = fmt.Sprintf("采集状态码为[%s]的traces", strings.Join(s.StatusCode.StatusCodes, ", "))
	return s.Description
}

// Validate 验证状态码采样策略参数
func (s *StatusCodeSamplingPolicy) Validate(scope string) error {
	if err := s.ValidateBase(scope); err != nil {
		return err
	}

	if len(s.StatusCode.StatusCodes) == 0 {
		return fmt.Errorf("status_code.status_codes cannot be empty")
	}

	for i := range s.StatusCode.StatusCodes {
		switch s.StatusCode.StatusCodes[i] {
		case "OK":
		case "ERROR":
		case "UNSET":
		default:
			return fmt.Errorf("状态码仅支持OK, ERROR, UNSET")
		}
	}

	return nil
}

// ToYAML 将策略转换为YAML格式
func (s *StatusCodeSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(s)
	if err != nil {
		return "", fmt.Errorf("failed to marshal status code sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析策略
func (s *StatusCodeSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), s)
}

// FromJSON 从JSON格式解析策略
func (s *StatusCodeSamplingPolicy) FromJSON(jsonContent string) error {
	return json.Unmarshal([]byte(jsonContent), s)
}
