package service

import (
	"context"
	"github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	pb "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/cache"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/data"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/metadata"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/process"
	"github.com/omnitracing/omnitracing/server/coordinator/third_party/bloom"
	"crypto/rand"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"google.golang.org/protobuf/types/known/durationpb"
	"google.golang.org/protobuf/types/known/emptypb"
	"log"
	"math"
	"reflect"
	"sync"
	"testing"
	"time"
)

const (
	RunSecond           = 300 //缓存多少s
	SampledTidPerSecond = 2000
	GenTidPerSecond     = 40000
	BloomP              = 2500
)

func TestTraceSamplerService_ReportSampledTraceId(t *testing.T) {
	type fields struct {
		UnimplementedTraceSamplerServer coord.UnimplementedTraceSamplerServer
		traceIdSynchro                  *process.TraceIdSynchro
		persistentTraceId               data.PersistentTraceId
		traceIdCache                    *cache.TraceIdCache
	}
	type args struct {
		ctx context.Context
		req *pb.ReportTraceIdRequest
	}
	persistentTraceId := &TestPersistentTraceId{}
	tcache, _, _ := cache.NewTraceIdCache(getTestConfig(), persistentTraceId)
	synchro := &TestSynchro{}
	synchroTid, _, _ := process.NewTraceIdSynchro(synchro, tcache)
	metadata.NewTelemetryBuilder(getTestConfig())
	tests := struct {
		name    string
		fields  fields
		args    args
		want    *emptypb.Empty
		wantErr bool
	}{
		name: "report traceId",
		fields: fields{
			persistentTraceId: persistentTraceId,
			traceIdSynchro:    synchroTid,
			traceIdCache:      tcache,
		},
		args:    args{},
		want:    &emptypb.Empty{},
		wantErr: false,
	}
	s := NewTraceSamplerService(
		tests.fields.persistentTraceId,
		tests.fields.traceIdSynchro,
		tests.fields.traceIdCache)
	reportTidChan := make(chan [][]byte, RunSecond)
	// 间隔report
	go func() {
		count := 0
		reportAllCost := int64(0)
		for count < RunSecond {
			count++
			t.Run(tests.name, func(t *testing.T) {
				reqIds := getTids(SampledTidPerSecond)
				var wg sync.WaitGroup
				for i := 0; i < 12; i++ {
					begin := i * SampledTidPerSecond / 12
					end := (i + 1) * SampledTidPerSecond / 12
					req := &pb.ReportTraceIdRequest{TraceIds: reqIds[begin:end]}
					go func() {
						wg.Add(1)
						start := time.Now().UnixMicro()
						got, err := s.ReportSampledTraceId(context.Background(), req)
						reportCost := time.Now().UnixMicro() - start
						//t.Logf("call report cost %d us", reportCost)
						reportAllCost += reportCost
						wg.Done()
						if (err != nil) != tests.wantErr {
							t.Errorf("ReportSampledTraceId() error = %v, wantErr %v", err, tests.wantErr)
							return
						}
						if !reflect.DeepEqual(got, tests.want) {
							t.Errorf("ReportSampledTraceId() got = %v, want %v", got, tests.want)
						}
					}()
				}
				wg.Wait()
				time.Sleep(1 * time.Second)
				reportTidChan <- reqIds
			})
		}
		time.Sleep(1 * time.Second)
		close(reportTidChan)
		t.Logf("上报采样TraceId平均耗时 : %d us", reportAllCost/(RunSecond*12))
	}()

	// 间隔filter
	sampledCount := 0
	notSampledCount := 0
	allFilterCount := 0
	uscost := int64(0)
	actualCount := 0
	for sampledTids := range reportTidChan {
		// 生产布隆过滤器，验证匹配是否正确。
		allTids := make([][]byte, 0)
		allTids = append(allTids, sampledTids...)
		allTids = append(allTids, getTids(GenTidPerSecond)...)

		bloomFilter := bloom.New(GenTidPerSecond+SampledTidPerSecond, BloomP)
		for _, tid := range allTids {
			bloomFilter.AddByte(tid)
		}
		req := &pb.TraceIdFilterRequest{BloomFilter: &pb.TraceIdFilterRequest_BloomFilter{
			TidBloom: bloomFilter.GetData(),
			Lookups:  int32(bloomFilter.GetLookups()),
			Count:    bloomFilter.GetCount(),
		}}

		start := time.Now().UnixMicro()
		got, err := s.FilterSampledTraceId(context.Background(), req)
		cost := time.Now().UnixMicro() - start
		t.Logf("filter sampled traceId cost %d μs", cost)
		uscost += cost

		if (err != nil) != tests.wantErr {
			t.Errorf("ReportSampledTraceId() error = %v, wantErr %v", err, tests.wantErr)
			continue
		}
		if len(sampledTids) != len(got.GetTraceIds()) {
			t.Logf("sampledTids len : %d != got.GetTraceIds len : %d", len(sampledTids), len(got.GetTraceIds()))
		}
		filterTidMap := make(map[pcommon.TraceID]struct{})
		for _, tid := range got.GetTraceIds() {
			filterTidMap[pcommon.TraceID(tid[:])] = struct{}{}
		}
		allFilterCount += len(got.GetTraceIds())
		actualCount += len(sampledTids)
		for _, tid := range sampledTids {
			if _, ok := filterTidMap[pcommon.TraceID(tid[:])]; !ok {
				notSampledCount++
				// 判断这个id是否在cache中
				//exist := tcache.TestLoad(pcommon.TraceID(tid[:]))
				//t.Errorf("tid no match : %s, exist cache = %v", fmt.Sprintf("%x", tid[:]), exist)
			} else {
				sampledCount++
			}
		}
	}
	t.Logf("实际采样traceId数: %d, 匹配返回采样traceId数: %d, 误采率:%.5f %% ,sampled count : %d, not sampled count %d, 平均耗时 %d us, 采样匹配率%.5f %%",
		actualCount, allFilterCount, (float64(allFilterCount)-float64(actualCount))/float64(actualCount)*100, sampledCount, notSampledCount,
		uscost/RunSecond, float64(sampledCount)/(float64(sampledCount)+float64(notSampledCount))*100)
}

type TestPersistentTraceId struct {
}

func (*TestPersistentTraceId) Save([]pcommon.TraceID) {

}

func (*TestPersistentTraceId) LoadAll() ([]data.PTraceId, error) {
	now := time.Now().Unix()
	res := make([]data.PTraceId, 0)
	for i := 1; i <= RunSecond; i++ {
		for _, tid := range getTids(SampledTidPerSecond) {
			res = append(res, data.PTraceId{
				TraceId:    pcommon.TraceID(tid[:]),
				ExpireTime: now + int64(i),
			})
		}
	}
	return res, nil
}

type TestSynchro struct {
}

func (s *TestSynchro) Sync(*pb.ReportTraceIdRequest) {

}
func (s *TestSynchro) Receiver() chan *pb.ReportTraceIdRequest {
	return nil
}
func (s *TestSynchro) Unsubscribe(subscriptionName string) {}
func (s *TestSynchro) Close()                              {}

func generateRandomTraceID() pcommon.TraceID {
	var traceId pcommon.TraceID
	_, err := rand.Read(traceId[:]) // 使用 rand.Read 填充 TraceId
	if err != nil {
		log.Fatalf("Failed to generate TraceID: %v", err)
	}
	return traceId
}

func getTids(num int) [][]byte {
	res := make([][]byte, num)
	for i := 0; i < num; i++ {
		tid := generateRandomTraceID()
		res[i] = tid[:]
	}
	return res
}

func getTestConfig() *conf.Application {
	return &conf.Application{
		Server: &conf.Server{
			TraceId: &conf.Server_TraceId{
				NumTraces:            3000000,
				BatchRoutinePoolSize: 200,
				ExpiresTime:          durationpb.New(time.Second * RunSecond),
			},
		},
	}
}

func TestLockup(t *testing.T) {
	for i := 100; i < 20000; {
		i += 100
		lockup := int(1.4*math.Log(float64(i)) + 1)
		t.Logf("i := %d, lockup: %d", i, lockup)
	}
}

func TestBloomDataWork(t *testing.T) {
	for i := 1000; i < 1000000; {
		i += 1000
		minWords := int(0.0325 * math.Log(float64(5200)) * float64(i))
		words := 1
		for words < minWords {
			words *= 2
		}
		t.Logf("i = %d, minWords: %d", i, words)

	}
}
