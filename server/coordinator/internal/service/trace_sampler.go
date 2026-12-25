package service

import (
	"context"
	pb "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/cache"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/data"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/metadata"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/model"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/process"
	"github.com/omnitracing/omnitracing/server/coordinator/third_party/bloom"
	"github.com/go-kratos/kratos/v2/log"
	"google.golang.org/protobuf/types/known/emptypb"
	"time"
)

type TraceSamplerService struct {
	pb.UnimplementedTraceSamplerServer

	traceIdSynchro *process.TraceIdSynchro

	persistentTraceId data.PersistentTraceId

	traceIdCache *cache.TraceIdCache
}

func NewTraceSamplerService(pt data.PersistentTraceId, traceIdSynchro *process.TraceIdSynchro, idCache *cache.TraceIdCache) *TraceSamplerService {
	return &TraceSamplerService{persistentTraceId: pt, traceIdSynchro: traceIdSynchro, traceIdCache: idCache}
}

// FilterSampledTraceId 使用bloom过滤器获取需要采样的traceId
func (s *TraceSamplerService) FilterSampledTraceId(ctx context.Context, req *pb.TraceIdFilterRequest) (*pb.TraceIdFilterResponse, error) {
	tidBloom := req.GetBloomFilter()

	log.Debugf("get tidBloom, bit len:%d", len(tidBloom.GetTidBloom()))

	metadata.RecodeBloomSize(int64(len(tidBloom.GetTidBloom())))
	metadata.RecodeFilterRequestTimes()

	start := time.Now()
	bloomFilter := bloom.NewFilter(tidBloom.GetTidBloom(), int(tidBloom.GetLookups()), tidBloom.GetCount())
	metadata.RecodeFilterTraceIdLatency(int64(time.Since(start) / time.Microsecond))

	return &pb.TraceIdFilterResponse{
		TraceIds: model.TransformTraceIdToBytes(s.traceIdCache.BloomFilter(bloomFilter)),
	}, nil
}

func (s *TraceSamplerService) ReportSampledTraceId(_ context.Context, req *pb.ReportTraceIdRequest) (*emptypb.Empty, error) {
	traceIds := model.TransformBytesToTraceId(req.GetTraceIds())

	log.Info("ReportSampledTraceId len :", len(traceIds))

	metadata.RecodeSampledTidReportNum(int64(len(traceIds)))

	if len(traceIds) < 1 {
		return &emptypb.Empty{}, nil
	}

	// 存储到缓存
	if !s.traceIdCache.StoreBatch(traceIds) {
		log.Warn("TraceIdCache: store traceIds failed")
		return &emptypb.Empty{}, nil
	}

	// 同步数据
	s.traceIdSynchro.Sync(req)

	// 持久化
	s.persistentTraceId.Save(traceIds)

	return &emptypb.Empty{}, nil
}
