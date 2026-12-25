package data

import (
	"context"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/utils"
	"fmt"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/go-redsync/redsync/v4"
	"github.com/go-redsync/redsync/v4/redis/goredis/v9"
	"github.com/redis/go-redis/v9"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"runtime"
	"strconv"
	"strings"
	"sync"
	"time"
)

type RedisPersistent struct {
	client         redis.UniversalClient
	expiration     time.Duration
	persistentChan chan []pcommon.TraceID
	rSync          *redsync.Redsync
	// 分布式锁
	rMutex           *redsync.Mutex
	expirationTicker utils.TTicker
	// 存储traceId zset key的数量，默认50个，分key存储避免大key问题
	zsetKeyNum int64
	// 上一次启动时的key数量配置，如果没有默认为0
	preZsetKeyNum int64
}

const (
	TidZSetKeyPrefix    = "coordinator.tid.zset"
	TidZSetKeyFormat    = "%s.%d"
	TidZSetKeyNumKey    = "coordinator.tid.zset.key.num"
	RedisMutexKey       = "coordinator.tid.mutex"
	RedisTypeStandalone = "standalone"
	RedisTypeCluster    = "cluster"
)

var syncOnce sync.Once

var redisClient redis.UniversalClient

func NewRedisClient(c *conf.Data_Redis) redis.UniversalClient {
	syncOnce.Do(func() {
		switch c.RedisType {
		case RedisTypeStandalone, "":
			redisClient = redis.NewClient(&redis.Options{
				Addr:     c.Addr,
				Password: c.Password,
				DB:       0,
			})
		case RedisTypeCluster:
			redisClient = redis.NewClusterClient(&redis.ClusterOptions{
				Addrs:    strings.Split(c.Addr, ","),
				Password: c.Password,
			})
		}
		err := redisClient.Ping(context.Background()).Err()
		if err != nil {
			fmt.Println("failed to ping redis:", err)
		}
	})
	return redisClient
}

func NewRedisPersistent(bc *conf.Application) (PersistentTraceId, func(), error) {
	c := bc.Data.Redis
	rdb := NewRedisClient(c)

	rSync := redsync.New(goredis.NewPool(rdb))

	zsetKeyNum := int64(50)
	if c.ZsetKeyNum > 0 {
		zsetKeyNum = c.ZsetKeyNum
	}

	persistent := &RedisPersistent{
		client:         rdb,
		expiration:     time.Duration(bc.Server.TraceId.ExpiresTime.Seconds),
		persistentChan: make(chan []pcommon.TraceID, 2*runtime.NumCPU()),
		rSync:          rSync,
		rMutex:         rSync.NewMutex(RedisMutexKey, redsync.WithExpiry(time.Second*5), redsync.WithTries(10)),
		zsetKeyNum:     zsetKeyNum,
	}

	persistent.expirationTicker = &utils.PolicyTicker{OnTickFunc: persistent.expirationProcess}
	persistent.expirationTicker.Start(time.Second * 5)

	// 获取原来key数量配置
	persistent.getAndSetPreZsetKeyNum()

	// 清理初始化后 上一个版本配置 可能遗留多余的key
	go persistent.cleanExtraKey()

	go persistent.persistent()

	cleanup := func() {
		err := rdb.Close()
		if err != nil {
			log.Error("close redis client error", "error", err)
		}
		persistent.expirationTicker.Stop()
		close(persistent.persistentChan)
	}

	return persistent, cleanup, nil
}

func (rp *RedisPersistent) Save(traceIds []pcommon.TraceID) {
	log.Debugf("persistent save traceId, len: %d", len(traceIds))
	rp.persistentChan <- traceIds
}

func (rp *RedisPersistent) LoadAll() ([]PTraceId, error) {
	score := time.Now().Unix() + 1
	var pTraceIds []PTraceId

	zrb := &redis.ZRangeBy{
		Min: strconv.FormatInt(score, 10), // 最小分数
		Max: "+inf",                       // 最大分数
	}

	preAllKey := make([]string, 0)
	if rp.preZsetKeyNum > 0 {
		for i := int64(0); i < rp.preZsetKeyNum; i++ {
			preAllKey = append(preAllKey, fmt.Sprintf(TidZSetKeyFormat, TidZSetKeyPrefix, i))
		}
	} else {
		preAllKey = append(preAllKey, TidZSetKeyPrefix)
	}

	log.Info("persistent load all key, size:", len(preAllKey))

	for _, key := range preAllKey {
		res, err := rp.client.ZRangeByScoreWithScores(context.Background(), key, zrb).Result()
		if err != nil {
			return nil, err
		}

		for _, rz := range res {
			member := rz.Member.(string)
			pTraceIds = append(pTraceIds, PTraceId{
				TraceId:    pcommon.TraceID([]byte(member)),
				ExpireTime: int64(rz.Score),
			})
		}
	}
	log.Info("persistent load all traceIds, size:", len(pTraceIds))
	return pTraceIds, nil
}

func (rp *RedisPersistent) expirationProcess() {
	if err := rp.rMutex.Lock(); err != nil {
		log.Warn("redis try mutex lock fail")
		return
	}

	log.Debug("redis persistent clean expire traceId")

	defer func(rMutex *redsync.Mutex) {
		_, err := rMutex.Unlock()
		if err != nil {
			log.Warn("redis try mutex unlock fail")
		}
	}(rp.rMutex)
	// 定时清除redis上的过期数据
	for index := range rp.zsetKeyNum {
		rp.client.ZRemRangeByScore(context.Background(), fmt.Sprintf(TidZSetKeyFormat, TidZSetKeyPrefix, index), "-inf", strconv.FormatInt(time.Now().Unix()-1, 10))
	}
}

func (rp *RedisPersistent) persistent() {
	for traceIds := range rp.persistentChan {
		score := time.Now().Unix() + int64(rp.expiration)

		keyMap := make(map[string][]redis.Z)

		for _, tid := range traceIds {
			zsetKey := rp.getZsetKey(TidZSetKeyPrefix, tid[:])
			if keyMap[zsetKey] == nil {
				keyMap[zsetKey] = make([]redis.Z, 0)
			}
			keyMap[zsetKey] = append(keyMap[zsetKey], redis.Z{Score: float64(score), Member: string(tid[:])})
		}
		for key, members := range keyMap {
			rp.client.ZAdd(context.Background(), key, members...)

		}
	}
}

func (rp *RedisPersistent) getAndSetPreZsetKeyNum() {
	res, err := rp.client.GetSet(context.Background(), TidZSetKeyNumKey, rp.zsetKeyNum).Result()
	if err != nil {
		log.Error("get and set pre zset key num failed", "error", err)
		return
	}
	rp.preZsetKeyNum, err = strconv.ParseInt(res, 10, 64)
	if err != nil {
		log.Error("get and set pre zset key num failed", "error", err)
	}
}

func (rp *RedisPersistent) getZsetKey(prefix string, traceId []byte) string {
	keyIndex := int64(traceId[0])<<24 + int64(traceId[1])<<16 + int64(traceId[2])<<8 + int64(traceId[3])
	keyIndex = keyIndex % rp.zsetKeyNum
	return fmt.Sprintf(TidZSetKeyFormat, prefix, keyIndex)
}

// cleanExtraKey 清理多余key，如果key数量比原来的减少了，那么在第一轮过期时间到期后，检查是否有多余key，有的话直接将这些key删除
func (rp *RedisPersistent) cleanExtraKey() {
	if rp.preZsetKeyNum == 0 {
		return
	}

	if rp.preZsetKeyNum <= rp.zsetKeyNum {
		return
	}

	time.Sleep(time.Second * rp.expiration)

	log.Info("persistent clean extra zset key")

	// 将多余的key删除
	cleanKeys := make([]string, 0)
	for i := rp.zsetKeyNum; i < rp.preZsetKeyNum; i++ {
		cleanKeys = append(cleanKeys, fmt.Sprintf(TidZSetKeyFormat, TidZSetKeyPrefix, i))
	}

	if len(cleanKeys) == 0 {
		return
	}

	for _, key := range cleanKeys {
		rp.client.Del(context.Background(), key)
	}
}
