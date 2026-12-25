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

func TestAndHelper(t *testing.T) {
	t.Run("valid", func(t *testing.T) {
		actual, err := getNewAndPolicy(componenttest.NewNopTelemetrySettings(), &config.AndCfg{
			SubPolicyCfg: []config.AndSubPolicyCfg{
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name:       "test-and-policy-1",
						Type:       config.Latency,
						LatencyCfg: config.LatencyCfg{ThresholdMs: 100},
					},
				},
			},
		}, "")
		require.NoError(t, err)

		expected := sampling.NewAnd(zap.NewNop(), []sampling.PolicyEvaluator{
			sampling.NewLatency(componenttest.NewNopTelemetrySettings(), 100, 0),
		})
		assert.Equal(t, expected, actual)
	})

	t.Run("unsupported sampling policy type", func(t *testing.T) {
		_, err := getNewAndPolicy(componenttest.NewNopTelemetrySettings(), &config.AndCfg{
			SubPolicyCfg: []config.AndSubPolicyCfg{
				{
					SharedPolicyCfg: config.SharedPolicyCfg{
						Name: "test-and-policy-2",
						Type: config.And, // nested and is not allowed
					},
				},
			},
		}, "")
		require.EqualError(t, err, "unknown sampling policy type and")
	})
}
