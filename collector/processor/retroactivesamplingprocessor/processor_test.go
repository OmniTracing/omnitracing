// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess

import (
	"context"
	"encoding/binary"
	"errors"
	"fmt"
	"github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider/watcher"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/confmap"
	"go.opentelemetry.io/collector/consumer"
	"go.opentelemetry.io/collector/pdata/plog"
	"go.opentelemetry.io/collector/pdata/pmetric"
	"go.opentelemetry.io/collector/pdata/pprofile"
	"go.opentelemetry.io/collector/processor"
	noopmetric "go.opentelemetry.io/otel/metric/noop"
	nooptrace "go.opentelemetry.io/otel/trace/noop"
	"go.uber.org/zap/zapcore"
	"log"
	"math/rand"
	"os"
	"sort"
	"sync"
	"sync/atomic"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.opentelemetry.io/collector/component/componenttest"
	"go.opentelemetry.io/collector/consumer/consumertest"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"go.opentelemetry.io/collector/processor/processortest"
	"go.opentelemetry.io/otel/attribute"
	"go.opentelemetry.io/otel/metric"
	"go.uber.org/zap"
	"go.uber.org/zap/zaptest/observer"

	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/idbatcher"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/metadata"
)

const (
	defaultTestDecisionWait = 30 * time.Second
	defaultNumTraces        = 100
)

var (
	testPolicy        = []config.PolicyCfg{{SharedPolicyCfg: config.SharedPolicyCfg{Name: "test-policy", Type: config.AlwaysSample}}}
	testLatencyPolicy = []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name:       "test-policy",
				Type:       config.Latency,
				LatencyCfg: config.LatencyCfg{ThresholdMs: 1},
			},
		},
	}
)

type TestPolicyEvaluator struct {
	Started       chan struct{}
	CouldContinue chan struct{}
	pe            sampling.PolicyEvaluator
}

func (t *TestPolicyEvaluator) Evaluate(ctx context.Context, traceID pcommon.TraceID, trace *sampling.TraceData) (sampling.Decision, error) {
	close(t.Started)
	<-t.CouldContinue
	return t.pe.Evaluate(ctx, traceID, trace)
}
func (t *TestPolicyEvaluator) UpdateConfig(settings component.TelemetrySettings, newVal interface{}) {
}

type spanInfo struct {
	span     ptrace.Span
	resource pcommon.Resource
	scope    pcommon.InstrumentationScope
}

func TestTraceIntegrity(t *testing.T) {
	const spanCount = 4
	// Generate trace with several spans with different scopes
	traces := ptrace.NewTraces()
	spans := make(map[pcommon.SpanID]spanInfo, 0)

	// Fill resource
	resourceSpans := traces.ResourceSpans().AppendEmpty()
	resource := resourceSpans.Resource()
	resourceSpans.Resource().Attributes().PutStr("key1", "value1")
	resourceSpans.Resource().Attributes().PutInt("key2", 0)

	// Fill scopeSpans 1
	scopeSpans := resourceSpans.ScopeSpans().AppendEmpty()
	scope := scopeSpans.Scope()
	scopeSpans.Scope().SetName("scope1")
	scopeSpans.Scope().Attributes().PutStr("key1", "value1")
	scopeSpans.Scope().Attributes().PutInt("key2", 0)

	// Add spans to scopeSpans 1
	span := scopeSpans.Spans().AppendEmpty()
	spanID := [8]byte{1, 2, 3, 4, 5, 6, 7, 8}
	span.SetSpanID(pcommon.SpanID(spanID))
	span.SetTraceID(pcommon.TraceID([16]byte{1, 2, 3, 4}))
	spans[spanID] = spanInfo{span: span, resource: resource, scope: scope}

	span = scopeSpans.Spans().AppendEmpty()
	spanID = [8]byte{9, 10, 11, 12, 13, 14, 15, 16}
	span.SetSpanID(pcommon.SpanID(spanID))
	span.SetTraceID(pcommon.TraceID([16]byte{5, 6, 7, 8}))
	spans[spanID] = spanInfo{span: span, resource: resource, scope: scope}

	// Fill scopeSpans 2
	scopeSpans = resourceSpans.ScopeSpans().AppendEmpty()
	scope = scopeSpans.Scope()
	scopeSpans.Scope().SetName("scope2")
	scopeSpans.Scope().Attributes().PutStr("key1", "value1")
	scopeSpans.Scope().Attributes().PutInt("key2", 0)

	// Add spans to scopeSpans 2
	span = scopeSpans.Spans().AppendEmpty()
	spanID = [8]byte{17, 18, 19, 20, 21, 22, 23, 24}
	span.SetSpanID(pcommon.SpanID(spanID))
	span.SetTraceID(pcommon.TraceID([16]byte{9, 10, 11, 12}))
	spans[spanID] = spanInfo{span: span, resource: resource, scope: scope}

	span = scopeSpans.Spans().AppendEmpty()
	spanID = [8]byte{25, 26, 27, 28, 29, 30, 31, 32}
	span.SetSpanID(pcommon.SpanID(spanID))
	span.SetTraceID(pcommon.TraceID([16]byte{13, 14, 15, 16}))
	spans[spanID] = spanInfo{span: span, resource: resource, scope: scope}

	require.Len(t, spans, spanCount)

	nextConsumer := new(consumertest.TracesSink)
	idb := newSyncIDBatcher()

	mpe1 := &mockPolicyEvaluator{}

	policies := []*policy{
		{name: "mock-policy-1", evaluator: mpe1, attribute: metric.WithAttributes(attribute.String("policy", "mock-policy-1"))},
	}

	cfg := Config{
		DecisionWait: defaultTestDecisionWait,
		NumTraces:    defaultNumTraces,
		Options: []Option{
			withDecisionBatcher(idb),
			withPolicies(policies),
		},
	}
	p, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), nextConsumer, cfg)
	require.NoError(t, err)

	require.NoError(t, p.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, p.Shutdown(context.Background()))
	}()

	mpe1.NextDecision = sampling.Sampled

	// Generate and deliver first span
	require.NoError(t, p.ConsumeTraces(context.Background(), traces))

	tsp := p.(*retroactiveSamplingSpanProcessor)

	// The first tick won't do anything
	tsp.policyTicker.OnTick()
	require.Equal(t, 0, mpe1.EvaluationCount)

	// This will cause policy evaluations on the first span
	tsp.policyTicker.OnTick()

	// Both policies should have been evaluated once
	require.Equal(t, 4, mpe1.EvaluationCount)

	consumed := nextConsumer.AllTraces()
	require.Len(t, consumed, 4)
	for _, trace := range consumed {
		require.Equal(t, 1, trace.SpanCount())
		require.Equal(t, 1, trace.ResourceSpans().Len())
		require.Equal(t, 1, trace.ResourceSpans().At(0).ScopeSpans().Len())
		require.Equal(t, 1, trace.ResourceSpans().At(0).ScopeSpans().At(0).Spans().Len())

		span := trace.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0)
		if spanInfo, ok := spans[span.SpanID()]; ok {
			require.Equal(t, spanInfo.span, span)
			require.Equal(t, spanInfo.resource, trace.ResourceSpans().At(0).Resource())
			require.Equal(t, spanInfo.scope, trace.ResourceSpans().At(0).ScopeSpans().At(0).Scope())
		} else {
			require.Fail(t, "Span not found")
		}
	}
}

func TestSequentialTraceArrival(t *testing.T) {
	traceIDs, batches := generateIDsAndBatches(128)
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:               uint64(2 * len(traceIDs)),
		ExpectedNewTracesPerSec: 64,
		PolicyCfgs:              testPolicy,
		Options: []Option{
			withTickerFrequency(time.Millisecond),
		},
	}
	sp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	require.NoError(t, err)

	err = sp.Start(context.Background(), componenttest.NewNopHost())
	require.NoError(t, err)
	defer func() {
		err = sp.Shutdown(context.Background())
		require.NoError(t, err)
	}()

	for _, batch := range batches {
		require.NoError(t, sp.ConsumeTraces(context.Background(), batch))
	}

	tsp := sp.(*retroactiveSamplingSpanProcessor)
	for i := range traceIDs {
		d, ok := tsp.idToTrace.Load(traceIDs[i])
		require.True(t, ok, "Missing expected traceId")
		v := d.(*sampling.TraceData)
		require.Equal(t, int64(i+1), v.SpanCount.Load(), "Incorrect number of spans for entry %d", i)
	}
}

func TestConcurrentTraceArrival(t *testing.T) {
	traceIDs, batches := generateIDsAndBatches(128)

	var wg sync.WaitGroup
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:               uint64(2 * len(traceIDs)),
		ExpectedNewTracesPerSec: 64,
		PolicyCfgs:              testPolicy,
		Options: []Option{
			withTickerFrequency(time.Millisecond),
		},
	}
	sp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	require.NoError(t, err)

	err = sp.Start(context.Background(), componenttest.NewNopHost())
	require.NoError(t, err)
	defer func() {
		err = sp.Shutdown(context.Background())
		require.NoError(t, err)
	}()

	// Limit the concurrency here to avoid creating too many goroutines and hit
	// https://github.com/open-telemetry/opentelemetry-collector-contrib/issues/9126
	concurrencyLimiter := make(chan struct{}, 128)
	defer close(concurrencyLimiter)
	for _, batch := range batches {
		// Add the same traceId twice.
		wg.Add(2)
		concurrencyLimiter <- struct{}{}
		go func(td ptrace.Traces) {
			assert.NoError(t, sp.ConsumeTraces(context.Background(), td))
			wg.Done()
			<-concurrencyLimiter
		}(batch)
		concurrencyLimiter <- struct{}{}
		go func(td ptrace.Traces) {
			assert.NoError(t, sp.ConsumeTraces(context.Background(), td))
			wg.Done()
			<-concurrencyLimiter
		}(batch)
	}

	wg.Wait()

	tsp := sp.(*retroactiveSamplingSpanProcessor)
	for i := range traceIDs {
		d, ok := tsp.idToTrace.Load(traceIDs[i])
		require.True(t, ok, "Missing expected traceId")
		v := d.(*sampling.TraceData)
		require.Equal(t, int64(i+1)*2, v.SpanCount.Load(), "Incorrect number of spans for entry %d", i)
	}
}

func TestConcurrentArrivalAndEvaluation(t *testing.T) {
	traceIDs, batches := generateIDsAndBatches(1)
	evalStarted := make(chan struct{})
	continueEvaluation := make(chan struct{})

	var wg sync.WaitGroup
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:               uint64(2 * len(traceIDs)),
		ExpectedNewTracesPerSec: 64,
		PolicyCfgs:              testLatencyPolicy,
		Options: []Option{
			withTickerFrequency(time.Millisecond),
		},
	}
	sp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	require.NoError(t, err)

	err = sp.Start(context.Background(), componenttest.NewNopHost())
	require.NoError(t, err)
	defer func() {
		err = sp.Shutdown(context.Background())
		require.NoError(t, err)
	}()

	tsp := sp.(*retroactiveSamplingSpanProcessor)
	tpe := &TestPolicyEvaluator{
		Started:       evalStarted,
		CouldContinue: continueEvaluation,
		pe:            tsp.policies[0].evaluator,
	}
	tsp.policies[0].evaluator = tpe

	for _, batch := range batches {
		wg.Add(1)
		go func(td ptrace.Traces) {
			for i := 0; i < 10; i++ {
				assert.NoError(t, tsp.ConsumeTraces(context.Background(), td))
			}
			<-evalStarted
			close(continueEvaluation)
			for i := 0; i < 10; i++ {
				assert.NoError(t, tsp.ConsumeTraces(context.Background(), td))
			}
			wg.Done()
		}(batch)
	}

	wg.Wait()
}

func TestSequentialTraceMapSize(t *testing.T) {
	traceIDs, batches := generateIDsAndBatches(210)
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:               defaultNumTraces,
		ExpectedNewTracesPerSec: 64,
		PolicyCfgs:              testPolicy,
		Options: []Option{
			withTickerFrequency(100 * time.Millisecond),
		},
	}
	sp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	require.NoError(t, err)

	err = sp.Start(context.Background(), componenttest.NewNopHost())
	require.NoError(t, err)
	defer func() {
		err = sp.Shutdown(context.Background())
		require.NoError(t, err)
	}()

	for _, batch := range batches {
		err = sp.ConsumeTraces(context.Background(), batch)
		require.NoError(t, err)
	}

	// On sequential insertion it is possible to know exactly which traces should be still on the map.
	tsp := sp.(*retroactiveSamplingSpanProcessor)
	for i := 0; i < len(traceIDs)-int(cfg.NumTraces); i++ {
		_, ok := tsp.idToTrace.Load(traceIDs[i])
		require.False(t, ok, "Found unexpected traceId[%d] still on map (id: %v)", i, traceIDs[i])
	}
}

func TestConcurrentTraceMapSize(t *testing.T) {
	watcher.InitWatcher(zap.NewNop())
	r, err := confmap.NewRetrieved(map[string]any{})
	require.NoError(t, err)
	watcher.InitConf(r)
	_, batches := generateIDsAndBatches(210)
	const maxSize = 100
	var wg sync.WaitGroup
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:                  uint64(maxSize),
		ExpectedNewTracesPerSec:    64,
		PolicyCfgs:                 testPolicy,
		CoordAddr:                  "localhost:50051",
		CoordReporterBatchInterval: 1 * time.Second,
		CoordReporterBatchSize:     512,
		BloomFalsePositives:        2500,
		Options: []Option{
			withTickerFrequency(100 * time.Millisecond),
		},
	}
	sp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	require.NoError(t, err)
	require.NotNil(t, sp)
	require.NoError(t, sp.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, sp.Shutdown(context.Background()))
	}()

	for _, batch := range batches {
		wg.Add(1)
		go func(td ptrace.Traces) {
			assert.NoError(t, sp.ConsumeTraces(context.Background(), td))
			wg.Done()
		}(batch)
	}

	wg.Wait()

	// Under concurrent insertion the evicted trace IDs are non-deterministic,
	// so assert bounded map size and exact counter consistency.
	cnt := 0
	tsp := sp.(*retroactiveSamplingSpanProcessor)
	require.NotNil(t, tsp)
	tsp.idToTrace.Range(func(_ any, _ any) bool {
		cnt++
		return true
	})
	require.Greater(t, cnt, 0)
	require.LessOrEqual(t, cnt, maxSize)
	require.LessOrEqual(t, tsp.numTracesOnMap.Load(), uint64(maxSize))
	require.Equal(t, uint64(cnt), tsp.numTracesOnMap.Load())
}

func TestMultipleBatchesAreCombinedIntoOne(t *testing.T) {
	idb := newSyncIDBatcher()
	msp := new(consumertest.TracesSink)

	cfg := Config{
		DecisionWait: defaultTestDecisionWait,
		NumTraces:    defaultNumTraces,
		PolicyCfgs: []config.PolicyCfg{
			{
				SharedPolicyCfg: config.SharedPolicyCfg{
					Name: "always",
					Type: config.AlwaysSample,
				},
			},
		},
		Options: []Option{
			withDecisionBatcher(idb),
		},
	}
	p, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), msp, cfg)
	require.NoError(t, err)

	require.NoError(t, p.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, p.Shutdown(context.Background()))
	}()

	traceIDs, batches := generateIDsAndBatches(3)
	for _, batch := range batches {
		require.NoError(t, p.ConsumeTraces(context.Background(), batch))
	}

	tsp := p.(*retroactiveSamplingSpanProcessor)
	tsp.policyTicker.OnTick() // the first tick always gets an empty batch
	tsp.policyTicker.OnTick()

	require.Len(t, msp.AllTraces(), 3, "There should be three batches, one for each trace")

	expectedSpanIDs := make(map[int][]pcommon.SpanID)
	expectedSpanIDs[0] = []pcommon.SpanID{
		uInt64ToSpanID(uint64(1)),
	}
	expectedSpanIDs[1] = []pcommon.SpanID{
		uInt64ToSpanID(uint64(2)),
		uInt64ToSpanID(uint64(3)),
	}
	expectedSpanIDs[2] = []pcommon.SpanID{
		uInt64ToSpanID(uint64(4)),
		uInt64ToSpanID(uint64(5)),
		uInt64ToSpanID(uint64(6)),
	}

	receivedTraces := msp.AllTraces()
	for i, traceID := range traceIDs {
		trace := findTrace(t, receivedTraces, traceID)
		require.Equal(t, i+1, trace.SpanCount(), "The trace should have all of its spans in a single batch")

		expected := expectedSpanIDs[i]
		got := collectSpanIDs(trace)

		// might have received out of order, sort for comparison
		sort.Slice(got, func(i, j int) bool {
			bytesA := got[i]
			a := binary.BigEndian.Uint64(bytesA[:])
			bytesB := got[j]
			b := binary.BigEndian.Uint64(bytesB[:])
			return a < b
		})

		require.Equal(t, expected, got)
	}
}

func TestSetSamplingPolicy(t *testing.T) {
	idb := newSyncIDBatcher()
	msp := new(consumertest.TracesSink)

	cfg := Config{
		DecisionWait: defaultTestDecisionWait,
		NumTraces:    defaultNumTraces,
		PolicyCfgs: []config.PolicyCfg{
			{
				SharedPolicyCfg: config.SharedPolicyCfg{
					Name: "always",
					Type: config.AlwaysSample,
				},
			},
		},
		Options: []Option{
			withDecisionBatcher(idb),
		},
	}
	p, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), msp, cfg)
	require.NoError(t, err)

	require.NoError(t, p.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, p.Shutdown(context.Background()))
	}()

	tsp := p.(*retroactiveSamplingSpanProcessor)

	assert.Len(t, tsp.policies, 1)

	tsp.policyTicker.OnTick()

	assert.Len(t, tsp.policies, 1)

	cfgs := []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "always",
				Type: config.AlwaysSample,
			},
		},
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "everything",
				Type: config.AlwaysSample,
			},
		},
	}
	tsp.SetSamplingPolicy(cfgs)

	assert.Len(t, tsp.policies, 1)

	tsp.policyTicker.OnTick()

	assert.Len(t, tsp.policies, 2)

	// Duplicate policy name.
	cfgs = []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "always",
				Type: config.AlwaysSample,
			},
		},
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "everything",
				Type: config.AlwaysSample,
			},
		},
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "everything",
				Type: config.AlwaysSample,
			},
		},
	}
	tsp.SetSamplingPolicy(cfgs)

	assert.Len(t, tsp.policies, 2)

	tsp.policyTicker.OnTick()

	// Should revert sampling policy.
	assert.Len(t, tsp.policies, 2)
}

func TestSubSecondDecisionTime(t *testing.T) {
	// prepare
	msp := new(consumertest.TracesSink)
	tsp, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), msp, Config{
		DecisionWait: 500 * time.Millisecond,
		NumTraces:    defaultNumTraces,
		PolicyCfgs:   testPolicy,
	})
	require.NoError(t, err)

	// speed up the test a bit
	tsp.(*retroactiveSamplingSpanProcessor).tickerFrequency = 10 * time.Millisecond

	require.NoError(t, tsp.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, tsp.Shutdown(context.Background()))
	}()

	// test
	require.NoError(t, tsp.ConsumeTraces(context.Background(), simpleTraces()))

	// verify
	require.Eventually(t, func() bool {
		return len(msp.AllTraces()) == 1
	}, time.Second, 10*time.Millisecond)
}

func TestPolicyLoggerAddsPolicyName(t *testing.T) {
	// prepare
	zc, logs := observer.New(zap.DebugLevel)
	logger := zap.New(zc)

	set := componenttest.NewNopTelemetrySettings()
	set.Logger = logger

	cfg := &config.SharedPolicyCfg{
		Type: config.AlwaysSample, // we test only one evaluator
	}

	evaluator, err := getSharedPolicyEvaluator(set, cfg, "", false)
	require.NoError(t, err)

	// test
	_, err = evaluator.Evaluate(context.Background(), pcommon.TraceID{}, nil)
	require.NoError(t, err)

	// verify
	assert.Len(t, logs.All(), 1)
	assert.Equal(t, config.AlwaysSample, logs.All()[0].ContextMap()["policy"])
}

func TestDuplicatePolicyName(t *testing.T) {
	// prepare
	msp := new(consumertest.TracesSink)

	alwaysSample := config.SharedPolicyCfg{
		Name: "always_sample",
		Type: config.AlwaysSample,
	}

	_, err := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), msp, Config{
		DecisionWait: defaultTestDecisionWait,
		NumTraces:    defaultNumTraces,
		PolicyCfgs: []config.PolicyCfg{
			{SharedPolicyCfg: alwaysSample},
			{SharedPolicyCfg: alwaysSample},
		},
	})

	// verify
	assert.Equal(t, err, errors.New(`duplicate policy name "always_sample"`))
}

func TestDecisionPolicyMetrics(t *testing.T) {
	traceIDs, batches := generateIDsAndBatches(10)
	policy := []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name:             "test-policy",
				Type:             config.Probabilistic,
				ProbabilisticCfg: config.ProbabilisticCfg{SamplingPercentage: 50},
			},
		},
	}
	cfg := Config{
		DecisionWait:            defaultTestDecisionWait,
		NumTraces:               uint64(2 * len(traceIDs)),
		ExpectedNewTracesPerSec: 64,
		PolicyCfgs:              policy,
	}
	sp, _ := newTracesProcessor(context.Background(), processortest.NewNopSettings(metadata.Type), consumertest.NewNop(), cfg)
	tsp := sp.(*retroactiveSamplingSpanProcessor)
	require.NoError(t, tsp.Start(context.Background(), componenttest.NewNopHost()))
	defer func() {
		require.NoError(t, tsp.Shutdown(context.Background()))
	}()
	metrics := &policyMetrics{}

	for i, id := range traceIDs {
		sb := &sampling.TraceData{
			ArrivalTime:     time.Now(),
			ReceivedBatches: batches[i],
		}

		_ = tsp.makeDecision(id, sb, metrics)
	}
	assert.EqualValues(t, 5, metrics.decisionSampled)
	assert.EqualValues(t, 5, metrics.decisionNotSampled)
	assert.EqualValues(t, 0, metrics.idNotFoundOnMapCount)
	assert.EqualValues(t, 0, metrics.evaluateErrorCount)
}

var (
	StringAttributeKey = "retroactive"
	StringAttributeV1  = "p1"
	StringAttributeV2  = "p2"
)

// 测试场景描述：
// 生成两个回溯采样实例，表示两个不同的collector p1 和 p2，他们都是缓存tid 60s，缓存trace数15w，
// 随机生成15w个traceId，每个trace随机分配2～50个span，并将span随机分为1～4批，并将所有批次的span顺序打乱，以模拟一个trace，多批span在不同时间点上报的场景
// 并且生成的每个trace会以50%的概率，对该trace中的某一批span附带标签retroactive，携带该标签的trace表示应该被采样，并且标签按50%的概率分为retroactive:p1 或者 retroactive:p2，p1则表示会被p1的collector确定采样，p2则是p2的collector确定采样
// 将所有批次的span分为两份，开两个go routine 并行上报所有span给p1和p2 collector
// 这样一个trace的几份span将可能同时或者先后到达p1或者p2
// 假设现在有个trace，有多批span，那么他可能
// 1. 某一批span到达collector，没有携带标签，决策不采样，放入缓存。由后续携带标签span到达p1或者p2，决定采样后上报coordinator，缓存到期后从coordinator获取到该id需要被采样，进行上报
// 2. 某一批span到达collector，没有携带标签，决策不采样，放入缓存。由后续携带标签span到达p1或者p2，没有被采样，缓存到期后从缓存中删除
// 3. 某一批span到达collector，携带特点标签，决策采样，那么当前批次的span直接上报，不放入缓存
// 最终测试结果，两个collector上报的trace数和span数应该一致
func TestRetroactiveDecision(t *testing.T) {

	p1 := []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "test-retroactive-01",
				Type: config.StringAttribute,
				StringAttributeCfg: config.StringAttributeCfg{
					Key:    StringAttributeKey,
					Values: []string{StringAttributeV1},
				},
			},
		},
	}

	p2 := []config.PolicyCfg{
		{
			SharedPolicyCfg: config.SharedPolicyCfg{
				Name: "test-retroactive-02",
				Type: config.StringAttribute,
				StringAttributeCfg: config.StringAttributeCfg{
					Key:    StringAttributeKey,
					Values: []string{StringAttributeV2},
				},
			},
		},
	}

	cfg1 := Config{
		DecisionWait:               60 * time.Second,
		NumTraces:                  uint64(1000),
		ExpectedNewTracesPerSec:    2,
		PolicyCfgs:                 p1,
		CoordAddr:                  "localhost:50051",
		CoordReporterBatchInterval: 1 * time.Second,
		CoordReporterBatchSize:     512,
		BloomFalsePositives:        2500,
		DecisionCache: DecisionCacheConfig{
			SampledCacheSize: 10,
		},
	}
	cfg2 := Config{
		DecisionWait:               60 * time.Second,
		NumTraces:                  uint64(1000),
		ExpectedNewTracesPerSec:    2,
		PolicyCfgs:                 p2,
		CoordAddr:                  "localhost:50051",
		CoordReporterBatchInterval: 1 * time.Second,
		CoordReporterBatchSize:     512,
		BloomFalsePositives:        2500,
		DecisionCache: DecisionCacheConfig{
			SampledCacheSize: 10,
		},
	}
	//cfg2 := Config{
	//	DecisionWait:               60 * time.Second,
	//	NumTraces:                  uint64(150000),
	//	ExpectedNewTracesPerSec:    64,
	//	PolicyCfgs:                 p2,
	//	CoordAddr:                  "localhost:50051",
	//	CoordReporterBatchInterval: 1 * time.Second,
	//	CoordReporterBatchSize:     512,
	//	BloomFalsePositives:        6000,
	//	DecisionCache: DecisionCacheConfig{
	//		SampledCacheSize: 60000,
	//	},
	//}

	//traceIDs1, batches1 := generateIDsAndBatchesAttributes10(StringAttributeKey, StringAttributeV1)
	//traceIDs2, batches2 := generateIDsAndBatchesAttributes10(StringAttributeKey, StringAttributeV2)

	//var batches []ptrace.Traces
	//batches = append(batches, batches1...)
	//batches = append(batches, batches2...)
	//var tids []pcommon.TraceID
	//tids = append(tids, traceIDs1...)
	//tids = append(tids, traceIDs2...)
	//allTraceCount := 150000
	allTraceCount := 150

	testTraceResult := mockTraceGenReport(allTraceCount, 2, 50)
	//testTraceResult := mockTraceGenReportSameTid(allTraceCount, 2, 50)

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

	nextConsumerTest1 := NewCoordinatorConsumerTest(allTraceCount, "next1", testTraceResult.SampledTidCount, testTraceResult.SampledSpanCount, logger)
	nextConsumerTest2 := NewCoordinatorConsumerTest(allTraceCount, "next2", testTraceResult.SampledTidCount, testTraceResult.SampledSpanCount, logger)

	setting := processor.Settings{
		ID:                component.NewID(typ),
		TelemetrySettings: teleSetting,
		BuildInfo:         component.NewDefaultBuildInfo(),
	}
	watcher.InitWatcher(setting.Logger)

	sp1, _ := newTracesProcessor(context.Background(), setting, nextConsumerTest1, cfg1)
	sp2, _ := newTracesProcessor(context.Background(), setting, nextConsumerTest2, cfg2)

	tsp1 := sp1.(*retroactiveSamplingSpanProcessor)
	tsp2 := sp2.(*retroactiveSamplingSpanProcessor)

	require.NoError(t, tsp1.Start(context.Background(), componenttest.NewNopHost()))
	require.NoError(t, tsp2.Start(context.Background(), componenttest.NewNopHost()))
	t.Log("batches size:", len(testTraceResult.batches))

	bl := len(testTraceResult.batches) / 2
	b1 := testTraceResult.batches[:bl]
	b2 := testTraceResult.batches[bl:]
	start := time.Now().Unix()
	var wg sync.WaitGroup
	reportBatch := func(batch []ptrace.Traces) {
		for _, trace := range batch {
			err := tsp1.ConsumeTraces(context.Background(), trace)
			if err != nil {
				t.Fatal(err)
				return
			}

			err = tsp2.ConsumeTraces(context.Background(), trace)
			if err != nil {
				t.Fatal(err)
				return
			}
			time.Sleep(300 * time.Millisecond)
		}
	}

	wg.Add(1)
	go func() {
		reportBatch(b1)
		wg.Done()
	}()

	wg.Add(1)
	go func() {
		reportBatch(b2)
		wg.Done()
	}()

	go func() {
		wg.Wait()
		t.Logf("reprot all batch cost : %d", time.Now().Unix()-start)
	}()
	//
	//go func() {
	//	for _, trace := range testTraceResult.batches {
	//		err := tsp1.ConsumeTraces(context.Background(), trace)
	//		if err != nil {
	//			t.Fatal(err)
	//			return
	//		}
	//		err = tsp2.ConsumeTraces(context.Background(), trace)
	//		if err != nil {
	//			t.Fatal(err)
	//			return
	//		}
	//		time.Sleep(1 * time.Millisecond)
	//	}
	//}()

	wait := 0
	for wait < 350 {
		wait++
		t.Log(nextConsumerTest1.PrintRes()+"all span count : ", testTraceResult.AllSpanCount)
		t.Log(nextConsumerTest2.PrintRes()+"all span count : ", testTraceResult.AllSpanCount)

		if nextConsumerTest1.TestRes() && nextConsumerTest2.TestRes() {
			break
		}
		time.Sleep(1 * time.Second)
	}
	if !nextConsumerTest1.TestRes() || !nextConsumerTest2.TestRes() {
		t.Fatal("not all spans sampled," + nextConsumerTest1.PrintRes() + " " + nextConsumerTest2.PrintRes())
	}
	require.NoError(t, tsp1.Shutdown(context.Background()))
	require.NoError(t, tsp2.Shutdown(context.Background()))
}

func collectSpanIDs(trace ptrace.Traces) []pcommon.SpanID {
	var spanIDs []pcommon.SpanID

	for i := 0; i < trace.ResourceSpans().Len(); i++ {
		ilss := trace.ResourceSpans().At(i).ScopeSpans()

		for j := 0; j < ilss.Len(); j++ {
			ils := ilss.At(j)

			for k := 0; k < ils.Spans().Len(); k++ {
				span := ils.Spans().At(k)
				spanIDs = append(spanIDs, span.SpanID())
			}
		}
	}

	return spanIDs
}

func findTrace(t *testing.T, a []ptrace.Traces, traceID pcommon.TraceID) ptrace.Traces {
	for _, batch := range a {
		id := batch.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0).TraceID()
		if traceID == id {
			return batch
		}
	}
	t.Fatalf("Trace was not received. TraceId %s", traceID)
	return ptrace.Traces{}
}

func generateIDsAndBatches(numIDs int) ([]pcommon.TraceID, []ptrace.Traces) {
	traceIDs := make([]pcommon.TraceID, numIDs)
	spanID := 0
	var tds []ptrace.Traces
	for i := 0; i < numIDs; i++ {
		traceIDs[i] = generateRandomTraceID()
		//traceIDs[i] = uInt64ToTraceID(uint64(i))
		// Send each span in a separate batch
		for j := 0; j <= i; j++ {
			td := simpleTraces()
			span := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0)
			span.SetTraceID(traceIDs[i])

			spanID++
			span.SetSpanID(uInt64ToSpanID(uint64(spanID)))
			tds = append(tds, td)
		}
	}

	return traceIDs, tds
}

// 特定测试traces，有10个tid,每个tid依次有1,2,3...10个span,共55个span，从第5个tid开始,第5，6个span设置特点attributes，使其计算能够被采样
func generateIDsAndBatchesAttributes10(key string, val string) ([]pcommon.TraceID, []ptrace.Traces) {
	numIDs := 10
	traceIDs := make([]pcommon.TraceID, numIDs)
	spanID := 0
	var tds []ptrace.Traces
	for i := 0; i < numIDs; i++ {
		traceIDs[i] = generateRandomTraceID()
		//traceIDs[i] = uInt64ToTraceID(uint64(i))
		// Send each span in a separate batch
		for j := 0; j <= i; j++ {
			td := simpleTraces()
			span := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0)
			span.SetTraceID(traceIDs[i])

			spanID++
			span.SetSpanID(uInt64ToSpanID(uint64(spanID)))
			if j == 5 || j == 6 {
				span.Attributes().PutStr(key, val)
			}
			tds = append(tds, td)
		}
	}
	return traceIDs, tds
}

// 相同tid放在一个traceData的span中
func generateIDsAndBatchesAttributesSameTidSpanInBatch(key string, val string) ([]pcommon.TraceID, []ptrace.Traces) {
	numIDs := 10
	traceIDs := make([]pcommon.TraceID, numIDs)
	spanID := 1
	var tds []ptrace.Traces
	for i := 0; i < numIDs; i++ {
		traceIDs[i] = generateRandomTraceID()
		//traceIDs[i] = uInt64ToTraceID(uint64(i))
		// Send each span in a separate batch
		td := simpleTracesWithID(traceIDs[i])
		span := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0)
		span.SetTraceID(traceIDs[i])
		for j := 1; j <= i; j++ {
			spanID++
			sp := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().AppendEmpty()
			sp.SetSpanID(uInt64ToSpanID(uint64(spanID)))
			sp.SetTraceID(traceIDs[i])
			if j == 5 || j == 6 {
				sp.Attributes().PutStr(key, val)
			}
		}
		tds = append(tds, td)
	}

	return traceIDs, tds
}

type TestTraceResult struct {
	AllIdCount       int
	AllSpanCount     int
	SampledTidCount  int
	SampledSpanCount int
	batches          []ptrace.Traces
}

// 随机生成10000个tid，每个tid随机1-20个span，分布在不同批次，并起其中会有部分span携带条件，使其能够被采集， 并起不同批次不是顺序存放，即一个tid可能分布在不同时间点上报
func mockTraceGenReport(tidNum int, minSpan int, maxSpan int) *TestTraceResult {
	var tds []ptrace.Traces
	sampledCount := 0
	sampledSpanCount := 0
	allSpanCount := 0
	sampledP1Count := 0
	sampledP2Count := 0
	for i := 0; i < tidNum; i++ {
		tid := generateRandomTraceID()
		sampled := tid[0]&1 == 1
		p1 := tid[0]&2 == 2
		//fmt.Println("mockTraceGenReport sampled : ", sampled, "p1 :  ", p1)
		spanNum := rand.Intn(maxSpan-minSpan+1) + minSpan
		// 随机分为1~4批,每批n个span
		batchSizes := randomBatchSizes(spanNum)
		for bi, sizes := range batchSizes {
			td := ptrace.NewTraces()
			td.ResourceSpans().AppendEmpty().ScopeSpans().AppendEmpty()

			for j := 0; j < sizes; j++ {
				sp := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().AppendEmpty()
				sp.SetSpanID(generateRandomSpanID())
				sp.SetTraceID(tid)
				if sampled && bi == 0 {
					if p1 {
						sp.Attributes().PutStr(StringAttributeKey, StringAttributeV1)
					} else {
						sp.Attributes().PutStr(StringAttributeKey, StringAttributeV2)
					}
				}
			}
			tds = append(tds, td)
		}
		if sampled {
			sampledCount++
			sampledSpanCount += spanNum
			if p1 {
				sampledP1Count++
			} else {
				sampledP2Count++
			}
		}
		allSpanCount += spanNum
	}
	rand.Shuffle(len(tds), func(i, j int) {
		tds[i], tds[j] = tds[j], tds[i]
	})
	fmt.Printf("sampled p1 count %d, p2 count %d \n", sampledP1Count, sampledP2Count)

	return &TestTraceResult{
		SampledTidCount:  sampledCount,
		SampledSpanCount: sampledSpanCount,
		batches:          tds,
		AllIdCount:       tidNum,
		AllSpanCount:     allSpanCount,
	}

}

func mockTraceGenReportSameTid(tidNum int, minSpan int, maxSpan int) *TestTraceResult {
	var tds []ptrace.Traces
	sampledCount := 1
	sampledSpanCount := 0
	allSpanCount := 0
	tid := generateRandomTraceID()
	for i := 0; i < tidNum; i++ {
		spanNum := rand.Intn(maxSpan-minSpan+1) + minSpan
		// 随机分为1~4批,每批n个span
		batchSizes := randomBatchSizes(spanNum)
		for _, sizes := range batchSizes {
			td := ptrace.NewTraces()
			td.ResourceSpans().AppendEmpty().ScopeSpans().AppendEmpty()
			p1 := false
			if sizes&2 == 2 {
				p1 = true
			}
			for j := 0; j < sizes; j++ {
				sp := td.ResourceSpans().At(0).ScopeSpans().At(0).Spans().AppendEmpty()
				sp.SetSpanID(generateRandomSpanID())
				sp.SetTraceID(tid)
				if p1 {
					sp.Attributes().PutStr(StringAttributeKey, StringAttributeV1)
				} else {
					sp.Attributes().PutStr(StringAttributeKey, StringAttributeV2)
				}
			}
			tds = append(tds, td)
		}
		sampledSpanCount += spanNum
		allSpanCount += spanNum
	}
	rand.Shuffle(len(tds), func(i, j int) {
		tds[i], tds[j] = tds[j], tds[i]
	})

	return &TestTraceResult{
		SampledTidCount:  sampledCount,
		SampledSpanCount: sampledSpanCount,
		batches:          tds,
		AllIdCount:       1,
		AllSpanCount:     allSpanCount,
	}

}

func TestRandomBatchSizes(t *testing.T) {
	for i := 1; i <= 50; i++ {
		t.Logf("i = %d, batchSize = %d", i, randomBatchSizes(i))
	}

}

func randomBatchSizes(spanNum int) []int {
	if spanNum <= 0 {
		return nil
	}

	// 最多不能超过 spanNum 个批次
	maxBatchCount := 4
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

func TestRandShuffe(t *testing.T) {
	// 初始化随机数种子
	//rand.Seed(time.Now().UnixNano())

	// 示例数组
	arr := []int{1, 2, 3, 4, 5, 6, 7, 8, 9, 10}

	// 打乱数组
	rand.Shuffle(len(arr), func(i, j int) {
		arr[i], arr[j] = arr[j], arr[i] // 交换元素
	})

	// 打印打乱后的数组
	fmt.Println(arr)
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
func uInt64ToTraceID(id uint64) pcommon.TraceID {
	traceID := [16]byte{}
	binary.BigEndian.PutUint64(traceID[:8], id)
	binary.BigEndian.PutUint64(traceID[8:], id+1)
	return pcommon.TraceID(traceID)
}

// uInt64ToSpanID converts the uint64 representation of a SpanID to pcommon.SpanID.
func uInt64ToSpanID(id uint64) pcommon.SpanID {
	spanID := [8]byte{}
	binary.BigEndian.PutUint64(spanID[:], id)
	return pcommon.SpanID(spanID)
}

type mockPolicyEvaluator struct {
	NextDecision    sampling.Decision
	NextError       error
	EvaluationCount int
}

var _ sampling.PolicyEvaluator = (*mockPolicyEvaluator)(nil)

func (m *mockPolicyEvaluator) Evaluate(context.Context, pcommon.TraceID, *sampling.TraceData) (sampling.Decision, error) {
	m.EvaluationCount++
	return m.NextDecision, m.NextError
}
func (m *mockPolicyEvaluator) UpdateConfig(settings component.TelemetrySettings, newVal interface{}) {
}

type syncIDBatcher struct {
	sync.Mutex
	openBatch idbatcher.Batch
	batchPipe chan idbatcher.Batch
}

var _ idbatcher.Batcher = (*syncIDBatcher)(nil)

func newSyncIDBatcher() idbatcher.Batcher {
	batches := make(chan idbatcher.Batch, 1)
	batches <- nil
	return &syncIDBatcher{
		batchPipe: batches,
	}
}

func (s *syncIDBatcher) AddToCurrentBatch(id pcommon.TraceID) {
	s.Lock()
	s.openBatch = append(s.openBatch, id)
	s.Unlock()
}

func (s *syncIDBatcher) CloseCurrentAndTakeFirstBatch() (idbatcher.Batch, bool) {
	s.Lock()
	defer s.Unlock()
	firstBatch := <-s.batchPipe
	s.batchPipe <- s.openBatch
	s.openBatch = nil
	return firstBatch, true
}

func (s *syncIDBatcher) Stop() {
}

func simpleTraces() ptrace.Traces {
	return simpleTracesWithID(pcommon.TraceID([16]byte{1, 2, 3, 4}))
}

func simpleTracesWithID(traceID pcommon.TraceID) ptrace.Traces {
	traces := ptrace.NewTraces()
	traces.ResourceSpans().AppendEmpty().ScopeSpans().AppendEmpty().Spans().AppendEmpty().SetTraceID(traceID)
	return traces
}

type CoordinatorConsumerTest struct {
	Name                   string
	AllTid                 int
	SampledCount           int
	ExpectSampledTidCount  uint64
	ExpectSampledSpanCount uint64
	SampledTid             sync.Map
	SampledTidCount        *atomic.Uint64
	SampledSpanCount       *atomic.Uint64
	logger                 *zap.Logger
}

func (c *CoordinatorConsumerTest) Capabilities() consumer.Capabilities {
	return consumer.Capabilities{MutatesData: false}
}

func (c *CoordinatorConsumerTest) ConsumeTraces(_ context.Context, t ptrace.Traces) error {
	tid := t.ResourceSpans().At(0).ScopeSpans().At(0).Spans().At(0).TraceID()
	for i := range t.ResourceSpans().Len() {
		for j := range t.ResourceSpans().At(i).ScopeSpans().Len() {
			c.SampledSpanCount.Add(uint64(t.ResourceSpans().At(i).ScopeSpans().At(j).Spans().Len()))
		}
	}
	if _, ok := c.SampledTid.LoadOrStore(tid, nil); !ok {
		c.SampledTidCount.Add(1)
	}
	return nil
}

func (c *CoordinatorConsumerTest) ConsumeMetrics(ctx context.Context, md pmetric.Metrics) error {
	return nil
}

func (c *CoordinatorConsumerTest) ConsumeLogs(context.Context, plog.Logs) error {
	return nil
}

func (c *CoordinatorConsumerTest) ConsumeProfiles(context.Context, pprofile.Profiles) error {
	return nil
}

func (c *CoordinatorConsumerTest) unexported() {
}
func (c *CoordinatorConsumerTest) TestRes() bool {
	return c.SampledTidCount.Load() == c.ExpectSampledTidCount && c.SampledSpanCount.Load() == c.ExpectSampledSpanCount
}
func (c *CoordinatorConsumerTest) PrintRes() string {
	return fmt.Sprintf("%s : all tid : %d, current sampled tid : %d, expect sampled tid : %d, "+
		"current allSpanCount : %d expect sampled span count : %d, ",
		c.Name, c.AllTid, c.SampledTidCount.Load(), c.ExpectSampledTidCount, c.SampledSpanCount.Load(), c.ExpectSampledSpanCount)
}

func NewCoordinatorConsumerTest(allTid int, name string, expectTidCount int, expectSpanCount int, logger *zap.Logger) *CoordinatorConsumerTest {
	return &CoordinatorConsumerTest{
		Name:                   name,
		AllTid:                 allTid,
		SampledSpanCount:       &atomic.Uint64{},
		SampledTidCount:        &atomic.Uint64{},
		ExpectSampledTidCount:  uint64(expectTidCount),
		ExpectSampledSpanCount: uint64(expectSpanCount),
		logger:                 logger,
	}
}
