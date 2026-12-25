package metadata

import "github.com/google/wire"

var ProviderSet = wire.NewSet(NewTelemetryBuilder)
