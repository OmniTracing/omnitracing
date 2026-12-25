package spancountprocessor

import (
	"context"
	"github.com/omnitracing/omnitracing/collector/processor/spancountprocessor/internal/metadata"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/consumer"
	"go.opentelemetry.io/collector/processor"
	"go.opentelemetry.io/collector/processor/processorhelper"
)

var processorCapabilities = consumer.Capabilities{MutatesData: true}

func NewFactory() processor.Factory {
	return processor.NewFactory(
		metadata.Type,
		createDefaultConfig,
		processor.WithTraces(createSpanCountProcessor, metadata.TracesStability))
}

func createDefaultConfig() component.Config {
	return &Config{
		CountThreshold:       5000,
		CountCacheSize:       70000,
		CountCacheExpireTime: 300,
		BlackCacheSize:       20000,
	}
}

func createSpanCountProcessor(
	ctx context.Context,
	params processor.Settings,
	cfg component.Config,
	nextConsumer consumer.Traces,
) (processor.Traces, error) {
	tCfg := cfg.(*Config)

	// todo metric
	scp, err := newSpanCountProcessor(params, *tCfg)
	if err != nil {
		return nil, err
	}

	return processorhelper.NewTraces(
		ctx,
		params,
		cfg,
		nextConsumer,
		scp.processTraces,
		processorhelper.WithCapabilities(processorCapabilities))
}
