//go:build integration

package data

import (
	"context"
	"crypto/rand"
	"fmt"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/redis/go-redis/v9"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"testing"
	"time"
)

var (
	ZSetKeyNumTest      = 600
	ZSetKeyTraceNumTest = 3000000
)

func TestTraceIdMod(t *testing.T) {
	addr, pwd := testRedisAddr(t)
	rdb := redis.NewClient(&redis.Options{
		Addr:     addr,
		Password: pwd,
		DB:       0,
	})
	//
	// 生成100w个traceId
	tidList := make([]pcommon.TraceID, ZSetKeyTraceNumTest)
	for i := 0; i < len(tidList); i++ {
		tidList[i] = generateRandomTraceID()
	}

	keyNum := int64(ZSetKeyNumTest)

	keyMap := make(map[string][]pcommon.TraceID)
	for i := range keyNum {
		key := fmt.Sprintf("%s.%d", TidZSetKeyPrefix, i)
		keyMap[key] = make([]pcommon.TraceID, 0)
	}
	startTime := time.Now()
	for _, tid := range tidList {
		key := getZsetKeyTest(tid[:], keyNum)
		keyMap[key] = append(keyMap[key], tid)
	}
	cos := time.Now().UnixMicro() - startTime.UnixMicro()
	log.Infof("getZsetKeyTest cos:%d", cos)

	for k, v := range keyMap {
		log.Infof("key:%s, len:%d", k, len(v))
	}
	log.Infof("begin save to redis!")
	// save to redis
	score := time.Now().Unix() + int64(300)
	for key, traceIds := range keyMap {
		zsetMembers := make([]redis.Z, 0)
		for _, tid := range traceIds {
			zsetMembers = append(zsetMembers, redis.Z{Score: float64(score), Member: string(tid[:])})
		}
		rdb.ZAdd(context.Background(), key, zsetMembers...)

	}
	log.Infof("save to redis end!")

	count := int64(0)
	for key := range keyMap {
		res := rdb.ZCard(t.Context(), key)
		log.Infof("res:%v", res)
		count += res.Val()
	}
	log.Infof("zcard key all count:%v", count)
}

func TestDelZsetKey(t *testing.T) {
	addr, pwd := testRedisAddr(t)
	rdb := redis.NewClient(&redis.Options{
		Addr:     addr,
		Password: pwd,
		DB:       0,
	})
	for i := 0; i < ZSetKeyNumTest; i++ {
		key := fmt.Sprintf("%s.%d", TidZSetKeyPrefix, i)
		rdb.Del(context.Background(), key)
	}
}

func getZsetKeyTest(traceId []byte, totalKeys int64) string {
	keyIndex := int64(traceId[0])<<24 + int64(traceId[1])<<16 + int64(traceId[2])<<8 + int64(traceId[3])
	keyIndex = keyIndex % totalKeys
	return fmt.Sprintf("%s.%d", TidZSetKeyPrefix, keyIndex)
}
func getZsetKeyTestInt(traceId []byte, totalKeys int) string {
	keyIndex := int(traceId[0])<<24 + int(traceId[1])<<16 + int(traceId[2])<<8 + int(traceId[3])
	keyIndex = keyIndex % totalKeys
	return fmt.Sprintf("%s.%d", TidZSetKeyPrefix, keyIndex)
}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	_, err := rand.Read(traceId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}
