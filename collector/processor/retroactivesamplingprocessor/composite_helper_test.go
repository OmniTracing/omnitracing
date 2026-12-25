// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess

import (
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"
	"testing"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.opentelemetry.io/collector/component/componenttest"
	"go.uber.org/zap"
)

func TestCompositeHelper(t *testing.T) {
	t.Run("valid", func(t *testing.T) {
		actual, err := getNewCompositePolicy(componenttest.NewNopTelemetrySettings(), &config.CompositeCfg{
			MaxTotalSpansPerSecond: 1000,
			PolicyOrder:            []string{"test-composite-policy-1"},
			SubPolicyCfg: []config.CompositeSubPolicyCfg{
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:       "test-composite-policy-1",
						Type:       config.Latency,
						LatencyCfg: config.LatencyCfg{ThresholdMs: 100},
					},
				},
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:       "test-composite-policy-2",
						Type:       config.Latency,
						LatencyCfg: config.LatencyCfg{ThresholdMs: 200},
					},
				},
			},
			RateAllocation: []config.RateAllocationCfg{
				{
					Policy:  "test-composite-policy-1",
					Percent: 25,
				},
				{
					Policy:  "test-composite-policy-2",
					Percent: 0, // will be populated with default
				},
			},
		}, "")
		require.NoError(t, err)

		expected := sampling.NewComposite(zap.NewNop(), 1000, []sampling.SubPolicyEvalParams{
			{
				Evaluator:         sampling.NewLatency(componenttest.NewNopTelemetrySettings(), 100, 0),
				MaxSpansPerSecond: 250,
				Name:              "test-composite-policy-1",
			},
			{
				Evaluator:         sampling.NewLatency(componenttest.NewNopTelemetrySettings(), 200, 0),
				MaxSpansPerSecond: 500,
				Name:              "test-composite-policy-2",
			},
		}, sampling.MonotonicClock{}, false)
		assert.Equal(t, expected, actual)
	})

	t.Run("unsupported sampling policy type", func(t *testing.T) {
		_, err := getNewCompositePolicy(componenttest.NewNopTelemetrySettings(), &config.CompositeCfg{
			SubPolicyCfg: []config.CompositeSubPolicyCfg{
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "test-composite-policy-1",
						Type: config.Composite, // nested composite is not allowed
					},
				},
			},
		}, "")
		require.EqualError(t, err, "unknown sampling policy type composite")
	})
}
