package metadata

import (
	"go.opentelemetry.io/collector/component"
)

var (
	Type      = component.MustNewType("span_count")
	ScopeName = "github.com/omnitracing/omnitracing/collector/processor/spancountprocessor"
)

const (
	TracesStability = component.StabilityLevelBeta
)
