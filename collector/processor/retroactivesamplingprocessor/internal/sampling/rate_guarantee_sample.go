package sampling

import (
	"context"
	"fmt"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"go.uber.org/zap"
	"time"
)

// 兜底采集器, 同stringAttribute的匹配策略，匹配成功之后，确保n秒内有trace产生时至少采集一次
type rateGuaranteeSample struct {
	logger *zap.Logger

	leastSampledTraceNum int64

	interval int64

	targetSampleNum map[string]int64

	nextIntervalSecond int64

	evaluate func(string) bool
}

func NewRateGuaranteeSample(settings component.TelemetrySettings, interval int64) (PolicyEvaluator, error) {
	sampler := &rateGuaranteeSample{
		logger:               settings.Logger,
		interval:             interval,
		targetSampleNum:      make(map[string]int64),
		leastSampledTraceNum: 1,
	}

	sampler.genGuaranteeMatcher()

	return sampler, nil
}

func (rg *rateGuaranteeSample) Evaluate(_ context.Context, _ pcommon.TraceID, trace *TraceData) (Decision, error) {
	currSecond := time.Now().Unix()
	if rg.nextIntervalSecond <= currSecond {
		rg.nextIntervalSecond = currSecond + rg.interval
		for k := range rg.targetSampleNum {
			rg.targetSampleNum[k] = 0
		}
	}
	trace.Lock()
	defer trace.Unlock()

	batches := trace.ReceivedBatches
	return hasResourceOrSpanWithCondition(batches,
		func(resource pcommon.Resource) bool {
			return false
		},
		func(span ptrace.Span) bool {
			var target string
			if span.Kind() == ptrace.SpanKindServer {
				if route, ok := span.Attributes().Get("http.route"); ok && route.AsString() != "" {
					target = route.AsString()
				} else {
					service, serviceExist := span.Attributes().Get("rpc.service")
					method, methodExist := span.Attributes().Get("rpc.method")
					if serviceExist && methodExist && service.AsString() != "" && method.AsString() != "" {
						target = fmt.Sprintf("%s.%s", service.AsString(), method.AsString())
					}
				}
			}

			if target != "" {
				return rg.evaluate(target)
			}
			return false
		},
	), nil
}

func (rg *rateGuaranteeSample) UpdateConfig(_ component.TelemetrySettings, newVal interface{}) {
	rageGuaranteeCfg, ok := newVal.(config.RateGuaranteeConfig)
	if !ok {
		rg.logger.Error("updateConfig fail, unable to convert to rageGuaranteeCfg")
		return
	}
	rg.interval = rageGuaranteeCfg.Interval
}

func (rg *rateGuaranteeSample) genGuaranteeMatcher() {
	rg.evaluate = func(toMatch string) bool {
		num := rg.targetSampleNum[toMatch]
		if num < rg.leastSampledTraceNum {
			rg.targetSampleNum[toMatch] = num + 1
			rg.logger.Debug("rate guarantee match, url:" + toMatch)
			return true
		}
		return false
	}
}
