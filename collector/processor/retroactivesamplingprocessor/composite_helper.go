// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor"

import (
	confWatcher "github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider/watcher"
	policyCfg "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"go.opentelemetry.io/collector/component"
	"go.uber.org/zap"

	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/telemetry"
)

func getNewCompositePolicy(settings component.TelemetrySettings, config *policyCfg.CompositeCfg, confKeyPrefix string) (sampling.PolicyEvaluator, error) {
	subPolicyEvalParams, err := buildCompositeSubPolicy(settings, config, confKeyPrefix)
	if err != nil {
		return nil, err
	}

	compositePolicy := sampling.NewComposite(settings.Logger, config.MaxTotalSpansPerSecond, subPolicyEvalParams, sampling.MonotonicClock{}, telemetry.IsRecordPolicyEnabled())

	confWatcher.WatchWithValue(confKeyPrefix, config, func(key string, newVal any, oldVal any) {
		newCompositeCfg, ok := newVal.(*policyCfg.CompositeCfg)
		if !ok {
			settings.Logger.Error("update CompositeConfig fail: cannot convert to CompositeCfg")
			return
		}
		newSubPolicyEvalParams, err := buildCompositeSubPolicy(settings, newCompositeCfg, confKeyPrefix)
		if err != nil {
			settings.Logger.Error("update compositePolicy buildCompositeSubPolicy fail", zap.Error(err))
			return
		}
		newConfigMap := make(map[string]interface{})
		newConfigMap["subPolicy"] = newSubPolicyEvalParams
		newConfigMap["maxTotalSpansPerSecond"] = newCompositeCfg.MaxTotalSpansPerSecond
		compositePolicy.UpdateConfig(settings, newConfigMap)
	})

	return compositePolicy, nil
}

// Apply rate allocations to the sub-policies
func getRateAllocationMap(config *policyCfg.CompositeCfg) map[string]float64 {
	rateAllocationsMap := make(map[string]float64)
	maxTotalSPS := float64(config.MaxTotalSpansPerSecond)
	// Default SPS determined by equally diving number of sub policies
	defaultSPS := maxTotalSPS / float64(len(config.SubPolicyCfg))
	for _, rAlloc := range config.RateAllocation {
		if rAlloc.Percent > 0 {
			rateAllocationsMap[rAlloc.Policy] = (float64(rAlloc.Percent) / 100) * maxTotalSPS
		} else {
			rateAllocationsMap[rAlloc.Policy] = defaultSPS
		}
	}
	return rateAllocationsMap
}

// Return instance of composite sub-policy
func getCompositeSubPolicyEvaluator(settings component.TelemetrySettings, cfg *policyCfg.CompositeSubPolicyCfg, confKeyPrefix string) (sampling.PolicyEvaluator, error) {
	switch cfg.Type {
	case policyCfg.And:
		return getNewAndPolicy(settings, &cfg.AndCfg, confKeyPrefix+"::"+cfg.GetConfigKey())
	default:
		return getSharedPolicyEvaluator(settings, &cfg.SharedPolicyCfg, confKeyPrefix+"::"+cfg.GetConfigKey(), false)
	}
}

func buildCompositeSubPolicy(settings component.TelemetrySettings, compositeCfg *policyCfg.CompositeCfg, confKeyPrefix string) ([]sampling.SubPolicyEvalParams, error) {
	subPolicyEvalParams := make([]sampling.SubPolicyEvalParams, len(compositeCfg.SubPolicyCfg))
	rateAllocationsMap := getRateAllocationMap(compositeCfg)
	for i := range compositeCfg.SubPolicyCfg {
		subPolicyCfg := &compositeCfg.SubPolicyCfg[i]
		policy, err := getCompositeSubPolicyEvaluator(settings, subPolicyCfg, confKeyPrefix)
		if err != nil {
			return nil, err
		}

		evalParams := sampling.SubPolicyEvalParams{
			Evaluator:         policy,
			MaxSpansPerSecond: int64(rateAllocationsMap[subPolicyCfg.Name]),
			Name:              subPolicyCfg.Name,
		}
		subPolicyEvalParams[i] = evalParams
	}
	return subPolicyEvalParams, nil
}
