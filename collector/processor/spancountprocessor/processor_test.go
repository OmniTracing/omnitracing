package spancountprocessor

import (
	"context"
	"fmt"
	"github.com/omnitracing/omnitracing/collector/processor/spancountprocessor/internal/metadata"
	"github.com/stretchr/testify/require"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/consumer/consumertest"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"go.opentelemetry.io/collector/processor"
	"go.opentelemetry.io/collector/processor/processortest"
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

// 测试基本流程能否走通

// 1. 正常接收span数据 并按traceId 统计
// 2. 超过阈值的traceId成功拉黑
// 3. 拉黑的trace数据能被拦截丢弃
// 4. 缓存能正常加入、读取
// 5. 过期缓存能正常删除
// 6. 被反复调用的缓存能成功重制时间

// 测试用例：
// 随机生成各种trace数据，其中 大部分trace数据都是短暂出现并完整上报，少部分trace数据源源不断不中断

func TestNewSpanCountProcessor(t *testing.T) {
	factory := NewFactory()
	cfg := factory.CreateDefaultConfig().(*Config)
	tp, err := factory.CreateTraces(t.Context(), processortest.NewNopSettings(metadata.Type), cfg, consumertest.NewNop())
	require.NoError(t, err)
	require.NotNil(t, tp)
}

func TestSpanCountProcessor_NormalTraceCount(t *testing.T) {
	factory := NewFactory()
	testCfg := &Config{
		CountThreshold:       100,
		CountCacheSize:       1000,
		CountCacheExpireTime: 20,
		BlackCacheSize:       1000,
	}

	tp, err := factory.CreateTraces(t.Context(), getSetting(), testCfg, consumertest.NewNop())
	require.NoError(t, err)
	require.NotNil(t, tp)
	traceSpans := generateNormalTraceSpanData(10, 100, 1500)
	waitPerTrace := 15 * time.Second / time.Duration(len(traceSpans))

	for _, trace := range traceSpans {
		//fmt.Printf("test range index=%d, spanCount=%d\n", i, trace.SpanCount())
		err = tp.ConsumeTraces(context.Background(), trace)
		if err != nil {
			t.Fatal(err)
			return
		}

		time.Sleep(waitPerTrace)
	}

	time.Sleep(time.Second)
}

// 大量断小正常的trace数据(或许会重复出现，但是最多只会出现一两次，数量不多)
func generateNormalTraceSpanData(tidNum int, minSpan int, maxSpan int) []ptrace.Traces {
	var tds []ptrace.Traces
	allSpanCount := 0
	bigTraceCount := 0
	for i := 0; i < tidNum; i++ {
		tid := generateRandomTraceID()
		//fmt.Println("mockTraceGenReport sampled : ", sampled, "p1 :  ", p1)
		spanNum := rand.Intn(maxSpan-minSpan+1) + minSpan
		// 随机分为1~4批,每批n个span
		batchSizes := randomBatchSizes(spanNum)
		for _, sizes := range batchSizes {
			td := ptrace.NewTraces()
			td.ResourceSpans().AppendEmpty().ScopeSpans().AppendEmpty()

			for j := 0; j < sizes; j++ {
				sp := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().AppendEmpty()
				sp.SetSpanID(generateRandomSpanID())
				sp.SetTraceID(tid)
				sp.Attributes().PutStr("service", "StringAttributeV1")
			}
			tds = append(tds, td)
		}
		if spanNum > 1000 {
			bigTraceCount = bigTraceCount + 1
		}
		allSpanCount += spanNum
	}
	rand.Shuffle(len(tds), func(i, j int) {
		tds[i], tds[j] = tds[j], tds[i]
	})
	fmt.Printf("all span count %d, big trace count %d", allSpanCount, bigTraceCount)
	return tds
}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	_, err := rand.Read(traceId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}

func generateRandomSpanID() pcommon.SpanID {
	var spanId pcommon.SpanID
	_, err := rand.Read(spanId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return spanId
}

func randomBatchSizes(spanNum int) []int {
	if spanNum <= 0 {
		return nil
	}

	// 最多不能超过 spanNum 个批次
	maxBatchCount := 10
	if spanNum < maxBatchCount {
		maxBatchCount = spanNum
	}

	batchCount := rand.Intn(maxBatchCount) + 1 // 1 ~ maxBatchCount

	result := make([]int, batchCount)
	remaining := spanNum

	for i := 0; i < batchCount-1; i++ {
		maxForThis := remaining - (batchCount - i - 1)
		if maxForThis <= 1 {
			result[i] = 1
		} else {
			result[i] = rand.Intn(maxForThis-1) + 1 // [1, maxForThis-1]
		}
		remaining -= result[i]
	}

	result[batchCount-1] = remaining
	return result
}

func getSetting() processor.Settings {
	var typ = component.MustNewType("span_count")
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
	teleSetting := component.TelemetrySettings{
		Logger:         logger,
		TracerProvider: nooptrace.NewTracerProvider(),
		MeterProvider:  noopmetric.NewMeterProvider(),
		Resource:       pcommon.NewResource(),
	}
	setting := processor.Settings{
		ID:                component.NewID(typ),
		TelemetrySettings: teleSetting,
		BuildInfo:         component.NewDefaultBuildInfo(),
	}
	return setting
}
