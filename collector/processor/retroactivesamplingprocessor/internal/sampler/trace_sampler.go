package sampler

import (
	"fmt"
	coordinatorclient "github.com/omnitracing/omnitracing/collector/internal/coordinatorclient"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/idbatcher"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/utils/bloom/bloom"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.uber.org/zap"
	"runtime"
	"sync"
	"time"
)

type TraceSampler interface {
	// Report 上报采样traceId给协调服务
	Report(traceId pcommon.TraceID)

	// Filter 本地缓存traceId请求协调服务,获取需要采样的traceId
	Filter(batch idbatcher.Batch) (map[pcommon.TraceID]any, error)

	Stop()
}

const (
	DefaultBloomFalsePositiveRate = 2500
	DefaultBloomCount             = 100
)

// BatchReportTraceSampler 固定量 或 间隔一定时间后 批量上报
type BatchReportTraceSampler struct {
	batchSize int

	interval time.Duration

	traceIdBuffer chan pcommon.TraceID

	batchBuffer chan [][]byte

	stop bool

	reportNotify chan struct{}

	rpMutex sync.RWMutex

	client *coordinatorclient.CoordinatorClient

	logger *zap.Logger

	// 布隆过滤器误差率，如 1000，代表1/1000
	bloomFalsePositives int
}

func NewBatchReportTraceSampler(settings component.TelemetrySettings, addr string, batchSize int, interval time.Duration, bloomFalsePositives int) (TraceSampler, error) {
	client, err := coordinatorclient.NewCoordinatorClient(settings.Logger, addr)
	if err != nil {
		return nil, err
	}
	if int(bloomFalsePositives) <= 0 {
		bloomFalsePositives = DefaultBloomFalsePositiveRate
	}
	reporter := &BatchReportTraceSampler{
		batchSize:           batchSize,
		traceIdBuffer:       make(chan pcommon.TraceID, batchSize),
		batchBuffer:         make(chan [][]byte, 2*runtime.NumCPU()),
		reportNotify:        make(chan struct{}),
		interval:            interval,
		stop:                false,
		client:              client,
		logger:              settings.Logger,
		bloomFalsePositives: bloomFalsePositives,
	}
	go reporter.start()

	go reporter.report()

	return reporter, nil
}

func (br *BatchReportTraceSampler) Report(traceId pcommon.TraceID) {
	reportSuccess := false
	for !reportSuccess {
		br.rpMutex.RLock()
		select {
		case br.traceIdBuffer <- traceId:
			br.rpMutex.RUnlock()
			reportSuccess = true
		default:
			br.rpMutex.RUnlock()
			br.batchReport(true)
		}
	}
}

func (br *BatchReportTraceSampler) Filter(batch idbatcher.Batch) (map[pcommon.TraceID]any, error) {
	if len(batch) == 0 {
		return nil, nil
	}
	bloomLen := DefaultBloomCount
	if len(batch) > DefaultBloomCount {
		bloomLen = len(batch)
	}
	filter := bloom.New(bloomLen, br.bloomFalsePositives)
	for _, id := range batch {
		filter.AddByte(id[:])
	}
	bTraceIds, err := br.client.FilterSampledTraceId(filter)
	if err != nil {
		return nil, err
	}

	tIdMap := make(map[pcommon.TraceID]any)
	for _, id := range bTraceIds {
		tIdMap[pcommon.TraceID(id[:])] = nil
	}

	return tIdMap, nil
}

func (br *BatchReportTraceSampler) batchReport(notify bool) {
	br.logger.Debug(fmt.Sprintf("Reporting sampler tid, current size=%d, notify=%v", len(br.traceIdBuffer), notify))

	if notify {
		br.reportNotify <- struct{}{}
	}

	br.rpMutex.Lock()
	if len(br.traceIdBuffer) == 0 {
		br.rpMutex.Unlock()
		return
	}

	reportChan := br.traceIdBuffer
	br.traceIdBuffer = make(chan pcommon.TraceID, br.batchSize)
	if !br.stop {
		close(reportChan)
	}
	br.rpMutex.Unlock()

	byteTraceIds := make([][]byte, len(reportChan))
	index := 0
	for traceId := range reportChan {
		byteTraceIds[index] = traceId[:]
		index++
	}

	if !br.stop {
		br.batchBuffer <- byteTraceIds
	}
}

func (br *BatchReportTraceSampler) start() {
	ticker := time.NewTicker(br.interval)
	for !br.stop {
		select {
		case <-br.reportNotify:
			ticker.Reset(br.interval)
		case <-ticker.C:
			br.batchReport(false)
		}
	}
}

func (br *BatchReportTraceSampler) report() {
	for batch := range br.batchBuffer {
		br.client.ReportSampledTraceId(batch)
	}
}

func (br *BatchReportTraceSampler) Stop() {
	br.stop = true
	close(br.reportNotify)
	close(br.traceIdBuffer)
	close(br.batchBuffer)
}
