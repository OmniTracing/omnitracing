package agent_collector

import (
	"encoding/json"
	"fmt"
	"gopkg.in/yaml.v3"
	"strings"
)

// StringAttributeSamplingPolicy 字符串匹配采样策略
type StringAttributeSamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	StringAttribute    struct {
		Key                  string   `yaml:"key" json:"key"`
		Values               []string `yaml:"values" json:"values"`
		EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
	} `yaml:"string_attribute" json:"string_attribute"`
}

// GenDescription 返回字符串匹配采样策略描述
func (s *StringAttributeSamplingPolicy) GenDescription() string {
	s.Description = fmt.Sprintf("采集包含属性键%s，匹配值[%s]的trace",
		s.StringAttribute.Key,
		strings.Join(s.StringAttribute.Values, ", "))
	return s.Description
}

// Validate 验证字符串匹配采样策略参数
func (s *StringAttributeSamplingPolicy) Validate(scope string) error {
	if err := s.ValidateBase(scope); err != nil {
		return err
	}

	if s.StringAttribute.Key == "" {
		return fmt.Errorf("string_attribute.key cannot be empty")
	}

	if len(s.StringAttribute.Values) == 0 {
		return fmt.Errorf("string_attribute.values cannot be empty")
	}

	return nil
}

// ToYAML 将策略转换为YAML格式
func (s *StringAttributeSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(s)
	if err != nil {
		return "", fmt.Errorf("failed to marshal string match sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析策略
func (s *StringAttributeSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), s)
}

// FromJSON 从JSON格式解析策略
func (s *StringAttributeSamplingPolicy) FromJSON(jsonContent string) error {
	// 默认设置为true
	s.StringAttribute.EnabledRegexMatching = true
	return json.Unmarshal([]byte(jsonContent), s)
}
