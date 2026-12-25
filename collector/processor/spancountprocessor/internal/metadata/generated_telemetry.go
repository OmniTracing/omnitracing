package metadata

import (
	"errors"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/otel/metric"
	"sync"
)

func Meter(settings component.TelemetrySettings) metric.Meter {
	return settings.MeterProvider.Meter("github.com/omnitracing/omnitracing/collector/processor/spancountprocessor")
}

type TelemetryBuilder struct {
	meter metric.Meter
	mu    sync.Mutex

	ProcessorSpanCountCacheSize          metric.Int64Gauge
	ProcessorSpanCountBlackCacheCounter  metric.Int64Counter
	ProcessorSpanCountBlackCacheSize     metric.Int64Gauge
	ProcessorSpanCountActiveTraceCounter metric.Int64Counter
}
type TelemetryBuilderOption interface {
	apply(*TelemetryBuilder)
}

func NewTelemetryBuilder(settings component.TelemetrySettings, options ...TelemetryBuilderOption) (*TelemetryBuilder, error) {
	builder := TelemetryBuilder{}
	for _, op := range options {
		op.apply(&builder)
	}
	builder.meter = Meter(settings)
	var err, errs error
	builder.ProcessorSpanCountCacheSize, err = builder.meter.Int64Gauge(
		"otelcol_processor_spancount_count_cache_size",
		metric.WithDescription("the number of traces counted"),
		metric.WithUnit("{traces}"),
	)
	builder.ProcessorSpanCountBlackCacheCounter, err = builder.meter.Int64Counter(
		"otelcol_processor_spancount_black_cache_num",
		metric.WithDescription("Count of traces that be blocked"),
		metric.WithUnit("{traces}"),
	)
	builder.ProcessorSpanCountBlackCacheSize, err = builder.meter.Int64Gauge(
		"otelcol_processor_spancount_black_cache_size",
		metric.WithDescription("the number of black traces counted"),
		metric.WithUnit("{traces}"),
	)
	builder.ProcessorSpanCountActiveTraceCounter, err = builder.meter.Int64Counter(
		"otelcol_processor_spancount_active_trace_num",
		metric.WithDescription("Count of the active trace"),
		metric.WithUnit("{traces}"),
	)

	errs = errors.Join(errs, err)

	return &builder, errs
}
