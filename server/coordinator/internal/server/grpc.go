package server

import (
	coord "github.com/omnitracing/omnitracing/server/coordinator/api/coord"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/service"
	"github.com/go-kratos/kratos/v2/middleware/recovery"
	"github.com/go-kratos/kratos/v2/transport/grpc"
)

// NewGRPCServer new a gRPC server.
func NewGRPCServer(bc *conf.Application, traceSamplerSvc *service.TraceSamplerService,
	agentCollectorConfigSvc *service.AgentCollectorConfigService) *grpc.Server {
	var opts = []grpc.ServerOption{
		grpc.Middleware(
			recovery.Recovery(),
		),
	}
	c := bc.Server
	if c.Grpc.Network != "" {
		opts = append(opts, grpc.Network(c.Grpc.Network))
	}
	if c.Grpc.Addr != "" {
		opts = append(opts, grpc.Address(c.Grpc.Addr))
	}
	if c.Grpc.Timeout != nil {
		opts = append(opts, grpc.Timeout(c.Grpc.Timeout.AsDuration()))
	}
	srv := grpc.NewServer(opts...)
	coord.RegisterTraceSamplerServer(srv, traceSamplerSvc)
	coord.RegisterAgentCollectorConfigServer(srv, agentCollectorConfigSvc)
	return srv
}
