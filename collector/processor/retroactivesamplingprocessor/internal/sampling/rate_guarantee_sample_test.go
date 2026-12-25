package sampling

import (
	"context"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"github.com/stretchr/testify/assert"
	"go.opentelemetry.io/collector/component/componenttest"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"sync/atomic"
	"testing"
	"time"
)

func TestRateGuarantee(t *testing.T) {

	cfg := config.RateGuaranteeConfig{
		Interval: 5,
	}

	trace := newTraceStringAttrs2(nil, map[string]string{"http.route": "/otlp"}, ptrace.SpanKindServer)
	trace2 := newTraceStringAttrs2(nil, map[string]string{"http.route": "/otlp2"}, ptrace.SpanKindServer)
	trace3 := newTraceStringAttrs2(nil, map[string]string{"rpc.service": "io.omnitracing.demo.AccountFacade", "rpc.method": "getAccountByMappingOrUnionId"}, ptrace.SpanKindServer)
	trace4 := newTraceStringAttrs2(nil, map[string]string{}, ptrace.SpanKindServer)
	trace5 := newTraceStringAttrs2(nil, map[string]string{}, ptrace.SpanKindClient)

	traceID := pcommon.TraceID([16]byte{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})
	traceID2 := pcommon.TraceID([16]byte{2, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})
	traceID3 := pcommon.TraceID([16]byte{3, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})
	traceID4 := pcommon.TraceID([16]byte{4, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})
	traceID5 := pcommon.TraceID([16]byte{5, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})

	guaranteeSample, err := NewRateGuaranteeSample(componenttest.NewNopTelemetrySettings(), cfg.Interval)
	if err != nil {
		t.Fatal(err)
		return
	}
	traceSpanCount := &atomic.Int64{}
	traceSpanCount.Store(10)
	trace.SpanCount = traceSpanCount
	trace2.SpanCount = traceSpanCount

	decision, err := guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID3, trace3)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID3, trace3)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, NotSampled)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID4, trace4)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, NotSampled)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID5, trace5)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, NotSampled)

	// 间隔过后，重新采样
	time.Sleep(5 * time.Second)
	decision, err = guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID, trace)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID2, trace2)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID3, trace3)
	assert.NoError(t, err)
	assert.Equal(t, Sampled, decision)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID3, trace3)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, decision)
	decision, err = guaranteeSample.Evaluate(context.Background(), traceID4, trace4)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, NotSampled)

	decision, err = guaranteeSample.Evaluate(context.Background(), traceID5, trace5)
	assert.NoError(t, err)
	assert.Equal(t, NotSampled, NotSampled)

}
func newTraceStringAttrs2(nodeAttrs map[string]any, spanAttrs map[string]string, spanKind ptrace.SpanKind) *TraceData {
	traces := ptrace.NewTraces()
	rs := traces.ResourceSpans().AppendEmpty()
	//nolint:errcheck
	rs.Resource().Attributes().FromRaw(nodeAttrs)
	ils := rs.ScopeSpans().AppendEmpty()
	span := ils.Spans().AppendEmpty()
	span.SetTraceID([16]byte{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16})
	span.SetSpanID([8]byte{1, 2, 3, 4, 5, 6, 7, 8})
	span.SetKind(spanKind)
	for k, v := range spanAttrs {
		span.Attributes().PutStr(k, v)
	}
	return &TraceData{
		ReceivedBatches: traces,
	}
}
