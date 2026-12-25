package data

import (
	"github.com/google/wire"
	"go.opentelemetry.io/collector/pdata/pcommon"
)

// ProviderSet is data providers.
var ProviderSet = wire.NewSet(NewRedisPersistent)

type PersistentTraceId interface {
	Save([]pcommon.TraceID)

	LoadAll() ([]PTraceId, error)
}

type PTraceId struct {
	TraceId    pcommon.TraceID
	ExpireTime int64
}
