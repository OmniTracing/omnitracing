package conn

import (
	"context"
	"errors"
	"fmt"
	coord "github.com/omnitracing/omnitracing/collector/internal/coordinatorclient/proto"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/utils/bloom/bloom"
	"go.uber.org/zap"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
	"google.golang.org/protobuf/types/known/emptypb"
	"sync"
)

// CoordinatorClient 管理coordinator客户端连接，会定时重连，以保证长连接负载均衡
type CoordinatorClient struct {
	logger    *zap.Logger
	connPool  Pool
	closeOnce sync.Once
}

type ServiceConfigVersion struct {
	ServiceName string
	// 动态配置版本号，初始为-1（因为默认配置版本为0），表示拉取最新配置,
	DynamicConfigVersion int32
	// 静态配置版本号，初始为-1（因为默认配置版本为0），表示拉取最新配置，
	StaticConfigVersion int32
	// 环境 uat prod等
	Namespace string
}

const UnavailableRetryCount = 2

func NewCoordinatorClient(logger *zap.Logger, addr string) (*CoordinatorClient, error) {
	pool, err := GetConnPool(logger, addr)
	if err != nil {
		return nil, err
	}

	return &CoordinatorClient{
		connPool:  pool,
		logger:    logger,
		closeOnce: sync.Once{},
	}, nil
}

func (c *CoordinatorClient) ReportSampledTraceId(sampledTraceIds [][]byte) {
	request := &coord.ReportTraceIdRequest{TraceIds: sampledTraceIds}

	_, err := retryOnUnavailable[*emptypb.Empty](c, func() (*emptypb.Empty, error) {
		return c.connPool.GetSamplerClient().ReportSampledTraceId(context.Background(), request)
	})
	if err != nil {
		c.logger.Error("ReportSampledTraceId", zap.Error(err))
	}
}

func (c *CoordinatorClient) FilterSampledTraceId(filter *bloom.Filter) ([][]byte, error) {
	request := &coord.TraceIdFilterRequest{
		BloomFilter: &coord.TraceIdFilterRequest_BloomFilter{
			TidBloom: filter.GetData(),
			Lookups:  int32(filter.GetLookups()),
			Count:    filter.Count(),
		},
	}

	res, err := retryOnUnavailable[*coord.TraceIdFilterResponse](c, func() (*coord.TraceIdFilterResponse, error) {
		return c.connPool.GetSamplerClient().FilterSampledTraceId(context.Background(), request)
	})

	if err != nil {
		return nil, err
	}

	if res == nil {
		return nil, errors.New("filter response is nil")
	}

	return res.GetTraceIds(), nil
}

func (c *CoordinatorClient) GetLastConfig(serviceConfigVersions []*ServiceConfigVersion, updateStaticConfig bool) ([]byte, bool, error) {
	requestSvcCfgVersions := make([]*coord.ServiceConfigVersion, 0)
	configMap := make(map[string]*ServiceConfigVersion)

	for _, svcCfgVersion := range serviceConfigVersions {
		configMap[svcCfgVersion.ServiceName] = svcCfgVersion
		requestSvcCfgVersions = append(requestSvcCfgVersions, &coord.ServiceConfigVersion{
			ServicesName: svcCfgVersion.ServiceName,
			DVersion:     svcCfgVersion.DynamicConfigVersion,
			SVersion:     svcCfgVersion.StaticConfigVersion,
			Namespace:    svcCfgVersion.Namespace,
		})
	}
	request := &coord.AgentCollectorConfigRequest{
		ServiceConfigVersions: requestSvcCfgVersions,
		UpdateStaticConfig:    updateStaticConfig,
	}

	res, err := retryOnUnavailable[*coord.AgentCollectorConfigResponse](c, func() (*coord.AgentCollectorConfigResponse, error) {
		if c.connPool != nil {
			return c.connPool.GetConfigClient().GetConfig(context.Background(), request)
		}
		return nil, errors.New("conn pool is nil")
	})

	if err != nil {
		return nil, false, err
	}

	if res == nil {
		return nil, false, errors.New("config response is nil")
	}

	for _, config := range res.ServiceConfigVersion {
		// 更新版本
		if svcCfg, ok := configMap[config.ServicesName]; ok {
			svcCfg.DynamicConfigVersion = config.DVersion
			svcCfg.StaticConfigVersion = config.SVersion
		}
	}
	return res.Config, res.ReloadUpdate, nil
}

func retryOnUnavailable[T any](c *CoordinatorClient, f func() (T, error)) (result T, err error) {
	try := 0
	for try <= UnavailableRetryCount {
		result, err = f()
		if err != nil {
			st, ok := status.FromError(err)
			if ok && st.Code() == codes.Canceled {
				c.logger.Warn("Failed to request coordinator, get err code Canceled", zap.Error(err), zap.Int("tryCount", try))
				try = try + 1
				continue
			}
			if ok && st.Code() == codes.Unavailable {
				c.logger.Warn("Failed to request coordinator, get err code Unavailable", zap.Error(err), zap.Int("tryCount", try))
				c.connPool.TryNewConn()
				try = try + 1
				continue
			}
			c.logger.Error("failed to request coordinator, err :", zap.Error(err))
			return result, err
		}
		try = UnavailableRetryCount + 1
		return result, nil
	}
	// 返回nil,nil
	return result, nil
}

func (c *CoordinatorClient) Close() {
	c.closeOnce.Do(func() {
		if c.connPool != nil {
			c.connPool.Close()
		}
	})
}

func (s *ServiceConfigVersion) String() string {
	if s == nil {
		return "nil"
	}
	return fmt.Sprintf(
		"{ServiceName: %s, DynamicVersion: %d, StaticVersion: %d}",
		s.ServiceName,
		s.DynamicConfigVersion,
		s.StaticConfigVersion,
	)
}
