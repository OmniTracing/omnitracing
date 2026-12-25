package eval

import (
	"context"
	"fmt"
	"time"

	"github.com/ccfos/nightingale/v6/alert/aconf"
	"github.com/ccfos/nightingale/v6/alert/astats"
	"github.com/ccfos/nightingale/v6/alert/naming"
	"github.com/ccfos/nightingale/v6/alert/process"
	"github.com/ccfos/nightingale/v6/memsto"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/observe"
	"github.com/ccfos/nightingale/v6/prom"
	"github.com/ccfos/nightingale/v6/tdengine"

	"github.com/toolkits/pkg/logger"
)

type Scheduler struct {
	// key: hash
	alertRules map[string]*AlertRuleWorker

	ExternalProcessors *process.ExternalProcessorsType

	aconf aconf.Alert

	alertRuleCache        *memsto.AlertRuleCacheType
	targetCache           *memsto.TargetCacheType
	busiGroupCache        *memsto.BusiGroupCacheType
	alertMuteCache        *memsto.AlertMuteCacheType
	datasourceCache       *memsto.DatasourceCacheType
	alertMetricAliasCache *memsto.AlertMetricAliasCacheType

	promClients      *prom.PromClientMap
	tdengineClients  *tdengine.TdengineClientMap
	dataServerClient *observe.ObservDataServerClient

	naming *naming.Naming

	ctx   *ctx.Context
	stats *astats.Stats
}

func NewScheduler(aconf aconf.Alert, externalProcessors *process.ExternalProcessorsType, arc *memsto.AlertRuleCacheType, targetCache *memsto.TargetCacheType,
	busiGroupCache *memsto.BusiGroupCacheType, alertMuteCache *memsto.AlertMuteCacheType, datasourceCache *memsto.DatasourceCacheType,
	promClients *prom.PromClientMap, tdengineClients *tdengine.TdengineClientMap, naming *naming.Naming, ctx *ctx.Context, stats *astats.Stats,
	alertMetricAliasCache *memsto.AlertMetricAliasCacheType, dataServerClient *observe.ObservDataServerClient) *Scheduler {
	scheduler := &Scheduler{
		aconf:      aconf,
		alertRules: make(map[string]*AlertRuleWorker),

		ExternalProcessors: externalProcessors,

		alertRuleCache:        arc,
		targetCache:           targetCache,
		busiGroupCache:        busiGroupCache,
		alertMuteCache:        alertMuteCache,
		datasourceCache:       datasourceCache,
		alertMetricAliasCache: alertMetricAliasCache,

		promClients:      promClients,
		tdengineClients:  tdengineClients,
		naming:           naming,
		dataServerClient: dataServerClient,

		ctx:   ctx,
		stats: stats,
	}

	go scheduler.LoopSyncRules(context.Background())
	return scheduler
}

func (s *Scheduler) LoopSyncRules(ctx context.Context) {
	logger.Debugf("LoopSyncRules")
	time.Sleep(time.Duration(s.aconf.EngineDelay) * time.Second)
	duration := 9000 * time.Millisecond
	for {
		select {
		case <-ctx.Done():
			return
		case <-time.After(duration):
			s.syncAlertRules()
		}
	}
}

func (s *Scheduler) syncAlertRules() {
	ids := s.alertRuleCache.GetRuleIds()
	alertRuleWorkers := make(map[string]*AlertRuleWorker)
	externalRuleWorkers := make(map[string]*process.Processor)
	//logger.Debugf("syncAlertRules ids =%v ", ids)
	for _, id := range ids {
		//logger.Debugf("syncAlertRules id =%d ", id)
		rule := s.alertRuleCache.Get(id)
		//logger.Debugf("syncAlertRules id = %d , rule = %+v ", id, rule)
		if rule == nil {
			continue
		}

		ruleType := rule.GetRuleType()

		//logger.Debugf("syncAlertRules id = %d , ruleType = %+v ", id, ruleType)

		if rule.IsPrometheusRule() || rule.IsLokiRule() || rule.IsTdengineRule() {
			//logger.Debugf("syncAlertRules id = %d , ruleType = %+v , 111", id, ruleType)
			datasourceIds := s.promClients.Hit(rule.DatasourceIdsJson)
			//logger.Debugf("syncAlertRules promClients hit id = %d , DatasourceIdsJson = %+v , 111", id, rule.DatasourceIdsJson)

			datasourceIds = append(datasourceIds, s.tdengineClients.Hit(rule.DatasourceIdsJson)...)
			//logger.Debugf("syncAlertRules datasourceIds id = %d , datasourceIds = %+v , 111", id, datasourceIds)

			for _, dsId := range datasourceIds {
				//logger.Debugf("syncAlertRules for datasourceIds id = %d , dsId = %+v , 111", id, dsId)
				//logger.Debugf("syncAlertRules for DatasourceHashRing dsId = %+v，ruleId = %+v，Endpoint = %+v", dsId, rule.Id, s.aconf.Heartbeat.Endpoint)
				if !naming.DatasourceHashRing.IsHit(dsId, fmt.Sprintf("%d", rule.Id), s.aconf.Heartbeat.Endpoint) {
					//logger.Debugf("syncAlertRules DatasourceHashRing IsHit id = %d , dsId = %+v , 111", id, dsId)
					continue
				}
				ds := s.datasourceCache.GetById(dsId)
				if ds == nil {
					//logger.Debugf("datasource %d not found", dsId)
					continue
				}

				if ds.PluginType != ruleType {
					//logger.Debugf("datasource %d category is %s not %s", dsId, ds.PluginType, ruleType)
					continue
				}

				if ds.Status != "enabled" {
					//logger.Debugf("datasource %d status is %s", dsId, ds.Status)
					continue
				}
				processor := process.NewProcessor(rule, dsId, s.alertRuleCache, s.targetCache, s.busiGroupCache, s.alertMuteCache, s.datasourceCache, s.ctx, s.stats, s.alertMetricAliasCache)

				//logger.Debugf("syncAlertRules processor id = %d , dsId = %+v , 111", id, dsId)

				alertRule := NewAlertRuleWorker(rule, dsId, processor, s.promClients, s.tdengineClients, s.dataServerClient, s.ctx)
				alertRuleWorkers[alertRule.Hash()] = alertRule
			}
		} else if rule.IsLogRule() {
			if !naming.DatasourceHashRing.IsHit(naming.HostDatasource, fmt.Sprintf("%d", rule.Id), s.aconf.Heartbeat.Endpoint) {
				continue
			}
			processor := process.NewProcessor(rule, 0, s.alertRuleCache, s.targetCache, s.busiGroupCache, s.alertMuteCache, s.datasourceCache, s.ctx, s.stats, s.alertMetricAliasCache)
			alertRule := NewAlertRuleWorker(rule, 0, processor, s.promClients, s.tdengineClients, s.dataServerClient, s.ctx)
			alertRuleWorkers[alertRule.Hash()] = alertRule
		} else if (rule.IsHostRule()) && s.ctx.IsCenter {
			//logger.Debugf("syncAlertRules id = %d , ruleType = %+v , 222", id, ruleType)
			// all host rule will be processed by center instance
			if !naming.DatasourceHashRing.IsHit(naming.HostDatasource, fmt.Sprintf("%d", rule.Id), s.aconf.Heartbeat.Endpoint) {
				continue
			}
			processor := process.NewProcessor(rule, 0, s.alertRuleCache, s.targetCache, s.busiGroupCache, s.alertMuteCache, s.datasourceCache, s.ctx, s.stats, s.alertMetricAliasCache)
			alertRule := NewAlertRuleWorker(rule, 0, processor, s.promClients, s.tdengineClients, s.dataServerClient, s.ctx)
			alertRuleWorkers[alertRule.Hash()] = alertRule
		} else {
			//logger.Debugf("syncAlertRules id = %d , ruleType = %+v , 3333", id, ruleType)
			// 如果 rule 不是通过 prometheus engine 来告警的，则创建为 externalRule
			// if rule is not processed by prometheus engine, create it as externalRule
			for _, dsId := range rule.DatasourceIdsJson {
				ds := s.datasourceCache.GetById(dsId)
				if ds == nil {
					logger.Debugf("datasource %d not found", dsId)
					continue
				}

				if ds.Status != "enabled" {
					logger.Debugf("datasource %d status is %s", dsId, ds.Status)
					continue
				}
				processor := process.NewProcessor(rule, dsId, s.alertRuleCache, s.targetCache, s.busiGroupCache, s.alertMuteCache, s.datasourceCache, s.ctx, s.stats, s.alertMetricAliasCache)
				externalRuleWorkers[processor.Key()] = processor
			}
		}
	}

	//logger.Debugf("syncAlertRules alertRuleWorkers =%v ,alertRuleWorkers =%+v ,alertRules =%+v,externalRuleWorkers =%+v,Processors =%+v ", alertRuleWorkers, s.alertRules, externalRuleWorkers, s.ExternalProcessors.Processors)

	for hash, rule := range alertRuleWorkers {
		//logger.Debugf("syncAlertRules alertRuleWorkers hash = %+v , rule = %+v, alertRules hash = %+v", hash, rule, s.alertRules[hash])
		if _, has := s.alertRules[hash]; !has {
			//logger.Debugf("syncAlertRules alertRuleWorkers Start hash = %+v , rule = %+v", hash, rule)
			rule.Prepare()
			rule.Start()
			s.alertRules[hash] = rule
		}
	}

	for hash, rule := range s.alertRules {
		//logger.Debugf("syncAlertRules alertRules hash = %+v , rule = %+v ", hash, rule)
		if _, has := alertRuleWorkers[hash]; !has {
			rule.Stop()
			delete(s.alertRules, hash)
		}
	}

	s.ExternalProcessors.ExternalLock.Lock()
	for key, processor := range externalRuleWorkers {
		//logger.Debugf("syncAlertRules alertRules key = %+v  ", key)
		if curProcessor, has := s.ExternalProcessors.Processors[key]; has {
			// rule存在,且hash一致,认为没有变更,这里可以根据需求单独实现一个关联数据更多的hash函数
			if processor.Hash() == curProcessor.Hash() {
				continue
			}
		}

		// 现有规则中没有rule以及有rule但hash不一致的场景，需要触发rule的update
		processor.RecoverAlertCurEventFromDb()
		s.ExternalProcessors.Processors[key] = processor
	}

	for key := range s.ExternalProcessors.Processors {
		//logger.Debugf("syncAlertRules Processors key = %+v  ", key)
		if _, has := externalRuleWorkers[key]; !has {
			delete(s.ExternalProcessors.Processors, key)
		}
	}
	s.ExternalProcessors.ExternalLock.Unlock()

	logger.Infof("syncAlertRules done, local alert rules: %d, external processors: %d", len(s.alertRules), len(s.ExternalProcessors.Processors))
}
