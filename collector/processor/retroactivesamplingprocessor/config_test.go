// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess

import (
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"path/filepath"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/confmap/confmaptest"

	"github.com/open-telemetry/opentelemetry-collector-contrib/pkg/ottl"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/metadata"
)

func TestLoadConfig(t *testing.T) {
	t.Parallel()

	cm, err := confmaptest.LoadConf(filepath.Join("testdata", "tail_sampling_config.yaml"))
	require.NoError(t, err)

	factory := NewFactory()
	cfg := factory.CreateDefaultConfig()

	sub, err := cm.Sub(component.NewIDWithName(metadata.Type, "").String())
	require.NoError(t, err)
	require.NoError(t, sub.Unmarshal(cfg))

	assert.Equal(t,
		&Config{
			DecisionWait:            10 * time.Second,
			NumTraces:               100,
			ExpectedNewTracesPerSec: 10,
			DecisionCache:           DecisionCacheConfig{SampledCacheSize: 1_000, NonSampledCacheSize: 10_000},
			PolicyCfgs: []config.PolicyCfg{
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "test-policy-1",
						Type: config.AlwaysSample,
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:       "test-policy-2",
						Type:       config.Latency,
						LatencyCfg: config.LatencyCfg{ThresholdMs: 5000},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:                "test-policy-3",
						Type:                config.NumericAttribute,
						NumericAttributeCfg: config.NumericAttributeCfg{Key: "key1", MinValue: 50, MaxValue: 100},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:             "test-policy-4",
						Type:             config.Probabilistic,
						ProbabilisticCfg: config.ProbabilisticCfg{HashSalt: "custom-salt", SamplingPercentage: 0.1},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:          "test-policy-5",
						Type:          config.StatusCode,
						StatusCodeCfg: config.StatusCodeCfg{StatusCodes: []string{"ERROR", "UNSET"}},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:               "test-policy-6",
						Type:               config.StringAttribute,
						StringAttributeCfg: config.StringAttributeCfg{Key: "key2", Values: []string{"value1", "value2"}},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:            "test-policy-7",
						Type:            config.RateLimiting,
						RateLimitingCfg: config.RateLimitingCfg{SpansPerSecond: 35},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:         "test-policy-8",
						Type:         config.SpanCount,
						SpanCountCfg: config.SpanCountCfg{MinSpans: 2, MaxSpans: 20},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:          "test-policy-9",
						Type:          config.TraceState,
						TraceStateCfg: config.TraceStateCfg{Key: "key3", Values: []string{"value1", "value2"}},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:                "test-policy-10",
						Type:                config.BooleanAttribute,
						BooleanAttributeCfg: config.BooleanAttributeCfg{Key: "key4", Value: true},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "test-policy-11",
						Type: config.OTTLCondition,
						OTTLConditionCfg: config.OTTLConditionCfg{
							ErrorMode:           ottl.IgnoreError,
							SpanConditions:      []string{"attributes[\"test_attr_key_1\"] == \"test_attr_val_1\"", "attributes[\"test_attr_key_2\"] != \"test_attr_val_1\""},
							SpanEventConditions: []string{"name != \"test_span_event_name\"", "attributes[\"test_event_attr_key_2\"] != \"test_event_attr_val_1\""},
						},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "and-policy-1",
						Type: config.And,
					},
					AndCfg: config.AndCfg{
						SubPolicyCfg: []config.AndSubPolicyCfg{
							{
								SharedPolicyCfg: config.SharedPolicyCfg{
									Name:                "test-and-policy-1",
									Type:                config.NumericAttribute,
									NumericAttributeCfg: config.NumericAttributeCfg{Key: "key1", MinValue: 50, MaxValue: 100},
								},
							},
							{
								SharedPolicyCfg: config.SharedPolicyCfg{
									Name:               "test-and-policy-2",
									Type:               config.StringAttribute,
									StringAttributeCfg: config.StringAttributeCfg{Key: "key2", Values: []string{"value1", "value2"}},
								},
							},
						},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "composite-policy-1",
						Type: config.Composite,
					},
					CompositeCfg: config.CompositeCfg{
						MaxTotalSpansPerSecond: 1000,
						PolicyOrder:            []string{"test-composite-policy-1", "test-composite-policy-2", "test-composite-policy-3"},
						SubPolicyCfg: []config.CompositeSubPolicyCfg{
							{
								SharedPolicyCfg: config.SharedPolicyCfg{
									Name:                "test-composite-policy-1",
									Type:                config.NumericAttribute,
									NumericAttributeCfg: config.NumericAttributeCfg{Key: "key1", MinValue: 50, MaxValue: 100},
								},
							},
							{
								SharedPolicyCfg: config.SharedPolicyCfg{
									Name:               "test-composite-policy-2",
									Type:               config.StringAttribute,
									StringAttributeCfg: config.StringAttributeCfg{Key: "key2", Values: []string{"value1", "value2"}},
								},
							},
							{
								SharedPolicyCfg: config.SharedPolicyCfg{
									Name: "test-composite-policy-3",
									Type: config.AlwaysSample,
								},
							},
						},
						RateAllocation: []config.RateAllocationCfg{
							{
								Policy:  "test-composite-policy-1",
								Percent: 50,
							},
							{
								Policy:  "test-composite-policy-2",
								Percent: 25,
							},
						},
					},
				},
			},
		}, cfg)
}
