package agent_collector

import (
	"encoding/json"
	"fmt"
	"strings"

	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl/contexts/ottlspan"
	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl/ottlfuncs"
	"go.opentelemetry.io/collector/component"
	"go.uber.org/zap"
	"gopkg.in/yaml.v3"
)

type OttlSamplingPolicy struct {
	BaseSamplingPolicy `yaml:",inline"`
	OttlCondition      struct {
		ErrorMode string   `yaml:"error_mode" json:"error_mode"`
		Span      []string `yaml:"span" json:"span"`
	} `yaml:"ottl_condition" json:"ottl_condition"`
}

// GenDescription 返回OTTL采样策略描述
func (o *OttlSamplingPolicy) GenDescription() string {
	o.Description = fmt.Sprintf("采集满足条件 [%s] 的trace",
		strings.Join(o.OttlCondition.Span, "; "))
	return o.Description
}

// Validate 验证OTTL采样策略配置
func (o *OttlSamplingPolicy) Validate(scope string) error {
	if err := o.ValidateBase(scope); err != nil {
		return err
	}

	// ErrorMode 默认值为 ignore
	if o.OttlCondition.ErrorMode == "" {
		o.OttlCondition.ErrorMode = "ignore"
	}

	if len(o.OttlCondition.Span) == 0 {
		return fmt.Errorf("ottl_condition.span cannot be empty")
	}

	// 校验每个 OTTL 条件表达式是否合法
	for _, expr := range o.OttlCondition.Span {
		if err := validateOTTL(expr); err != nil {
			return fmt.Errorf("ottl_condition.span 表达式校验失败: %w", err)
		}
	}

	return nil
}

// ToYAML 将策略转换为YAML格式
func (o *OttlSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(o)
	if err != nil {
		return "", fmt.Errorf("failed to marshal ottl sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析策略
func (o *OttlSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), o)
}

// FromJSON 从JSON格式解析策略
func (o *OttlSamplingPolicy) FromJSON(jsonContent string) error {
	return json.Unmarshal([]byte(jsonContent), o)
}

// validateOTTL 使用 ottlspan 解析器校验 OTTL 条件表达式是否合法
func validateOTTL(expr string) error {
	// 构造一个 nop 的 TelemetrySettings，仅用于语法校验
	settings := component.TelemetrySettings{
		Logger: zap.NewNop(),
	}

	// 注册 OTTL 标准内置函数（包含 Duration、Int、Concat 等），确保表达式中的函数调用能被正确识别
	parser, err := ottlspan.NewParser(
		ottlfuncs.StandardFuncs[ottlspan.TransformContext](),
		settings,
	)
	if err != nil {
		return fmt.Errorf("创建 OTTL 解析器失败: %w", err)
	}

	// 使用 ParseConditions 校验条件表达式语法
	_, err = parser.ParseConditions([]string{expr})
	if err != nil {
		return fmt.Errorf("OTTL 表达式无效: %w", err)
	}

	return nil
}
