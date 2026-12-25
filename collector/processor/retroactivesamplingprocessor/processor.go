// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor"

import (
	"context"
	"errors"
	"fmt"
	"github.com/go-viper/mapstructure/v2"
	confWatcher "github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider/watcher"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/cache"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampler"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/consumer"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"go.opentelemetry.io/collector/processor"
	"go.opentelemetry.io/otel/attribute"
	"go.opentelemetry.io/otel/metric"
	"go.uber.org/zap"
	"math"
	"runtime"
	"sync"
	"sync/atomic"
	"time"

	ticker "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/ticker"

	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/idbatcher"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/metadata"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"
)

// policy combines a sampling policy evaluator with the destinations to be
// used for that policy.
type policy struct {
	// name used to identify this policy instance.
	name string
	// evaluator that decides if a trace is sampled or not by this policy instance.
	evaluator sampling.PolicyEvaluator
	// attribute to use in the telemetry to denote the policy.
	attribute metric.MeasurementOption
	// todo appName
	appName    string
	policyType config.PolicyType
}

var confPrefix = "processors::retroactive_sampling"
var policyConfPrefix = confPrefix + "::" + "policies"
var emptyAppName = ""

// retroactiveSamplingSpanProcessor handles the incoming trace data and uses the given sampling
// policy to sample traces.
type retroactiveSamplingSpanProcessor struct {
	ctx context.Context

	set       processor.Settings
	telemetry *metadata.TelemetryBuilder
	logger    *zap.Logger

	nextConsumer        consumer.Traces
	maxNumTraces        uint64
	appPoliciesMap      map[string][]*policy
	policies            []*policy
	idToTrace           sync.Map
	policyTicker        ticker.TTicker
	tickerFrequency     time.Duration
	decisionBatcher     idbatcher.Batcher
	sampledIDCache      cache.Cache[bool]
	nonSampledIDCache   cache.Cache[bool]
	deleteChan          chan pcommon.TraceID
	numTracesOnMap      *atomic.Uint64
	recordSampledPolicy bool
	setPolicyRWMux      sync.RWMutex
	setPolicyMux        sync.Mutex
	pendingPolicy       []config.PolicyCfg
	traceSampler        sampler.TraceSampler
}

// spanAndScope a structure for holding information about span and its instrumentation scope.
// required for preserving the instrumentation library information while sampling.
// We use pointers there to fast find the span in the map.
type spanAndScope struct {
	span                 *ptrace.Span
	instrumentationScope *pcommon.InstrumentationScope
}

var (
	attrSampledTrue     = metric.WithAttributes(attribute.String("sampled", "true"))
	attrSampledFalse    = metric.WithAttributes(attribute.String("sampled", "false"))
	decisionToAttribute = map[sampling.Decision]metric.MeasurementOption{
		sampling.Sampled:          attrSampledTrue,
		sampling.NotSampled:       attrSampledFalse,
		sampling.InvertNotSampled: attrSampledFalse,
		sampling.InvertSampled:    attrSampledTrue,
	}
)

type Option func(*retroactiveSamplingSpanProcessor)

// newTracesProcessor returns a processor.TracesProcessor that will perform tail sampling according to the given
// configuration.
func newTracesProcessor(ctx context.Context, set processor.Settings, nextConsumer consumer.Traces, cfg Config) (processor.Traces, error) {
	telemetrySettings := set.TelemetrySettings
	telemetry, err := metadata.NewTelemetryBuilder(telemetrySettings, metadata.AttributesBuilderOptionsFunc(func(mb *metadata.TelemetryBuilder) {
		mb.Attributes = metric.WithAttributes(attribute.String("app_name", cfg.Services))
	}))

	if err != nil {
		return nil, err
	}
	nopCache := cache.NewNopDecisionCache[bool]()
	sampledDecisions := nopCache
	nonSampledDecisions := nopCache
	if cfg.DecisionCache.SampledCacheSize > 0 {
		sampledDecisions, err = cache.NewLRUDecisionCache[bool](cfg.DecisionCache.SampledCacheSize)
		if err != nil {
			return nil, err
		}
	}
	if cfg.DecisionCache.NonSampledCacheSize > 0 {
		nonSampledDecisions, err = cache.NewLRUDecisionCache[bool](cfg.DecisionCache.NonSampledCacheSize)
		if err != nil {
			return nil, err
		}
	}
	if cfg.CoordAddr == "" {
		return nil, errors.New("coord_addr must be set")
	}

	traceSampler, err := newTraceSampler(telemetrySettings, cfg)
	if err != nil {
		return nil, err
	}

	tsp := &retroactiveSamplingSpanProcessor{
		ctx:                 ctx,
		set:                 set,
		telemetry:           telemetry,
		nextConsumer:        nextConsumer,
		maxNumTraces:        cfg.NumTraces,
		sampledIDCache:      sampledDecisions,
		nonSampledIDCache:   nonSampledDecisions,
		logger:              telemetrySettings.Logger,
		recordSampledPolicy: cfg.RecordSampledPolicy,
		numTracesOnMap:      &atomic.Uint64{},
		deleteChan:          make(chan pcommon.TraceID, cfg.NumTraces),
		traceSampler:        traceSampler,
	}
	tsp.policyTicker = &ticker.PolicyTicker{OnTickFunc: tsp.samplingPolicyOnTick}

	for _, opt := range cfg.Options {
		opt(tsp)
	}

	if tsp.tickerFrequency == 0 {
		tsp.tickerFrequency = time.Second
	}

	if len(tsp.appPoliciesMap) == 0 {
		err := tsp.loadSamplingPolicy(cfg.PolicyCfgs)
		if err != nil {
			return nil, err
		}
	}

	if tsp.decisionBatcher == nil {
		// this will start a goroutine in the background, so we run it only if everything went
		// well in creating the policies
		numDecisionBatches := math.Max(1, cfg.DecisionWait.Seconds())
		inBatcher, err := idbatcher.New(uint64(numDecisionBatches), cfg.ExpectedNewTracesPerSec, uint64(2*runtime.NumCPU()))
		if err != nil {
			return nil, err
		}
		tsp.decisionBatcher = inBatcher
	}

	tsp.watchConfigUpdate(cfg.PolicyCfgs)

	return tsp, nil
}

// withDecisionBatcher sets the batcher used to sampler trace IDs for policy evaluation.
func withDecisionBatcher(batcher idbatcher.Batcher) Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.decisionBatcher = batcher
	}
}

// withPolicies sets the sampling policies to be used by the processor.
func withPolicies(policies []*policy) Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.policies = policies
	}
}

// withTickerFrequency sets the frequency at which the processor will evaluate the sampling policies.
func withTickerFrequency(frequency time.Duration) Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.tickerFrequency = frequency
	}
}

// WithSampledDecisionCache sets the cache which the processor uses to store recently sampled trace IDs.
func WithSampledDecisionCache(c cache.Cache[bool]) Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.sampledIDCache = c
	}
}

// WithNonSampledDecisionCache sets the cache which the processor uses to store recently non-sampled trace IDs.
func WithNonSampledDecisionCache(c cache.Cache[bool]) Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.nonSampledIDCache = c
	}
}

func withRecordPolicy() Option {
	return func(tsp *retroactiveSamplingSpanProcessor) {
		tsp.recordSampledPolicy = true
	}
}

func getPolicyEvaluator(settings component.TelemetrySettings, cfg *config.PolicyCfg) (sampling.PolicyEvaluator, error) {
	confKeyPrefix := policyConfPrefix + "::" + cfg.GetConfigKey()
	switch cfg.Type {
	case config.Composite:
		return getNewCompositePolicy(settings, &cfg.CompositeCfg, confKeyPrefix)
	case config.And:
		return getNewAndPolicy(settings, &cfg.AndCfg, confKeyPrefix)
	default:
		return getSharedPolicyEvaluator(settings, &cfg.SharedPolicyCfg, confKeyPrefix, true)
	}
}

func getSharedPolicyEvaluator(settings component.TelemetrySettings, cfg *config.SharedPolicyCfg, confKeyPrefix string, watchConfig bool) (sampling.PolicyEvaluator, error) {
	settings.Logger = settings.Logger.With(zap.Any("policy", cfg.Type))
	var evaluator sampling.PolicyEvaluator
	var confVal interface{}
	var err error
	switch cfg.Type {
	case config.AlwaysSample:
		evaluator = sampling.NewAlwaysSample(settings)
	case config.Latency:
		lfCfg := cfg.LatencyCfg
		confVal = lfCfg
		evaluator = sampling.NewLatency(settings, lfCfg.ThresholdMs, lfCfg.UpperThresholdmsMs)
	case config.NumericAttribute:
		nafCfg := cfg.NumericAttributeCfg
		confVal = nafCfg
		minValue := nafCfg.MinValue
		maxValue := nafCfg.MaxValue
		evaluator = sampling.NewNumericAttributeFilter(settings, nafCfg.Key, &minValue, &maxValue, nafCfg.InvertMatch)
	case config.Probabilistic:
		pCfg := cfg.ProbabilisticCfg
		confVal = pCfg
		evaluator = sampling.NewProbabilisticSampler(settings, pCfg.HashSalt, pCfg.SamplingPercentage)
	case config.StringAttribute:
		safCfg := cfg.StringAttributeCfg
		confVal = safCfg
		evaluator = sampling.NewStringAttributeFilter(settings, safCfg.Key, safCfg.Values, safCfg.EnabledRegexMatching, safCfg.CacheMaxSize, safCfg.InvertMatch)
	case config.StatusCode:
		scfCfg := cfg.StatusCodeCfg
		confVal = scfCfg
		evaluator, err = sampling.NewStatusCodeFilter(settings, scfCfg.StatusCodes)
		if err != nil {
			return nil, err
		}
	case config.RateLimiting:
		rlfCfg := cfg.RateLimitingCfg
		confVal = rlfCfg
		evaluator = sampling.NewRateLimiting(settings, rlfCfg.SpansPerSecond)
	case config.SpanCount:
		spCfg := cfg.SpanCountCfg
		confVal = spCfg
		evaluator = sampling.NewSpanCount(settings, spCfg.MinSpans, spCfg.MaxSpans)
	case config.TraceState:
		tsfCfg := cfg.TraceStateCfg
		confVal = tsfCfg
		evaluator = sampling.NewTraceStateFilter(settings, tsfCfg.Key, tsfCfg.Values)
	case config.BooleanAttribute:
		bafCfg := cfg.BooleanAttributeCfg
		confVal = bafCfg
		return sampling.NewBooleanAttributeFilter(settings, bafCfg.Key, bafCfg.Value, bafCfg.InvertMatch), nil
	case config.OTTLCondition:
		ottlfCfg := cfg.OTTLConditionCfg
		confVal = ottlfCfg
		evaluator, err = sampling.NewOTTLConditionFilter(settings, ottlfCfg.SpanConditions, ottlfCfg.SpanEventConditions, ottlfCfg.ErrorMode)
		if err != nil {
			return nil, err
		}
	case config.RateGuarantee:
		rgCfg := cfg.RateGuaranteeConfig
		confVal = rgCfg
		evaluator, err = sampling.NewRateGuaranteeSample(settings, rgCfg.Interval)
		if err != nil {
			return nil, err
		}
	default:
		return nil, fmt.Errorf("unknown sampling policy type %s", cfg.Type)
	}
	if watchConfig {
		confWatcher.WatchWithValue(confKeyPrefix, confVal, func(key string, newVal interface{}, oldVal any) {
			evaluator.UpdateConfig(settings, newVal)
		})
	}
	return evaluator, nil
}

type policyMetrics struct {
	idNotFoundOnMapCount, evaluateErrorCount, decisionSampled, decisionNotSampled int64
}

func (tsp *retroactiveSamplingSpanProcessor) loadSamplingPolicy(cfgs []config.PolicyCfg) error {
	telemetrySettings := tsp.set.TelemetrySettings
	componentID := tsp.set.ID.Name()

	cLen := 0
	appPoliciesMap := make(map[string][]*policy)
	policyAppAndNames := make(map[string]struct{}, len(cfgs))

	for _, cfg := range cfgs {
		if cfg.Name == "" {
			return errors.New("policy name cannot be empty")
		}

		if _, exists := policyAppAndNames[cfg.AppName+cfg.Name]; exists {
			return fmt.Errorf("duplicate policy name %q", cfg.Name)
		}
		policyAppAndNames[cfg.AppName+cfg.Name] = struct{}{}

		eval, err := getPolicyEvaluator(telemetrySettings, &cfg)
		if err != nil {
			return fmt.Errorf("failed to create policy evaluator for %q: %w", cfg.Name, err)
		}

		uniquePolicyName := cfg.Name
		if componentID != "" {
			uniquePolicyName = fmt.Sprintf("%s.%s", componentID, cfg.Name)
		}

		if _, ok := appPoliciesMap[cfg.AppName]; !ok {
			appPoliciesMap[cfg.AppName] = make([]*policy, 0)
		}
		appPoliciesMap[cfg.AppName] = append(appPoliciesMap[cfg.AppName], &policy{
			name:       cfg.Name,
			evaluator:  eval,
			appName:    cfg.AppName,
			policyType: cfg.Type,
			attribute:  metric.WithAttributes(attribute.String("policy", uniquePolicyName), attribute.String("policy_app_name", cfg.AppName)),
		})
		cLen++
	}

	tsp.appPoliciesMap = appPoliciesMap
	tsp.logger.Debug("Loaded sampling policy", zap.Int("policies.len", cLen))

	return nil
}

func (tsp *retroactiveSamplingSpanProcessor) SetSamplingPolicy(cfgs []config.PolicyCfg) {
	tsp.logger.Debug("Setting pending sampling policy", zap.Int("pending.len", len(cfgs)))

	tsp.setPolicyMux.Lock()
	defer tsp.setPolicyMux.Unlock()

	tsp.pendingPolicy = cfgs
}

func (tsp *retroactiveSamplingSpanProcessor) loadPendingSamplingPolicy() {
	tsp.setPolicyMux.Lock()
	defer tsp.setPolicyMux.Unlock()

	// Nothing pending, do nothing.
	pLen := len(tsp.pendingPolicy)
	if pLen == 0 {
		return
	}

	tsp.logger.Debug("Loading pending sampling policy", zap.Int("pending.len", pLen))

	err := tsp.loadSamplingPolicy(tsp.pendingPolicy)

	// Empty pending regardless of error. If policy is invalid, it will fail on
	// every tick, no need to do extra work and flood the log with errors.
	tsp.pendingPolicy = nil

	if err != nil {
		tsp.logger.Error("Failed to load pending sampling policy", zap.Error(err))
		tsp.logger.Debug("Continuing to use the previously loaded sampling policy")
	}
}

func (tsp *retroactiveSamplingSpanProcessor) samplingPolicyOnTick() {
	tsp.logger.Debug("Sampling Policy Evaluation ticked, current trace count", zap.Int("trace count", int(tsp.numTracesOnMap.Load())))

	tsp.telemetry.ProcessorRetroactiveSamplingSamplingTracesOnMemory.Record(tsp.ctx, int64(tsp.numTracesOnMap.Load()), tsp.telemetry.Attributes)

	ctx := context.Background()
	metrics := policyMetrics{}
	startTime := time.Now()

	batch, _ := tsp.decisionBatcher.CloseCurrentAndTakeFirstBatch()
	batchLen := len(batch)
	sampledTraceIdMap, err := tsp.traceSampler.Filter(batch)
	if err != nil {
		tsp.logger.Error("Failed to filter batch", zap.Error(err))
	}

	tsp.telemetry.ProcessorRetroactiveRequestSamplerFilterLatency.Record(tsp.ctx, int64(time.Since(startTime)/time.Millisecond), tsp.telemetry.Attributes)
	tsp.telemetry.ProcessorRetroactiveFilterSampledTidNum.Record(tsp.ctx, int64(len(sampledTraceIdMap)), tsp.telemetry.Attributes)
	tsp.telemetry.ProcessorRetroactiveRetroactiveBathSize.Record(tsp.ctx, int64(len(batch)), tsp.telemetry.Attributes)

	for _, id := range batch {
		d, ok := tsp.idToTrace.Load(id)
		if !ok {
			metrics.idNotFoundOnMapCount++
			continue
		}
		trace := d.(*sampling.TraceData)
		trace.DecisionTime = time.Now()

		decision := sampling.NotSampled
		if sampledTraceIdMap != nil {
			if _, ok := sampledTraceIdMap[id]; ok {
				decision = sampling.Sampled
				sampling.SetAttrOnResource(&trace.ReceivedBatches, "retroactive.sampled.policy", "retroactive")
			}
		}

		tsp.telemetry.ProcessorRetroactiveSamplingFinalCountTracesSampled.Add(tsp.ctx, 1, tsp.telemetry.Attributes, decisionToAttribute[decision])

		// Sampled or not, remove the batches
		trace.Lock()
		allSpans := trace.ReceivedBatches
		trace.FinalDecision = decision
		trace.ReceivedBatches = ptrace.NewTraces()
		trace.Unlock()

		if decision == sampling.Sampled {
			metrics.decisionSampled++
			tsp.releaseSampledTrace(ctx, id, allSpans)
		} else {
			metrics.decisionNotSampled++
		}

		tsp.dropTrace(id, time.Now())
	}

	tsp.telemetry.ProcessorRetroactiveSamplingSamplingTraceDroppedTooEarly.Add(tsp.ctx, metrics.idNotFoundOnMapCount, tsp.telemetry.Attributes)
	tsp.telemetry.ProcessorRetroactiveExtraSampledTidNum.Record(tsp.ctx, int64(len(sampledTraceIdMap))-metrics.decisionSampled, tsp.telemetry.Attributes)

	tsp.logger.Debug("Sampling policy evaluation completed",
		zap.Int("sampler.len", batchLen),
		zap.Int64("sampled", metrics.decisionSampled),
		zap.Int64("notSampled", metrics.decisionNotSampled),
		zap.Int64("filterSampledTidLen", int64(len(sampledTraceIdMap))),
		zap.Int64("droppedPriorToEvaluation", metrics.idNotFoundOnMapCount),
		zap.Int64("policyEvaluationErrors", metrics.evaluateErrorCount),
	)
}

func (tsp *retroactiveSamplingSpanProcessor) makeDecision(id pcommon.TraceID, trace *sampling.TraceData, metrics *policyMetrics) sampling.Decision {
	finalDecision := sampling.NotSampled
	samplingDecisions := map[sampling.Decision]*policy{
		sampling.Error:            nil,
		sampling.Sampled:          nil,
		sampling.NotSampled:       nil,
		sampling.InvertSampled:    nil,
		sampling.InvertNotSampled: nil,
	}

	ctx := context.Background()
	startTime := time.Now()
	appName := ""
	if serviceName, ok := trace.ReceivedBatches.ResourceSpans().At(0).Resource().Attributes().Get("service.name"); ok {
		appName = serviceName.AsString()
	}
	tsp.setPolicyRWMux.RLock()
	policies := tsp.appPoliciesMap[appName]
	tsp.setPolicyRWMux.RUnlock()

	if policies == nil {
		policies = tsp.appPoliciesMap[emptyAppName]
	}

	// Check all policies before making a final decision.
	for _, p := range policies {
		decision, err := p.evaluator.Evaluate(ctx, id, trace)
		latency := time.Since(startTime)
		tsp.telemetry.ProcessorRetroactiveSamplingSamplingDecisionLatency.Record(ctx, int64(latency/time.Microsecond), p.attribute)

		if err != nil {
			if samplingDecisions[sampling.Error] == nil {
				samplingDecisions[sampling.Error] = p
			}
			metrics.evaluateErrorCount++
			tsp.logger.Debug("Sampling policy error", zap.Error(err))
			continue
		}

		tsp.telemetry.ProcessorRetroactiveSamplingCountTracesSampled.Add(ctx, 1, p.attribute, decisionToAttribute[decision])
		// 采集采样决策的span数
		tsp.telemetry.ProcessorRetroactiveSamplingCountSpansSampled.Add(ctx, trace.SpanCount.Load(), p.attribute, decisionToAttribute[decision])

		// We associate the first policy with the sampling decision to understand what policy sampled a span
		if samplingDecisions[decision] == nil {
			samplingDecisions[decision] = p
		}
	}

	var sampledPolicy *policy

	// InvertNotSampled takes precedence over any other decision
	switch {
	case samplingDecisions[sampling.InvertNotSampled] != nil:
		finalDecision = sampling.NotSampled
	case samplingDecisions[sampling.Sampled] != nil:
		finalDecision = sampling.Sampled
		sampledPolicy = samplingDecisions[sampling.Sampled]
	case samplingDecisions[sampling.InvertSampled] != nil && samplingDecisions[sampling.NotSampled] == nil:
		finalDecision = sampling.Sampled
		sampledPolicy = samplingDecisions[sampling.InvertSampled]
	}

	if tsp.recordSampledPolicy && sampledPolicy != nil {
		sampling.SetAttrOnResource(&trace.ReceivedBatches, "retroactive.sampled.policy", sampledPolicy.name)
	}

	switch finalDecision {
	case sampling.Sampled:
		metrics.decisionSampled++
	case sampling.NotSampled:
		metrics.decisionNotSampled++
	}

	return finalDecision
}

func (tsp *retroactiveSamplingSpanProcessor) coordDecision(id pcommon.TraceID) {

}

// ConsumeTraces is required by the processor.Traces interface.
func (tsp *retroactiveSamplingSpanProcessor) ConsumeTraces(_ context.Context, td ptrace.Traces) error {
	resourceSpans := td.ResourceSpans()
	for i := 0; i < resourceSpans.Len(); i++ {
		tsp.processTraces(resourceSpans.At(i))
	}
	return nil
}

func (tsp *retroactiveSamplingSpanProcessor) groupSpansByTraceKey(resourceSpans ptrace.ResourceSpans) map[pcommon.TraceID][]spanAndScope {
	idToSpans := make(map[pcommon.TraceID][]spanAndScope)
	ilss := resourceSpans.ScopeSpans()
	for j := 0; j < ilss.Len(); j++ {
		scope := ilss.At(j)
		spans := scope.Spans()
		is := scope.Scope()
		spansLen := spans.Len()
		for k := 0; k < spansLen; k++ {
			span := spans.At(k)
			key := span.TraceID()
			idToSpans[key] = append(idToSpans[key], spanAndScope{
				span:                 &span,
				instrumentationScope: &is,
			})
		}
	}
	return idToSpans
}

func (tsp *retroactiveSamplingSpanProcessor) processTraces(resourceSpans ptrace.ResourceSpans) {
	currTime := time.Now()

	// Group spans per their traceId to minimize contention on idToTrace
	idToSpansAndScope := tsp.groupSpansByTraceKey(resourceSpans)
	var newTraceIDs int64
	var cacheSpans int64
	for id, spans := range idToSpansAndScope {
		// If the trace ID is in the sampled cache, short circuit the decision
		if _, ok := tsp.sampledIDCache.Get(id); ok {
			//tsp.logger.Debug("Trace ID is in the sampled cache", zap.Stringer("id", id))
			traceTd := ptrace.NewTraces()
			appendToTraces(traceTd, resourceSpans, spans)
			sampling.SetAttrOnResource(&traceTd, "retroactive.sampled.policy", "sampled_id_cache")
			tsp.releaseSampledTrace(tsp.ctx, id, traceTd)
			metric.WithAttributeSet(attribute.NewSet())
			tsp.telemetry.ProcessorRetroactiveSamplingEarlyReleasesFromCacheDecision.
				Add(tsp.ctx, int64(len(spans)), tsp.telemetry.Attributes, attrSampledTrue)
			continue
		}

		lenSpans := int64(len(spans))

		d, loaded := tsp.idToTrace.Load(id)
		var td *sampling.TraceData
		if !loaded {
			spanCount := &atomic.Int64{}
			spanCount.Store(lenSpans)

			td = &sampling.TraceData{
				ArrivalTime:     currTime,
				SpanCount:       spanCount,
				ReceivedBatches: ptrace.NewTraces(),
			}
		} else {
			td = d.(*sampling.TraceData)
			td.SpanCount.Add(lenSpans)
		}

		decision := td.FinalDecision
		metrics := &policyMetrics{}

		nTd := &sampling.TraceData{
			ArrivalTime:     td.ArrivalTime,
			SpanCount:       td.SpanCount,
			ReceivedBatches: ptrace.NewTraces(),
		}
		appendToTraces(nTd.ReceivedBatches, resourceSpans, spans)
		if decision != sampling.Sampled {
			decision = tsp.makeDecision(id, nTd, metrics)
			tsp.telemetry.ProcessorRetroactivePreSamplingCountTracesSampled.Add(tsp.ctx, 1, tsp.telemetry.Attributes, decisionToAttribute[decision])
		}
		tsp.telemetry.ProcessorRetroactiveSamplingSamplingPolicyEvaluationError.Add(tsp.ctx, metrics.evaluateErrorCount, tsp.telemetry.Attributes)

		if decision == sampling.Sampled {
			tsp.releaseSampledTrace(tsp.ctx, id, nTd.ReceivedBatches)
			// 上报到coordinator
			td.FinalDecision = sampling.Sampled
			tsp.traceSampler.Report(id)
			continue
		}

		if !loaded {
			if d, loaded = tsp.idToTrace.LoadOrStore(id, td); !loaded {
				newTraceIDs++
				cacheSpans += lenSpans
				tsp.decisionBatcher.AddToCurrentBatch(id)
				tsp.numTracesOnMap.Add(1)
				postDeletion := false
				for !postDeletion {
					select {
					case tsp.deleteChan <- id:
						postDeletion = true
					default:
						traceKeyToDrop := <-tsp.deleteChan
						tsp.dropTrace(traceKeyToDrop, currTime)
					}
				}
			} else {
				td = d.(*sampling.TraceData)
			}
		}

		td.Lock()
		finalDecision := td.FinalDecision
		if finalDecision != sampling.Sampled {
			appendToTraces(td.ReceivedBatches, resourceSpans, spans)
		}
		td.Unlock()

		if finalDecision == sampling.Sampled {
			traceTd := ptrace.NewTraces()
			appendToTraces(traceTd, resourceSpans, spans)
			tsp.releaseSampledTrace(tsp.ctx, id, traceTd)
		}

		if !td.DecisionTime.IsZero() {
			tsp.telemetry.ProcessorRetroactiveSamplingSamplingLateSpanAge.Record(tsp.ctx, int64(time.Since(td.DecisionTime)/time.Second), tsp.telemetry.Attributes)
		}
	}

	tsp.telemetry.ProcessorRetroactiveSamplingNewTraceIDReceived.Add(tsp.ctx, newTraceIDs, tsp.telemetry.Attributes)
	tsp.telemetry.ProcessorRetroactiveSamplingNewSpanReceived.Add(tsp.ctx, cacheSpans, tsp.telemetry.Attributes)
}

func (tsp *retroactiveSamplingSpanProcessor) Capabilities() consumer.Capabilities {
	return consumer.Capabilities{MutatesData: false}
}

// Start is invoked during sampler startup.
func (tsp *retroactiveSamplingSpanProcessor) Start(context.Context, component.Host) error {
	tsp.policyTicker.Start(tsp.tickerFrequency)
	return nil
}

// Shutdown is invoked during sampler shutdown.
func (tsp *retroactiveSamplingSpanProcessor) Shutdown(context.Context) error {
	tsp.logger.Debug("stopping retroactiveSamplingSpanProcessor")
	tsp.decisionBatcher.Stop()
	tsp.policyTicker.Stop()
	tsp.traceSampler.Stop()
	return nil
}

func (tsp *retroactiveSamplingSpanProcessor) dropTrace(traceID pcommon.TraceID, deletionTime time.Time) {
	var trace *sampling.TraceData
	if d, ok := tsp.idToTrace.Load(traceID); ok {
		trace = d.(*sampling.TraceData)
		tsp.idToTrace.Delete(traceID)
		// Subtract one from numTracesOnMap per https://godoc.org/sync/atomic#AddUint64
		tsp.numTracesOnMap.Add(^uint64(0))
	}
	if trace == nil {
		//tsp.logger.Debug("Attempt to delete trace ID not on table", zap.Stringer("id", traceID))
		return
	}

	tsp.telemetry.ProcessorRetroactiveSamplingSamplingTraceRemovalAge.Record(tsp.ctx, int64(deletionTime.Sub(trace.ArrivalTime)/time.Second), tsp.telemetry.Attributes)
}

// releaseSampledTrace sends the trace data to the next consumer. It
// additionally adds the trace ID to the cache of sampled trace IDs. If the
// trace ID is cached, it deletes the spans from the internal map.
func (tsp *retroactiveSamplingSpanProcessor) releaseSampledTrace(ctx context.Context, id pcommon.TraceID, td ptrace.Traces) {
	tsp.sampledIDCache.Put(id, true)
	if err := tsp.nextConsumer.ConsumeTraces(ctx, td); err != nil {
		tsp.logger.Warn(
			"Error sending spans to destination",
			zap.Error(err))
	}

	//_, ok := tsp.sampledIDCache.Get(id)
	//if ok {
	//	//依靠tid缓存，后续不在需要缓存到map中，所以删除，但是在删除之前，需要把缓存中可能存在的span上报
	//	if d, load := tsp.idToTrace.Load(id); load {
	//		cacheTd := d.(*sampling.TraceData)
	//		cacheTd.Lock()
	//		if cacheTd.ReceivedBatches.SpanCount() > 0 {
	//			traceTd := ptrace.NewTraces()
	//			cacheTd.ReceivedBatches.CopyTo(traceTd)
	//			cacheTd.FinalDecision = sampling.Sampled
	//			cacheTd.ReceivedBatches = ptrace.NewTraces()
	//			cacheTd.Unlock()
	//			if err := tsp.nextConsumer.ConsumeTraces(ctx, traceTd); err != nil {
	//				tsp.logger.Warn(
	//					"Error sending spans to destination",
	//					zap.Error(err))
	//			}
	//		} else {
	//			cacheTd.Unlock()
	//		}
	//
	//		tsp.dropTrace(id, time.Now())
	//	}
	//}
}

// releaseNotSampledTrace adds the trace ID to the cache of not sampled trace
// IDs. If the trace ID is cached, it deletes the spans from the internal map.
func (tsp *retroactiveSamplingSpanProcessor) releaseNotSampledTrace(id pcommon.TraceID) {
	//tsp.nonSampledIDCache.Put(id, true)
	//_, ok := tsp.nonSampledIDCache.Get(id)
	//if ok {
	//	tsp.dropTrace(id, time.Now())
	//}
	tsp.dropTrace(id, time.Now())

}

func (tsp *retroactiveSamplingSpanProcessor) watchConfigUpdate(cfgs []config.PolicyCfg) {
	confWatcher.WatchWithValue(policyConfPrefix, cfgs, func(key string, newVal any, oldVal any) {
		newCfgs := make([]config.PolicyCfg, 0)
		oldCfgs := make([]config.PolicyCfg, 0)
		err := mapstructure.Decode(newVal, &newCfgs)
		if err != nil {
			tsp.logger.Error("update policy config fail,: newVal map unable tu decode to policyCfg")
			return
		}
		err = mapstructure.Decode(oldVal, &oldCfgs)
		if err != nil {
			tsp.logger.Error("update policy config fail,: oldVal map unable tu decode to policyCfg")
			return
		}

		addCfgs, deleteCfgs := DiffPolicies(newCfgs, oldCfgs)
		tsp.addPolicyCfg(addCfgs)
		tsp.deletePolicyCfg(deleteCfgs)
		for _, cfg := range newCfgs {
			prefix := policyConfPrefix + "::" + cfg.GetConfigKey()
			switch cfg.Type {
			case config.Composite:
				notifyCompositePolicyConfigUpdate(prefix, &cfg.CompositeCfg)
			case config.And:
				notifyAndPolicyConfigUpdate(prefix, &cfg.AndCfg)
			default:
				notifyPolicyConfigUpdate(prefix, &cfg.SharedPolicyCfg)
			}
		}
	})
}

func (tsp *retroactiveSamplingSpanProcessor) addPolicyCfg(cfgs []config.PolicyCfg) {
	addCfgGroupByApp := make(map[string][]*policy)

	if len(cfgs) == 0 {
		return
	}

	tsp.logger.Info(fmt.Sprintf("add config: %v", cfgs))

	for _, pCfg := range cfgs {
		if pCfg.Name == "" {
			tsp.logger.Error("retroactiveSamplingSpanProcessor: addPolicyCfg: empty policy name")
			return
		}
		eval, err := getPolicyEvaluator(tsp.set.TelemetrySettings, &pCfg)
		if err != nil {
			tsp.logger.Error(fmt.Sprintf("failed to create policy evaluator for %q: %s", pCfg.Name, err))
		}

		componentID := tsp.set.ID.Name()
		uniquePolicyName := pCfg.Name
		if componentID != "" {
			uniquePolicyName = fmt.Sprintf("%s.%s", componentID, pCfg.Name)
		}

		if _, ok := addCfgGroupByApp[pCfg.AppName]; !ok {
			addCfgGroupByApp[pCfg.AppName] = make([]*policy, 0)
		}
		addCfgGroupByApp[pCfg.AppName] = append(addCfgGroupByApp[pCfg.AppName], &policy{
			name:       pCfg.Name,
			evaluator:  eval,
			appName:    pCfg.AppName,
			policyType: pCfg.Type,
			attribute:  metric.WithAttributes(attribute.String("policy", uniquePolicyName), attribute.String("policy_app_name", pCfg.AppName)),
		})
	}
	for app, policies := range addCfgGroupByApp {
		if _, ok := tsp.appPoliciesMap[app]; !ok {
			tsp.appPoliciesMap[app] = make([]*policy, 0)
		}
		tsp.setPolicyRWMux.Lock()
		tsp.appPoliciesMap[app] = append(tsp.appPoliciesMap[app], policies...)
		tsp.setPolicyRWMux.Unlock()
	}
}

func (tsp *retroactiveSamplingSpanProcessor) deletePolicyCfg(cfgs []config.PolicyCfg) {
	if len(cfgs) == 0 {
		return
	}
	tsp.logger.Info(fmt.Sprintf("delete config: %v", cfgs))

	// [app][configKey]struct{}
	deleteCfgMap := make(map[string]map[string]struct{})
	for _, pCfg := range cfgs {
		if deleteCfgMap[pCfg.AppName] == nil {
			deleteCfgMap[pCfg.AppName] = make(map[string]struct{})
		}
		deleteCfgMap[pCfg.AppName][pCfg.GetConfigKey()] = struct{}{}
	}

	for app, deletePolicyKeyMap := range deleteCfgMap {
		newTspAppPolicies := make([]*policy, 0)
		for _, p := range tsp.appPoliciesMap[app] {
			if _, ok := deletePolicyKeyMap[p.getConfigKey()]; !ok {
				newTspAppPolicies = append(newTspAppPolicies, p)
			}
		}
		tsp.setPolicyRWMux.Lock()
		tsp.appPoliciesMap[app] = newTspAppPolicies
		tsp.setPolicyRWMux.Unlock()
	}
}

func (p *policy) getConfigKey() string {
	return fmt.Sprintf("%s::%s::%s", p.appName, p.policyType, p.name)
}

func appendToTraces(dest ptrace.Traces, rss ptrace.ResourceSpans, spanAndScopes []spanAndScope) {
	rs := dest.ResourceSpans().AppendEmpty()
	rss.Resource().CopyTo(rs.Resource())

	scopePointerToNewScope := make(map[*pcommon.InstrumentationScope]*ptrace.ScopeSpans)
	for _, spanAndScope := range spanAndScopes {
		// If the scope of the spanAndScope is not in the map, add it to the map and the destination.
		if scope, ok := scopePointerToNewScope[spanAndScope.instrumentationScope]; !ok {
			is := rs.ScopeSpans().AppendEmpty()
			spanAndScope.instrumentationScope.CopyTo(is.Scope())
			scopePointerToNewScope[spanAndScope.instrumentationScope] = &is

			sp := is.Spans().AppendEmpty()
			spanAndScope.span.CopyTo(sp)
		} else {
			sp := scope.Spans().AppendEmpty()
			spanAndScope.span.CopyTo(sp)
		}
	}
}

func notifyCompositePolicyConfigUpdate(keyPrefix string, cfg *config.CompositeCfg) {
	confWatcher.Notify(keyPrefix, cfg)
	for i := range cfg.SubPolicyCfg {
		subPolicy := &cfg.SubPolicyCfg[i]
		prefix := keyPrefix + "::" + subPolicy.GetConfigKey()
		switch subPolicy.Type {
		case config.And:
			notifyAndPolicyConfigUpdate(prefix, &subPolicy.AndCfg)
		default:
			notifyPolicyConfigUpdate(prefix, &subPolicy.SharedPolicyCfg)
		}
	}
}

func notifyAndPolicyConfigUpdate(keyPrefix string, cfg *config.AndCfg) {
	confWatcher.Notify(keyPrefix, cfg)
	for i := range cfg.SubPolicyCfg {
		subPolicy := &cfg.SubPolicyCfg[i]
		prefix := keyPrefix + "::" + subPolicy.GetConfigKey()
		notifyPolicyConfigUpdate(prefix, &subPolicy.SharedPolicyCfg)
	}
}

func notifyPolicyConfigUpdate(keyPrefix string, cfg *config.SharedPolicyCfg) {
	switch cfg.Type {
	case config.AlwaysSample:
	case config.Latency:
		confWatcher.Notify(keyPrefix, cfg.LatencyCfg)
	case config.NumericAttribute:
		confWatcher.Notify(keyPrefix, cfg.NumericAttributeCfg)
	case config.Probabilistic:
		confWatcher.Notify(keyPrefix, cfg.ProbabilisticCfg)
	case config.StringAttribute:
		confWatcher.Notify(keyPrefix, cfg.StringAttributeCfg)
	case config.StatusCode:
		confWatcher.Notify(keyPrefix, cfg.StatusCodeCfg)
	case config.RateLimiting:
		confWatcher.Notify(keyPrefix, cfg.RateLimitingCfg)
	case config.SpanCount:
		confWatcher.Notify(keyPrefix, cfg.SpanCountCfg)
	case config.TraceState:
		confWatcher.Notify(keyPrefix, cfg.TraceStateCfg)
	case config.BooleanAttribute:
		confWatcher.Notify(keyPrefix, cfg.BooleanAttributeCfg)
	case config.OTTLCondition:
		confWatcher.Notify(keyPrefix, cfg.OTTLConditionCfg)
	case config.RateGuarantee:
		confWatcher.Notify(keyPrefix, cfg.RateGuaranteeConfig)
	default:
	}
}

func DiffPolicies(newCfgs, oldCfgs []config.PolicyCfg) ([]config.PolicyCfg, []config.PolicyCfg) {
	oldMap := make(map[string]config.PolicyCfg)
	newMap := make(map[string]config.PolicyCfg)

	added := make([]config.PolicyCfg, 0)
	deleted := make([]config.PolicyCfg, 0)
	for _, cfg := range oldCfgs {
		oldMap[cfg.GetConfigKey()] = cfg
	}
	for _, cfg := range newCfgs {
		newMap[cfg.GetConfigKey()] = cfg
	}

	for key := range newMap {
		if _, exists := oldMap[key]; !exists {
			added = append(added, newMap[key])
		}
	}

	for key := range oldMap {
		if _, exists := newMap[key]; !exists {
			deleted = append(deleted, oldMap[key])
		}
	}
	return added, deleted
}
