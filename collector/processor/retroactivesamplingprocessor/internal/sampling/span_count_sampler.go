// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package sampling // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"

import (
	"context"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"

	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.uber.org/zap"
)

type spanCount struct {
	logger   *zap.Logger
	minSpans int32
	maxSpans int32
}

var _ PolicyEvaluator = (*spanCount)(nil)

// NewSpanCount creates a policy evaluator sampling traces with more than one span per trace
func NewSpanCount(settings component.TelemetrySettings, minSpans, maxSpans int32) PolicyEvaluator {
	return &spanCount{
		logger:   settings.Logger,
		minSpans: minSpans,
		maxSpans: maxSpans,
	}
}

// Evaluate looks at the trace data and returns a corresponding SamplingDecision.
func (c *spanCount) Evaluate(_ context.Context, _ pcommon.TraceID, traceData *TraceData) (Decision, error) {
	c.logger.Debug("Evaluating spans counts in filter")

	spanCount := int(traceData.SpanCount.Load())
	switch {
	case c.maxSpans == 0 && spanCount >= int(c.minSpans):
		return Sampled, nil
	case spanCount >= int(c.minSpans) && spanCount <= int(c.maxSpans):
		return Sampled, nil
	default:
		return NotSampled, nil
	}
}

func (c *spanCount) UpdateConfig(settings component.TelemetrySettings, newVal interface{}) {
	spanCountCfg, ok := newVal.(config.SpanCountCfg)
	if !ok {
		c.logger.Error("updateConfig fail, unable to convert to spanCountCfg")
		return
	}
	c.minSpans = spanCountCfg.MinSpans
	c.maxSpans = spanCountCfg.MaxSpans
}
