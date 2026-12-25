package cache

import (
	"github.com/omnitracing/omnitracing/collector/processor/spancountprocessor/internal/utils"
	"github.com/orcaman/concurrent-map/v2"
	"runtime"
	"sync"
	"sync/atomic"
	"time"
)

// WheelCache 使用每秒一批的方式组成队列的方式来实现过期删除，但是添加一下过期时间标志，到期才删除，未到期根据标志移动，并且这里的key只用一半的traceId
type WheelCache[K comparable, V any] struct {
	// all cache K,V
	pool cmap.ConcurrentMap[K, element[V]]
	// expireTime unit second
	expireTime int
	capacity   int
	headIndex  atomic.Int32

	wheel [][]K

	cbMutex sync.Mutex

	currentBatch []K
	ticker       utils.TTicker
	pendingIds   chan K

	stopLock sync.RWMutex
	stopChan chan bool
	stopped  bool
}

type element[V any] struct {
	value V
	index int
}

type UpsertFunc[V any] func(oldValue V, newValue V) V

func newElement[V any](value V, index int) element[V] {
	return element[V]{
		value: value,
		index: index,
	}
}

func NewCache[K comparable, V any](size int, expire int, sharding func(key K) uint32) (*WheelCache[K, V], error) {
	cache := &WheelCache[K, V]{
		capacity:     size,
		expireTime:   expire,
		pool:         cmap.NewWithCustomShardingFunction[K, element[V]](sharding),
		wheel:        make([][]K, expire),
		pendingIds:   make(chan K, uint64(2*runtime.NumCPU())),
		currentBatch: make([]K, 0),
		stopChan:     make(chan bool),
	}
	cache.ticker = utils.NewPolicyTicker(cache.closeCurrentAndDropExpire)
	cache.ticker.Start(time.Second)
	go cache.addToCurrentBatch()

	return cache, nil
}

// Len 时间轮只处理过期数据，和移动非过期数据
func (wc *WheelCache[K, V]) Len() int {
	return wc.pool.Count()
}

func (wc *WheelCache[K, V]) Put(key K, value V) bool {
	// 满了拒绝新增
	if wc.pool.Count() >= wc.capacity {
		return false
	}

	// 添加
	wc.pool.Set(key, newElement(value, int(wc.headIndex.Load())))
	wc.pendingIds <- key
	return true
}

func (wc *WheelCache[K, V]) Get(key K) (V, bool) {
	e, ok := wc.pool.Get(key)
	if !ok {
		return nilValue[V](), false
	}
	return e.value, ok
}

// 返回 更新值，以及是否存在
func (wc *WheelCache[K, V]) Upsert(key K, value V, cb UpsertFunc[V]) (V, bool) {
	// 缓存满，并且当前key不在缓存中，拒绝插入
	if wc.pool.Count() >= wc.capacity && !wc.pool.Has(key) {
		return value, false
	}

	existOut := false
	res := wc.pool.Upsert(key, newElement(value, int(wc.headIndex.Load())),
		func(exist bool, valueInMap element[V], newValue element[V]) element[V] {
			existOut = exist
			if !exist {
				return newValue
			}
			valueInMap.value = cb(valueInMap.value, newValue.value)
			valueInMap.index = newValue.index
			return valueInMap
		}).value
	if !existOut {
		wc.pendingIds <- key
	}
	return res, existOut
}

func (wc *WheelCache[K, V]) Remove(key K) {
	wc.pool.Remove(key)
}

func (wc *WheelCache[K, V]) addToCurrentBatch() {
	for id := range wc.pendingIds {
		wc.cbMutex.Lock()
		wc.currentBatch = append(wc.currentBatch, id)
		wc.cbMutex.Unlock()
	}
	wc.stopChan <- true
}

// 取出过期batch 然后将current放置到当前位置
func (wc *WheelCache[K, V]) closeCurrentAndDropExpire() {
	current := int(wc.headIndex.Load())
	expireBatch := wc.wheel[current]
	expireIndex := current
	wc.stopLock.RLock()
	if !wc.stopped {
		nextBatch := make([]K, 0)
		wc.cbMutex.Lock()
		wc.wheel[current] = wc.currentBatch
		wc.currentBatch = nextBatch
		wc.cbMutex.Unlock()
		wc.headIndex.Store(int32((current + 1) % len(wc.wheel)))
	}
	wc.stopLock.RUnlock()

	if len(expireBatch) == 0 {
		return
	}

	for _, key := range expireBatch {
		if value, ok := wc.pool.Get(key); ok {
			if value.index == expireIndex {
				// delete
				wc.pool.Remove(key)
			} else {
				wc.wheel[value.index] = append(wc.wheel[value.index], key)
			}
		}
	}
}

func (wc *WheelCache[K, V]) Stop() {
	close(wc.pendingIds)
	wc.stopLock.Lock()
	wc.stopped = <-wc.stopChan
	wc.stopLock.Unlock()
}

func nilValue[V any]() V {
	var v V
	return v
}
