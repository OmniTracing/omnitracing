// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0

package retroactivesamplingprocess // import "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor"

import (
	confWatcher "github.com/omnitracing/omnitracing/collector/confmap/provider/coordinatorprovider/watcher"
	policyCfg "github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/config"
	"github.com/omnitracing/omnitracing/collector/processor/retroactivesamplingprocessor/internal/sampling"
	"go.opentelemetry.io/collector/component"
	"go.uber.org/zap"
)

func getNewAndPolicy(settings component.TelemetrySettings, config *policyCfg.AndCfg, confKeyPrefix string) (sampling.PolicyEvaluator, error) {
	subPolicyEvaluators, err := buildAndSubPolicy(settings, config.SubPolicyCfg, confKeyPrefix)
	if err != nil {
		return nil, err
	}
	andPolicy := sampling.NewAnd(settings.Logger, subPolicyEvaluators)

	// 更新and子策略
	confWatcher.WatchWithValue(confKeyPrefix, config, func(key string, newVal interface{}, oldVal any) {
		newAndCfg, ok := newVal.(*policyCfg.AndCfg)
		if !ok {
			settings.Logger.Error("update AndPolicy config fail: cannot convert to AndCfg")
			return
		}
		newSubPoliciesEvaluators, err := buildAndSubPolicy(settings, newAndCfg.SubPolicyCfg, confKeyPrefix)
		if err != nil {
			settings.Logger.Error("update andPolicy buildAndSubPolicy fail", zap.Error(err))
			return
		}
		andPolicy.UpdateConfig(settings, newSubPoliciesEvaluators)
	})

	return andPolicy, nil
}

// Return instance of and sub-policy
func getAndSubPolicyEvaluator(settings component.TelemetrySettings, cfg *policyCfg.AndSubPolicyCfg, confKeyPrefix string) (sampling.PolicyEvaluator, error) {
	return getSharedPolicyEvaluator(settings, &cfg.SharedPolicyCfg, confKeyPrefix+"::"+cfg.GetConfigKey(), false)
}

func buildAndSubPolicy(settings component.TelemetrySettings, andSubPolicies []policyCfg.AndSubPolicyCfg, confKeyPrefix string) ([]sampling.PolicyEvaluator, error) {
	subPolicyEvaluators := make([]sampling.PolicyEvaluator, len(andSubPolicies))
	for i := range andSubPolicies {
		subPolicyCfg := &andSubPolicies[i]
		policy, err := getAndSubPolicyEvaluator(settings, subPolicyCfg, confKeyPrefix)
		if err != nil {
			return nil, err
		}
		subPolicyEvaluators[i] = policy
	}
	return subPolicyEvaluators, nil
}
