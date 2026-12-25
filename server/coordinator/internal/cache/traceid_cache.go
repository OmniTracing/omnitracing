package cache

import (
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/data"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/metadata"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/utils"
	"github.com/omnitracing/omnitracing/server/coordinator/third_party/bloom"
	"github.com/go-kratos/kratos/v2/log"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"sync"
	"sync/atomic"
	"time"
)

const DefaultExpireTime = int64(60)

type TraceIdCache struct {
	cache sync.Map

	maxTraceIdsNum uint64

	numTracesIdOnMap *atomic.Uint64

	batcher Batcher

	expireTime int64

	ticker utils.TTicker

	persistent data.PersistentTraceId
}

// NewTraceIdCache
func NewTraceIdCache(bc *conf.Application, persistent data.PersistentTraceId) (*TraceIdCache, func(), error) {
	if bc.Server.TraceId.NumTraces < 1 {
		bc.Server.TraceId.NumTraces = 3000000
	}
	if bc.Server.TraceId.BatchRoutinePoolSize < 1 {
		bc.Server.TraceId.BatchRoutinePoolSize = 1000
	}
	expireTime := DefaultExpireTime
	if bc.Server.TraceId.ExpiresTime != nil && bc.Server.TraceId.ExpiresTime.Seconds > 1 {
		expireTime = bc.Server.TraceId.ExpiresTime.Seconds
	}

	cache := &TraceIdCache{
		cache:            sync.Map{},
		maxTraceIdsNum:   uint64(bc.Server.TraceId.NumTraces),
		expireTime:       expireTime,
		numTracesIdOnMap: &atomic.Uint64{},
		persistent:       persistent,
	}

	// 从持久层初始化traceId数据到缓存
	batchGroupByExpires, err := cache.loadAll()
	if err != nil {
		return nil, nil, err
	}
	// 初始化batcher
	batcher, batchCleanUp, err := NewBatcher(bc, batchGroupByExpires)
	if err != nil {
		return nil, nil, err
	}
	cache.batcher = batcher

	cache.ticker = &utils.PolicyTicker{OnTickFunc: cache.expireOnTick}
	cache.ticker.Start(time.Second)

	cleanup := func() {
		batchCleanUp()
		cache.ticker.Stop()
	}

	return cache, cleanup, nil

}

func (t *TraceIdCache) StoreBatch(traceIds []pcommon.TraceID) bool {
	if len(traceIds) < 1 {
		return true
	}
	// 由于只存储traceId，所以可以容纳很多的traceId，设置一个很大的数量，如果满了，此时应该是有异常的高峰采样情况，比如大批量的错误。此时直接丢弃
	if t.numTracesIdOnMap.Load() > t.maxTraceIdsNum {
		log.Warn("traceId is too many,current num : ", t.numTracesIdOnMap.Load())
		return false
	}

	for _, tid := range traceIds {
		if _, loaded := t.cache.LoadOrStore(tid, nil); !loaded {
			// batcher
			t.batcher.AddToCurrentBatch(&tid)
			t.numTracesIdOnMap.Add(1)
		}
	}

	log.Debug("StoreBatch tid len: ", len(traceIds))
	return true
}

func (t *TraceIdCache) DropTraceId(traceId pcommon.TraceID) {
	if _, ok := t.cache.Load(traceId); ok {
		t.cache.Delete(traceId)
		t.numTracesIdOnMap.Add(^uint64(0))
	}
}

func (t *TraceIdCache) BloomFilter(filter *bloom.Filter) []pcommon.TraceID {
	var matchId []pcommon.TraceID

	var lock sync.Mutex
	t.batcher.BatchRange(func(tid []*pcommon.TraceID) {
		if tid == nil || len(tid) <= 0 {
			return
		}
		for _, id := range tid {
			if filter.TestByte(id[:]) {
				lock.Lock()
				matchId = append(matchId, *id)
				lock.Unlock()
			}
		}
	})
	log.Debug("match traceId len : ", len(matchId))

	return matchId
}

func (t *TraceIdCache) expireOnTick() {
	batch, _ := t.batcher.CloseCurrentAndDropFirstBatch()
	for _, id := range batch {
		t.DropTraceId(*id)
	}
	cacheIdSize := int64(t.numTracesIdOnMap.Load())

	metadata.RecodeCacheNum(cacheIdSize)
	log.Debugf("expireOnTick CloseCurrentAndDropFirstBatch, dropTraceId len: %d, current traceId num: %d", len(batch), cacheIdSize)
}

func (t *TraceIdCache) loadAll() (map[int64][]*pcommon.TraceID, error) {
	pTraceIds, err := t.persistent.LoadAll()
	if err != nil {
		log.Errorf("persistent.LoadAll() error(%v)", err)
		return nil, err
	}
	if len(pTraceIds) < 1 {
		log.Info("init trace id, but persistent cache empty")
		return nil, nil
	}
	groupByExpires := make(map[int64][]*pcommon.TraceID, t.expireTime)
	timeBorder := time.Now().Unix() + t.expireTime
	for _, pId := range pTraceIds {
		// 如果缓存时间没修改，此时能获取到的traceId最大过期时间就应该是 now + 缓存时间
		// 如果获取到过期时间大于 now + 缓存时间，说明缓存时间配置缩短了
		// 需要缩短这部分traceId的缓存时间,由于不知道超过的部分原来已经存在多久了，所以就直接放到最后了
		if pId.ExpireTime > timeBorder {
			pId.ExpireTime = timeBorder
		}

		if groupByExpires[pId.ExpireTime] == nil {
			groupByExpires[pId.ExpireTime] = make([]*pcommon.TraceID, 0)
		}
		groupByExpires[pId.ExpireTime] = append(groupByExpires[pId.ExpireTime], &pId.TraceId)

		t.cache.Store(pId.TraceId, nil)
		t.numTracesIdOnMap.Add(1)
	}
	return groupByExpires, nil
}

func (t *TraceIdCache) TestLoad(id pcommon.TraceID) bool {
	_, ok := t.cache.Load(id)
	return ok
}
