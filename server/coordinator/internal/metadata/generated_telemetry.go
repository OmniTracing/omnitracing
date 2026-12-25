package metadata

import (
	"context"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/utils"
	"github.com/go-kratos/kratos/v2/log"
	"go.opentelemetry.io/otel/exporters/otlp/otlpmetric/otlpmetricgrpc"
	"go.opentelemetry.io/otel/metric"
	sdkMetric "go.opentelemetry.io/otel/sdk/metric"
	"go.opentelemetry.io/otel/sdk/resource"
	semconv "go.opentelemetry.io/otel/semconv/v1.26.0"
)

type TelemetryBuilder struct {
	meterProvider        *sdkMetric.MeterProvider
	meter                metric.Meter
	TidCacheNum          metric.Int64Gauge
	SampledTidReportNum  metric.Int64Counter
	FilterRequestTimes   metric.Int64Counter
	FilterTraceIdLatency metric.Int64Histogram
	FilterBloomSize      metric.Int64Histogram
}

var telemetryBuilder *TelemetryBuilder

func NewTelemetryBuilder(conf *conf.Application) error {
	env := "uat"
	if conf.Server.Env != "" {
		env = conf.Server.Env
	}
	res, err := newResource(env)
	if err != nil {
		return err
	}

	meterProvider, err := newMeterProvider(res)
	if err != nil {
		return err
	}

	telemetryBuilder = &TelemetryBuilder{
		meterProvider: meterProvider,
		meter:         meterProvider.Meter("coordinator"),
	}

	telemetryBuilder.TidCacheNum, err = telemetryBuilder.meter.Int64Gauge(
		"coordinator_tid_cache_num",
		metric.WithDescription("the number of tid cache num"),
	)
	if err != nil {
		return err
	}

	telemetryBuilder.FilterRequestTimes, err = telemetryBuilder.meter.Int64Counter(
		"coordinator_tid_filter_request_times",
		metric.WithDescription("request sampled tid times"))
	if err != nil {
		return err
	}

	telemetryBuilder.SampledTidReportNum, err = telemetryBuilder.meter.Int64Counter(
		"coordinator_sampled_tid_report_num",
		metric.WithDescription("request sampled tid report num"))
	if err != nil {
		return err
	}

	telemetryBuilder.FilterTraceIdLatency, err = telemetryBuilder.meter.Int64Histogram(
		"coordinator_filter_trace_id_latency",
		metric.WithDescription("filter sampled tid latency"),
		metric.WithUnit("ms"))
	if err != nil {
		return err
	}

	telemetryBuilder.FilterBloomSize, err = telemetryBuilder.meter.Int64Histogram(
		"coordinator_filter_bloom_size",
		metric.WithDescription("filter sampled tid bloom filter size"))
	if err != nil {
		return err
	}

	return nil
}

func RecodeCacheNum(num int64) {
	telemetryBuilder.TidCacheNum.Record(context.Background(), num)
}

func RecodeFilterRequestTimes() {
	telemetryBuilder.FilterRequestTimes.Add(context.Background(), 1)
}

func RecodeSampledTidReportNum(num int64) {
	telemetryBuilder.SampledTidReportNum.Add(context.Background(), num)
}

func RecodeBloomSize(num int64) {
	telemetryBuilder.FilterBloomSize.Record(context.Background(), num)
}

func RecodeFilterTraceIdLatency(num int64) {
	telemetryBuilder.FilterTraceIdLatency.Record(context.Background(), num)
}

func ShutdownTelemetry() {
	if err := telemetryBuilder.meterProvider.Shutdown(context.Background()); err != nil {
		log.Errorf("Error shutting down metrics provider: %v", err)
	}
}

func newMeterProvider(res *resource.Resource) (*sdkMetric.MeterProvider, error) {
	metricExporter, err := otlpmetricgrpc.New(context.Background())
	if err != nil {
		return nil, err
	}

	meterProvider := sdkMetric.NewMeterProvider(
		sdkMetric.WithResource(res),
		sdkMetric.WithReader(sdkMetric.NewPeriodicReader(metricExporter)),
	)
	return meterProvider, nil
}

func newResource(env string) (*resource.Resource, error) {
	return resource.Merge(resource.Default(),
		resource.NewWithAttributes(semconv.SchemaURL,
			semconv.ServiceName("coordinator"),
			semconv.ServiceVersion("1.0.0"),
			semconv.ServiceInstanceID(utils.GetInstanceName()),
			semconv.ServiceNamespace(env),
		))
}
