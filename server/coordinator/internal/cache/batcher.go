package cache

import (
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"errors"
	"github.com/panjf2000/ants/v2"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"runtime"
	"sync"
	"time"
)

type Batch []*pcommon.TraceID

// Batcher 按时间窗口，每s一批处理过期traceId
type Batcher interface {
	AddToCurrentBatch(id *pcommon.TraceID)

	CloseCurrentAndDropFirstBatch() (Batch, bool)

	Stop()

	BatchRange(f func(tid []*pcommon.TraceID))
}

var defaultNumBatches int64 = 30
var defaultPoolSize int64 = 10000

type batcher struct {
	pendingIds chan *pcommon.TraceID
	batches    chan Batch
	numBatches int

	batchArray []Batch
	baMutex    sync.Mutex

	currentBatch Batch
	cbMutex      sync.Mutex

	stopChan chan bool

	routinePool *ants.Pool

	stopped  bool
	stopLock sync.RWMutex
}

func NewBatcher(bc *conf.Application, batchTid map[int64][]*pcommon.TraceID) (Batcher, func(), error) {
	c := bc.Server
	numBatches := DefaultExpireTime
	if c.TraceId.ExpiresTime != nil && c.TraceId.ExpiresTime.Seconds > 1 {
		numBatches = c.TraceId.ExpiresTime.Seconds
	}

	poolSize := c.TraceId.BatchRoutinePoolSize
	if poolSize < 1 {
		poolSize = defaultPoolSize
	}

	// 每秒一批tid
	batches := make(chan Batch, numBatches)
	batchArray := make([]Batch, numBatches)
	for i := int64(0); i < numBatches; i++ {
		batchArray[i] = nil
		batches <- nil
	}

	routinePool, err := ants.NewPool(int(poolSize))
	if err != nil {
		return nil, nil, errors.New("failed to create routine pool: " + err.Error())
	}

	batcher := &batcher{
		pendingIds:   make(chan *pcommon.TraceID, uint64(2*runtime.NumCPU())),
		batchArray:   batchArray,
		batches:      batches,
		numBatches:   int(numBatches),
		currentBatch: make(Batch, 0),
		stopChan:     make(chan bool),
		routinePool:  routinePool,
	}

	if len(batchTid) > 0 {
		batcher.initBatch(batchTid)
	}

	go func() {
		for id := range batcher.pendingIds {
			batcher.cbMutex.Lock()
			batcher.currentBatch = append(batcher.currentBatch, id)
			batcher.cbMutex.Unlock()
		}
		batcher.stopChan <- true
	}()

	cleanup := func() {
		batcher.Stop()
		routinePool.Release()
	}

	return batcher, cleanup, nil
}

func (b *batcher) AddToCurrentBatch(id *pcommon.TraceID) {
	b.pendingIds <- id
}

func (b *batcher) CloseCurrentAndDropFirstBatch() (Batch, bool) {
	if readBatch, ok := <-b.batches; ok {
		b.stopLock.RLock()
		if !b.stopped {

			b.baMutex.Lock()
			b.batchArray = b.batchArray[1:]
			b.batchArray = append(b.batchArray, b.currentBatch)
			b.baMutex.Unlock()

			nextBatch := make(Batch, 0)
			b.cbMutex.Lock()
			b.batches <- b.currentBatch
			b.currentBatch = nextBatch
			b.cbMutex.Unlock()
		}
		b.stopLock.RUnlock()
		return readBatch, true
	}
	// stop
	readBatch := b.currentBatch
	b.currentBatch = nil
	return readBatch, false
}

func (b *batcher) BatchRange(f func(tid []*pcommon.TraceID)) {
	// 复制一份，仅仅是获取原来数组中的引用，避免定时任务修改数组切片导致range过程中出错
	b.baMutex.Lock()
	batchArrayCopy := make([]Batch, b.numBatches)
	for i := 0; i < b.numBatches; i++ {
		batchArrayCopy[i] = b.batchArray[i]
	}
	b.baMutex.Unlock()

	// currentBatch也复制一份
	b.cbMutex.Lock()
	currentBatchCopy := make(Batch, len(b.currentBatch))
	copy(currentBatchCopy, b.currentBatch)
	b.cbMutex.Unlock()
	batchArrayCopy = append(batchArrayCopy, currentBatchCopy)

	var wg sync.WaitGroup
	for i := range batchArrayCopy {
		wg.Add(1)
		err := b.routinePool.Submit(func() {
			defer wg.Done()
			f(batchArrayCopy[i])
		})
		if err != nil {
			wg.Done()
		}
	}
	wg.Wait()
}

func (b *batcher) Stop() {
	close(b.pendingIds)
	b.stopLock.Lock()
	b.stopped = <-b.stopChan
	b.stopLock.Unlock()
	close(b.batches)
}

// initBatch 根据时间戳，将batch依次放入到chan中
func (b *batcher) initBatch(batchTid map[int64][]*pcommon.TraceID) {
	batchTime := time.Now().Unix()
	for i := 1; i <= b.numBatches; i++ {
		batchTime++
		pushBatch := Batch{}
		if batch, ok := batchTid[batchTime]; ok {
			pushBatch = batch
		}
		_ = <-b.batches
		b.batches <- pushBatch
		b.batchArray = b.batchArray[1:]
		b.batchArray = append(b.batchArray, pushBatch)
	}
}
