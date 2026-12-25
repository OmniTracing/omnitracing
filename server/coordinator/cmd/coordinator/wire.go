//go:build wireinject
// +build wireinject

// The build tag makes sure the stub is not built in the final build.

package main

import (
	"github.com/omnitracing/omnitracing/server/coordinator/internal/cache"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/conf"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/data"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/process"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/server"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/service"

	"github.com/go-kratos/kratos/v2"
	"github.com/go-kratos/kratos/v2/log"
	"github.com/google/wire"
)

// wireApp init kratos application.
func wireApp(*conf.Application, log.Logger) (*kratos.App, func(), error) {
	panic(wire.Build(server.ProviderSet, data.ProviderSet, service.ProviderSet, process.ProviderSet, cache.ProviderSet, newApp))
}
