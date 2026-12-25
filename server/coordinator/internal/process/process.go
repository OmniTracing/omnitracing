package process

import (
	"github.com/google/wire"
	"github.com/omnitracing/omnitracing/server/coordinator/internal/cache"
)

var ProviderSet = wire.NewSet(NewRedisPubSubSynchro, NewTraceIdSynchro, cache.NewBatcher)
