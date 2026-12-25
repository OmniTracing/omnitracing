package agent_collector

import (
	"context"
	"fmt"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/reugn/go-quartz/job"
	"github.com/reugn/go-quartz/quartz"
	"github.com/toolkits/pkg/logger"
	"gopkg.in/yaml.v3"
	"time"
)

type BaseSamplingPolicy struct {
	Name string `yaml:"name" json:"name"`
	//Namespace   string               `yaml:"-" json:"namespace"`
	Type   SamplingPolicyType   `yaml:"type" json:"type"`
	Status SamplingPolicyStatus `yaml:"-" json:"status,omitempty"`
	//TargetID    string               `yaml:"-" json:"target_id,omitempty"`
	Description string `yaml:"-" json:"description,omitempty"`
	StartDate   int64  `yaml:"-" json:"start_date,omitempty"`
	EndDate     int64  `yaml:"-" json:"end_date,omitempty"`
	Scope       string `yaml:"-" json:"scope,omitempty"`
}

// GetType 返回策略类型
func (b *BaseSamplingPolicy) GetType() SamplingPolicyType {
	return b.Type
}

// GetName 返回策略名称
func (b *BaseSamplingPolicy) GetName() string {
	return b.Name
}

// GenDescription 返回策略描述
func (b *BaseSamplingPolicy) GenDescription() string {
	return b.Description
}

// GetStatus 获取策略状态
func (b *BaseSamplingPolicy) GetStatus() SamplingPolicyStatus {
	return b.Status
}

func (b *BaseSamplingPolicy) SetStatus() {
	// 如果已禁用，说明是手动禁止的
	if b.Status == PolicyDisabled {
		return
	}

	// 检查日期范围，如果没设置（为零值），说明永久生效
	if b.StartDate == 0 && b.EndDate == 0 {
		b.Status = PolicyActive
		return
	}

	// 检查日期范围是否有效
	if err := b.validateDateRange(); err != nil {
		b.Status = PolicyDisabled
		return
	}

	// 检查当前时间戳是否在日期范围内
	now := time.Now().Unix()

	// 如果当前时间早于开始时间，返回待生效
	if now < b.StartDate {
		b.Status = PolicyPending
		return
	}

	// 如果当前时间晚于结束时间，返回已过期
	if now >= b.EndDate {
		b.Status = PolicyExpired
		return
	}

	b.Status = PolicyActive
}

// ValidateBase 验证基础参数
func (b *BaseSamplingPolicy) ValidateBase(scope string) error {
	if b.Name == "" {
		return fmt.Errorf("policy name cannot be empty")
	}

	if b.Type == "" {
		return fmt.Errorf("policy type cannot be empty")
	}

	if scope == "" {
		return fmt.Errorf("policy scope cannot be empty")
	}

	// 验证作用域和目标ID的对应关系
	if scope == string(PolicyScopeService) {
		// 服务策略必须设置日期范围
		if err := b.validateDateRange(); err != nil {
			return fmt.Errorf("service policy date range validation failed: %v", err)
		}
	} else if scope == string(PolicyScopeDefault) {
		// 默认策略的日期范围是可选的，但如果设置了必须有效
		if b.StartDate != 0 || b.EndDate != 0 {
			if err := b.validateDateRange(); err != nil {
				return fmt.Errorf("default policy date range validation failed: %v", err)
			}
		}
	}

	return nil
}

// ToYAML 将基础策略转换为YAML格式
func (b *BaseSamplingPolicy) ToYAML() (string, error) {
	yamlBytes, err := yaml.Marshal(b)
	if err != nil {
		return "", fmt.Errorf("failed to marshal base sampling policy to YAML: %v", err)
	}
	return string(yamlBytes), nil
}

// FromYAML 从YAML格式解析基础策略
func (b *BaseSamplingPolicy) FromYAML(yamlContent string) error {
	return yaml.Unmarshal([]byte(yamlContent), b)
}

// Validate 验证基础策略参数
func (b *BaseSamplingPolicy) Validate(scope string) error {
	return b.ValidateBase(scope)
}

func (b *BaseSamplingPolicy) active(ctx *ctx.Context, targetId, namespace string) error {
	status := b.GetStatus()
	if status == PolicyDisabled {
		return nil
	}

	if status == PolicyExpired {
		return nil
	}

	// 未设置过期时间
	if b.EndDate == 0 || b.StartDate == 0 {
		return nil
	}

	if status == PolicyPending {
		b.scheduleSamplingPolicy(ctx,
			fmt.Sprintf("%s_%s_%s_%s_start_%d", targetId, b.Name, namespace, b.Type, b.StartDate), b.StartDate, targetId, namespace)
	}

	b.scheduleSamplingPolicy(ctx,
		fmt.Sprintf("%s_%s_%s_%s_end_%d", targetId, b.Name, namespace, b.Type, b.EndDate), b.EndDate, targetId, namespace)

	return nil
}

// validateDateRange 验证日期范围是否有效
func (b *BaseSamplingPolicy) validateDateRange() error {
	// 检查是否为零值（未设置）
	if b.StartDate == 0 || b.EndDate == 0 {
		return fmt.Errorf("both start_date and end_date must be set")
	}

	// 检查日期范围是否超过30天
	durationSec := b.EndDate - b.StartDate
	if float64(durationSec)/86400 > 30 {
		return fmt.Errorf("date range cannot exceed 30 days")
	}

	if b.EndDate < b.StartDate {
		return fmt.Errorf("end_date must be after start_date")
	}

	return nil
}

func (b *BaseSamplingPolicy) scheduleSamplingPolicy(ctx *ctx.Context, key string, triggerTime int64, targetId, namespace string) {
	scheduleJob, _ := ctx.SamplingScheduler.GetScheduledJob(quartz.NewJobKey(key))
	if scheduleJob != nil {
		return
	}

	functionJob := job.NewFunctionJob(func(_ context.Context) (int, error) {
		err := UpdateActiveSamplingPolicy(ctx, targetId, namespace)
		if err != nil {
			logger.Errorf("schedule update sampling policy job failed: %v", err)
		}
		return 0, nil
	})
	trigger := quartz.NewRunOnceTrigger(time.Until(time.Unix(triggerTime, 0)))
	if err := ctx.SamplingScheduler.ScheduleJob(quartz.NewJobDetail(functionJob, quartz.NewJobKey(key)), trigger); err != nil {
		logger.Errorf("schedule sampling policy job failed, key:%s, err: %v", key, err)
	}
}

func (b *BaseSamplingPolicy) setScope() {
	if b.StartDate != 0 && b.EndDate != 0 {
		b.Scope = string(PolicyScopeService)
	} else {
		b.Scope = string(PolicyScopeDefault)
	}
}

// SetDateRange 设置策略的开始和结束时间
func (b *BaseSamplingPolicy) SetDateRange(startDate, endDate int64) {
	b.StartDate = startDate
	b.EndDate = endDate
}
