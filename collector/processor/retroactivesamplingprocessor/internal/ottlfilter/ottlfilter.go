// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0
//
// 从 opentelemetry-collector-contrib 内联而来（Apache-2.0）：
//   upstream: github.com/open-telemetry/opentelemetry-collector-contrib/internal/filter/filterottl
//   只保留 retroactive_sampling 用到的 span / span-event 两个构造函数。
//   原因：filterottl 位于 contrib 的 internal/ 下，Go 不允许外部模块引用，
//   而上游没有公开等价物（pkg/ottl 只暴露 parser 与各 context）。
//
// 注意：本文件的泛型形态对齐 pkg/ottl v0.124.1（值类型 TransformContext，
// 非 main 分支的指针形态）。升级 otelcol 版本时此处需同步调整。

package ottlfilter

import (
	"go.opentelemetry.io/collector/component"

	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl"
	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl/contexts/ottlspan"
	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl/contexts/ottlspanevent"
	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl/ottlfuncs"
)

// NewBoolExprForSpan 返回 ConditionSequence：任意一条 OTTL 条件为真即整体为真。
func NewBoolExprForSpan(
	conditions []string,
	functions map[string]ottl.Factory[ottlspan.TransformContext],
	errorMode ottl.ErrorMode,
	set component.TelemetrySettings,
) (*ottl.ConditionSequence[ottlspan.TransformContext], error) {
	parser, err := ottlspan.NewParser(functions, set)
	if err != nil {
		return nil, err
	}
	statements, err := parser.ParseConditions(conditions)
	if err != nil {
		return nil, err
	}
	c := ottlspan.NewConditionSequence(statements, set, ottlspan.WithConditionSequenceErrorMode(errorMode))
	return &c, nil
}

// NewBoolExprForSpanEvent 同上，作用于 span event。
func NewBoolExprForSpanEvent(
	conditions []string,
	functions map[string]ottl.Factory[ottlspanevent.TransformContext],
	errorMode ottl.ErrorMode,
	set component.TelemetrySettings,
) (*ottl.ConditionSequence[ottlspanevent.TransformContext], error) {
	parser, err := ottlspanevent.NewParser(functions, set)
	if err != nil {
		return nil, err
	}
	statements, err := parser.ParseConditions(conditions)
	if err != nil {
		return nil, err
	}
	c := ottlspanevent.NewConditionSequence(statements, set, ottlspanevent.WithConditionSequenceErrorMode(errorMode))
	return &c, nil
}

// StandardSpanFuncs 返回 span 上下文可用的标准转换函数集（含 IsRootSpan）。
func StandardSpanFuncs() map[string]ottl.Factory[ottlspan.TransformContext] {
	m := ottlfuncs.StandardConverters[ottlspan.TransformContext]()
	isRootSpanFactory := ottlfuncs.NewIsRootSpanFactory()
	m[isRootSpanFactory.Name()] = isRootSpanFactory
	return m
}

// StandardSpanEventFuncs 返回 span event 上下文的标准转换函数集。
func StandardSpanEventFuncs() map[string]ottl.Factory[ottlspanevent.TransformContext] {
	return ottlfuncs.StandardConverters[ottlspanevent.TransformContext]()
}
