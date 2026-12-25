// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

//go:generate mdatagen metadata.yaml

package retroactivesamplingprocess // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor"

import (
	"context"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampler"
	"time"

	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/consumer"
	"go.opentelemetry.io/collector/processor"

	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/metadata"
)

// NewFactory returns a new factory for the Tail Sampling processor.
func NewFactory() processor.Factory {
	return processor.NewFactory(
		metadata.Type,
		createDefaultConfig,
		processor.WithTraces(createTracesProcessor, metadata.TracesStability))
}

func createDefaultConfig() component.Config {
	return &Config{
		DecisionWait:               30 * time.Second,
		NumTraces:                  50000,
		CoordReporterBatchSize:     512,
		CoordReporterBatchInterval: 5 * time.Second,
	}
}

func createTracesProcessor(
	ctx context.Context,
	params processor.Settings,
	cfg component.Config,
	nextConsumer consumer.Traces,
) (processor.Traces, error) {
	tCfg := cfg.(*Config)

	return newTracesProcessor(ctx, params, nextConsumer, *tCfg)
}

func newTraceSampler(settings component.TelemetrySettings, cfg Config) (sampler.TraceSampler, error) {
	batchReportTraceSampler, err := sampler.NewBatchReportTraceSampler(settings, cfg.CoordAddr, int(cfg.CoordReporterBatchSize), cfg.CoordReporterBatchInterval, int(cfg.BloomFalsePositives))
	if err != nil {
		return nil, err
	}
	return batchReportTraceSampler, nil
}
