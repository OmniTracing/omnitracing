// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor"

import (
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"time"
)

type DecisionCacheConfig struct {
	// SampledCacheSize specifies the size of the cache that holds the sampled trace IDs.
	// This value will be the maximum amount of trace IDs that the cache can hold before overwriting previous IDs.
	// For effective use, this value should be at least an order of magnitude greater than Config.NumTraces.
	// If left as default 0, a no-op DecisionCache will be used.
	SampledCacheSize int `mapstructure:"sampled_cache_size"`
	// NonSampledCacheSize specifies the size of the cache that holds the non-sampled trace IDs.
	// This value will be the maximum amount of trace IDs that the cache can hold before overwriting previous IDs.
	// For effective use, this value should be at least an order of magnitude greater than Config.NumTraces.
	// If left as default 0, a no-op DecisionCache will be used.
	NonSampledCacheSize int `mapstructure:"non_sampled_cache_size"`
}

// Config holds the configuration for tail-based sampling.
type Config struct {
	// DecisionWait is the desired wait time from the arrival of the first span of
	// trace until the decision about sampling it or not is evaluated.
	DecisionWait time.Duration `mapstructure:"decision_wait"`
	// NumTraces is the number of traces kept on memory. Typically most of the data
	// of a trace is released after a sampling decision is taken.
	NumTraces uint64 `mapstructure:"num_traces"`
	// ExpectedNewTracesPerSec sets the expected number of new traces sending to the tail sampling processor
	// per second. This helps with allocating data structures with closer to actual usage size.
	ExpectedNewTracesPerSec uint64 `mapstructure:"expected_new_traces_per_sec"`
	// PolicyCfgs sets the tail-based sampling policy which makes a sampling decision
	// for a given trace when requested.
	PolicyCfgs []config.PolicyCfg `mapstructure:"policies"`
	// DecisionCache holds configuration for the decision cache(s)
	DecisionCache DecisionCacheConfig `mapstructure:"decision_cache"`
	// Options allows for additional configuration of the tail-based sampling processor in code.
	Options []Option `mapstructure:"-"`
	// report coordinator sampled traceId sampler size
	CoordReporterBatchSize uint64 `mapstructure:"coord_reporter_batch_size"`
	// report coordinator sampled traceId sampler interval
	CoordReporterBatchInterval time.Duration `mapstructure:"coord_reporter_batch_interval"`
	// bloom filter false positives default 6000
	BloomFalsePositives uint64 `mapstructure:"bloom_false_positives"`
	// coordinator address
	CoordAddr string `mapstructure:"coord_addr"`
	// services from start config
	Services string `mapstructure:"services"`
	// record sampled policy
	RecordSampledPolicy bool `mapstructure:"record_sampled_policy"`
}
