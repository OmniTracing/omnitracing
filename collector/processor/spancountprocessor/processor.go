package spancountprocessor

import (
	"context"
	"encoding/binary"
	lru "github.com/hashicorp/golang-lru/v2"
	"github.com/omnitracing/omnitracing/collector/processor/spancountprocessor/internal/cache"
	"github.com/omnitracing/omnitracing/collector/processor/spancountprocessor/internal/metadata"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"go.opentelemetry.io/collector/processor"
	"go.uber.org/zap"
)

type spanCountProcessor struct {
	countThreshold int
	countCache     *cache.WheelCache[uint64, int]
	blackCache     *lru.Cache[uint64, any]
	logger         *zap.Logger
	telemetry      *metadata.TelemetryBuilder
}

func newSpanCountProcessor(set processor.Settings, cfg Config) (*spanCountProcessor, error) {
	countCache, err := cache.NewCache[uint64, int](cfg.CountCacheSize, cfg.CountCacheExpireTime, sharding)
	if err != nil {
		return nil, err
	}
	blackCache, err := lru.New[uint64, any](cfg.BlackCacheSize)
	if err != nil {
		return nil, err
	}
	set.Logger.Info("creating span count processor", zap.String("config", formatConfig(&cfg)))

	telemetry, err := metadata.NewTelemetryBuilder(set.TelemetrySettings)
	if err != nil {
		return nil, err
	}

	return &spanCountProcessor{
		logger:         set.Logger,
		countThreshold: cfg.CountThreshold,
		countCache:     countCache,
		blackCache:     blackCache,
		telemetry:      telemetry,
	}, nil
}

func (scp *spanCountProcessor) processTraces(ctx context.Context, td ptrace.Traces) (ptrace.Traces, error) {
	// 按traceId聚合计算
	traceSpanCount := make(map[pcommon.TraceID]int)
	for _, rss := range td.ResourceSpans().All() {
		ilss := rss.ScopeSpans()
		for j := 0; j < ilss.Len(); j++ {
			scope := ilss.At(j)
			spans := scope.Spans()
			spansLen := spans.Len()
			for k := range spansLen {
				span := spans.At(k)
				tid := span.TraceID()
				traceSpanCount[tid]++
			}
		}
	}
	scp.spanCount(ctx, traceSpanCount)

	for i := 0; i < td.ResourceSpans().Len(); i++ {
		rs := td.ResourceSpans().At(i)

		for j := 0; j < rs.ScopeSpans().Len(); j++ {
			ss := rs.ScopeSpans().At(j)

			ss.Spans().RemoveIf(func(span ptrace.Span) bool {
				return scp.removeCheck(span.TraceID())
			})
		}
		rs.ScopeSpans().RemoveIf(func(ss ptrace.ScopeSpans) bool {
			return ss.Spans().Len() == 0
		})
	}

	return td, nil
}

func (scp *spanCountProcessor) spanCount(ctx context.Context, traceIdCounts map[pcommon.TraceID]int) {
	for key, value := range traceIdCounts {
		// 先检查该key是否已经在黑名单中了
		if _, ok := scp.blackCache.Get(rightHalfTraceID(key)); ok {
			continue
		}
		if value == 0 {
			continue
		}

		// 如果值直接大于阈值，直接拉黑
		if value > scp.countThreshold {
			scp.logger.Debug("span count exceeds threshold, value", zap.Int("value", value))
			scp.block(ctx, key)
			continue
		}

		// 在更新计数
		res, exist := scp.countCache.Upsert(rightHalfTraceID(key), value, func(oldValue int, newValue int) int {
			return oldValue + newValue
		})
		if exist {
			scp.telemetry.ProcessorSpanCountActiveTraceCounter.Add(ctx, 1)
		}

		if res > scp.countThreshold {
			scp.logger.Debug("span count exceeds threshold, res", zap.Int("res", res))
			scp.block(ctx, key)
		}
	}

	scp.telemetry.ProcessorSpanCountCacheSize.Record(ctx, int64(scp.countCache.Len()))
}

func (scp *spanCountProcessor) removeCheck(tid pcommon.TraceID) bool {
	if _, ok := scp.blackCache.Get(rightHalfTraceID(tid)); ok {
		return true
	}
	return false
}

func (scp *spanCountProcessor) block(ctx context.Context, tid pcommon.TraceID) {
	scp.countCache.Remove(rightHalfTraceID(tid))
	scp.blackCache.Add(rightHalfTraceID(tid), nil)
	scp.logger.Debug("black cache size", zap.Int("size", scp.blackCache.Len()))

	scp.telemetry.ProcessorSpanCountBlackCacheSize.Record(ctx, int64(scp.blackCache.Len()))
	scp.telemetry.ProcessorSpanCountBlackCacheCounter.Add(ctx, 1)
}

func rightHalfTraceID(id pcommon.TraceID) uint64 {
	return binary.LittleEndian.Uint64(id[8:])
}

func sharding(key uint64) uint32 {
	return uint32(key)
}

func (scp *spanCountProcessor) Start(ctx context.Context, host component.Host) error {
	return nil
}
func (scp *spanCountProcessor) Shutdown(ctx context.Context) error {
	scp.countCache.Stop()
	return nil
}
