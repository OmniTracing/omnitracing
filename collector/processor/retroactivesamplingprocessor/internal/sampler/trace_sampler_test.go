package sampler

import (
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	noopmetric "go.opentelemetry.io/otel/metric/noop"
	nooptrace "go.opentelemetry.io/otel/trace/noop"
	"go.uber.org/zap"
	"go.uber.org/zap/zapcore"
	"log"
	"math/rand"
	"os"
	"testing"
	"time"
)

func TestSampleTraceIdBatchReporter_Report(t *testing.T) {
	// 自定义配置
	encoderCfg := zapcore.EncoderConfig{
		MessageKey:     "msg",
		LevelKey:       "level",
		NameKey:        "logger",
		TimeKey:        "ts",
		EncodeLevel:    zapcore.LowercaseLevelEncoder,
		EncodeTime:     zapcore.ISO8601TimeEncoder,
		EncodeDuration: zapcore.StringDurationEncoder,
	}
	core := zapcore.NewCore(zapcore.NewJSONEncoder(encoderCfg), os.Stdout, zap.DebugLevel)
	logger := zap.New(core).WithOptions()
	setting := component.TelemetrySettings{
		Logger:         logger,
		TracerProvider: nooptrace.NewTracerProvider(),
		MeterProvider:  noopmetric.NewMeterProvider(),
		Resource:       pcommon.NewResource(),
	}

	client, err := NewBatchReportTraceSampler(setting, "localhost:50051", 512, time.Second*1, 6000)
	if err != nil {
		t.Error(err)
	}

	t.Run("sampler report test", func(t *testing.T) {
		r := rand.New(rand.NewSource(time.Now().UnixNano()))
		for {
			client.Report(generateRandomTraceID())
			sleepT := r.Intn(600) + 1320
			time.Sleep(time.Duration(sleepT) * time.Microsecond)
		}
	})

}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	_, err := rand.Read(traceId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}
