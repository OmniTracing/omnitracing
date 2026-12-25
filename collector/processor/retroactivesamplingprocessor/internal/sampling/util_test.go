// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package sampling

import (
	"fmt"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/utils/bloom/bloom"
	"github.com/stretchr/testify/assert"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/ptrace"
	"log"
	"math/rand"
	"testing"
	"time"
)

func TestSetAttrOnScopeSpans_Empty(_ *testing.T) {
	traces := ptrace.NewTraces()
	traceData := &TraceData{
		ReceivedBatches: traces,
	}

	SetAttrOnScopeSpans(traceData, "test.attr", "value")
}

func TestSetAttrOnScopeSpans_Many(t *testing.T) {
	assertAttrExists := func(t *testing.T, attrs pcommon.Map, key string, value string) {
		v, ok := attrs.Get(key)
		assert.True(t, ok)
		assert.Equal(t, value, v.AsString())
	}

	traces := ptrace.NewTraces()

	rs1 := traces.ResourceSpans().AppendEmpty()
	ss1 := rs1.ScopeSpans().AppendEmpty()
	span1 := ss1.Spans().AppendEmpty()
	span2 := ss1.Spans().AppendEmpty()
	ss2 := rs1.ScopeSpans().AppendEmpty()
	span3 := ss2.Spans().AppendEmpty()
	rs2 := traces.ResourceSpans().AppendEmpty()
	ss3 := rs2.ScopeSpans().AppendEmpty()
	span4 := ss3.Spans().AppendEmpty()

	traceData := &TraceData{
		ReceivedBatches: traces,
	}

	SetAttrOnScopeSpans(traceData, "test.attr", "value")

	assertAttrExists(t, ss1.Scope().Attributes(), "test.attr", "value")
	assertAttrExists(t, ss2.Scope().Attributes(), "test.attr", "value")
	assertAttrExists(t, ss3.Scope().Attributes(), "test.attr", "value")

	_, ok := span1.Attributes().Get("test.attr")
	assert.False(t, ok)
	_, ok = span2.Attributes().Get("test.attr")
	assert.False(t, ok)
	_, ok = span3.Attributes().Get("test.attr")
	assert.False(t, ok)
	_, ok = span4.Attributes().Get("test.attr")
	assert.False(t, ok)
}

func BenchmarkSetAttrOnScopeSpans(b *testing.B) {
	for n := 0; n < b.N; n++ {
		traces := ptrace.NewTraces()

		for i := 0; i < 5; i++ {
			rs := traces.ResourceSpans().AppendEmpty()
			ss1 := rs.ScopeSpans().AppendEmpty()
			ss1.Spans().AppendEmpty()
			ss1.Spans().AppendEmpty()
			ss1.Spans().AppendEmpty()

			ss2 := rs.ScopeSpans().AppendEmpty()
			ss2.Spans().AppendEmpty()
			ss2.Spans().AppendEmpty()

			ss3 := rs.ScopeSpans().AppendEmpty()
			ss3.Spans().AppendEmpty()
		}

		traceData := &TraceData{
			ReceivedBatches: traces,
		}

		b.StartTimer()
		SetAttrOnScopeSpans(traceData, "test.attr", "value")
		b.StopTimer()
	}
}

type TraceID [16]byte

func TestTraceIdMap(t *testing.T) {
	CacheTest()
}

func CacheTest() {
	blocklist := bloom.New(1000000, 200)

	numTraceIDs := 1000000 // 生成的 TraceID 数量
	sampleSize := 6000     // 要随机抽取的 TraceID 数量
	traceIDs := make([]TraceId, numTraceIDs)

	// 随机生成 10w 个 TraceID
	for i := 0; i < numTraceIDs; i++ {
		traceId := generateRandomTraceID()
		traceIDs[i] = traceId
		blocklist.AddByte(traceId[:])
	}
	fmt.Printf("bloom count : %d\n", blocklist.Count())

	// 从中随机抽取 6000 个 TraceID，表示确定要采样的traceId
	sampledTraceIDs := randomSample(traceIDs, sampleSize)

	otherSampledTraceIds := make([]TraceId, 0)
	// 在随机补充540个TraceId,表示其他不需要被采样的traceId
	for i := 0; i < 354000; i++ {
		otherSampledTraceIds = append(otherSampledTraceIds, generateRandomTraceID())
	}

	allSampledTraceId := make([]TraceId, 0)
	allSampledTraceId = append(allSampledTraceId, sampledTraceIDs...)
	allSampledTraceId = append(allSampledTraceId, otherSampledTraceIds...)

	filterTraceIds := make(map[TraceId]interface{})
	// 预期获得>=60个traceId，需要被采样的traceId均被过滤出，且允许误差不超过1/100000
	for _, tId := range allSampledTraceId {
		if blocklist.TestByte(tId[:]) {
			filterTraceIds[tId] = nil
		}
	}

	fmt.Println(len(filterTraceIds))

	sampledTraceIdMap := make(map[TraceId]any)

	// 判断需要采样的traceId是否都在
	for _, tId := range sampledTraceIDs {
		if _, ok := filterTraceIds[tId]; !ok {
			fmt.Println(tId)
		}
		sampledTraceIdMap[tId] = nil
	}

	// 输出遗漏出的traceId
	count := 0
	for id := range filterTraceIds {
		if _, ok := sampledTraceIdMap[id]; !ok {
			count++
		}
	}
	fmt.Printf("err count %d\n", count)
}

type TraceId [16]byte

// 生成一个随机的 TraceId（16 字节）
func generateRandomTraceID() TraceId {
	var traceID TraceId
	_, err := rand.Read(traceID[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceID
}

// 从一个 TraceId 列表中随机抽取指定数量的 TraceId
func randomSample(traceIDs []TraceId, sampleSize int) []TraceId {
	rand.Seed(time.Now().UnixNano()) // 生成随机种子
	var sampled []TraceId
	indices := rand.Perm(len(traceIDs)) // 获取一个随机排序的索引列表

	// 根据随机排序的索引抽取样本
	for i := 0; i < sampleSize; i++ {
		sampled = append(sampled, traceIDs[indices[i]])
	}
	return sampled
}
