package process

import (
	"bytes"
	"fmt"
	"html/template"
	"sort"
	"strings"
	"sync"
	"time"

	"github.com/ccfos/nightingale/v6/center/rule"

	"github.com/ccfos/nightingale/v6/alert/astats"
	"github.com/ccfos/nightingale/v6/alert/common"
	"github.com/ccfos/nightingale/v6/alert/dispatch"
	"github.com/ccfos/nightingale/v6/alert/mute"
	"github.com/ccfos/nightingale/v6/alert/queue"
	"github.com/ccfos/nightingale/v6/memsto"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/tplx"
	"github.com/ccfos/nightingale/v6/prom"
	"github.com/toolkits/pkg/logger"
	"github.com/toolkits/pkg/str"
)

type EventMuteHookFunc func(event *models.AlertCurEvent) bool

type ExternalProcessorsType struct {
	ExternalLock sync.RWMutex
	Processors   map[string]*Processor
}

var ExternalProcessors ExternalProcessorsType

func NewExternalProcessors() *ExternalProcessorsType {
	return &ExternalProcessorsType{
		Processors: make(map[string]*Processor),
	}
}

func (e *ExternalProcessorsType) GetExternalAlertRule(datasourceId, id int64) (*Processor, bool) {
	e.ExternalLock.RLock()
	defer e.ExternalLock.RUnlock()
	processor, has := e.Processors[common.RuleKey(datasourceId, id)]
	return processor, has
}

type HandleEventFunc func(event *models.AlertCurEvent)

type Processor struct {
	datasourceId int64

	rule     *models.AlertRule
	fires    *AlertCurEventMap
	pendings *AlertCurEventMap
	// 记录上次事件
	preHisEvents *AlertCurEventMap

	inhibit bool

	tagsMap    map[string]string
	tagsArr    []string
	target     string
	targetNote string
	groupName  string

	atertRuleCache        *memsto.AlertRuleCacheType
	TargetCache           *memsto.TargetCacheType
	BusiGroupCache        *memsto.BusiGroupCacheType
	alertMuteCache        *memsto.AlertMuteCacheType
	datasourceCache       *memsto.DatasourceCacheType
	alertMetricAliasCache *memsto.AlertMetricAliasCacheType

	promClients *prom.PromClientMap
	ctx         *ctx.Context
	Stats       *astats.Stats

	HandleFireEventHook    HandleEventFunc
	HandleRecoverEventHook HandleEventFunc
	EventMuteHook          EventMuteHookFunc
}

func (p *Processor) Key() string {
	return common.RuleKey(p.datasourceId, p.rule.Id)
}

func (p *Processor) DatasourceId() int64 {
	return p.datasourceId
}

func (p *Processor) Hash() string {
	return str.MD5(fmt.Sprintf("%d_%d_%s_%d",
		p.rule.Id,
		p.rule.PromEvalInterval,
		p.rule.RuleConfig,
		p.datasourceId,
	))
}

func NewProcessor(rule *models.AlertRule, datasourceId int64, atertRuleCache *memsto.AlertRuleCacheType, targetCache *memsto.TargetCacheType,
	busiGroupCache *memsto.BusiGroupCacheType, alertMuteCache *memsto.AlertMuteCacheType, datasourceCache *memsto.DatasourceCacheType, ctx *ctx.Context,
	stats *astats.Stats, alertMetricAliasCache *memsto.AlertMetricAliasCacheType) *Processor {

	p := &Processor{
		datasourceId: datasourceId,
		rule:         rule,

		TargetCache:           targetCache,
		BusiGroupCache:        busiGroupCache,
		alertMuteCache:        alertMuteCache,
		atertRuleCache:        atertRuleCache,
		datasourceCache:       datasourceCache,
		alertMetricAliasCache: alertMetricAliasCache,

		ctx:   ctx,
		Stats: stats,

		HandleFireEventHook:    func(event *models.AlertCurEvent) {},
		HandleRecoverEventHook: func(event *models.AlertCurEvent) {},
		EventMuteHook:          func(event *models.AlertCurEvent) bool { return false },
	}

	p.mayHandleGroup()
	return p
}

func (p *Processor) Handle(anomalyPoints []common.AnomalyPoint, from string, inhibit bool) {
	// 有可能rule的一些配置已经发生变化，比如告警接收人、callbacks等
	// 这些信息的修改是不会引起worker restart的，但是确实会影响告警处理逻辑
	// 所以，这里直接从memsto.AlertRuleCache中获取并覆盖
	p.inhibit = inhibit
	cachedRule := p.atertRuleCache.Get(p.rule.Id)
	//logger.Debugf("Eval recoverPoints cachedRule = %+v , anomalyPoints = %+v, from = %+v, inhibit = %+v", cachedRule, anomalyPoints, from, inhibit)
	if cachedRule == nil {
		logger.Errorf("rule not found %+v", anomalyPoints)
		return
	}
	p.rule = cachedRule
	now := time.Now().Unix()
	alertingKeys := map[string]struct{}{}

	// 根据 event 的 tag 将 events 分组，处理告警抑制的情况
	eventsMap := make(map[string][]*models.AlertCurEvent)
	for _, anomalyPoint := range anomalyPoints {
		event := p.BuildEvent(anomalyPoint, from, now)
		//logger.Debugf("Eval recoverPoints cachedRule = %+v , anomalyPoint = %+v, event = %+v", cachedRule, anomalyPoint, event)
		//logger.Debugf("Eval recoverPoints anomalyPoint, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
		// 如果 event 被 mute 了,本质也是 fire 的状态,这里无论如何都添加到 alertingKeys 中,防止 fire 的事件自动恢复了
		hash := event.Hash
		alertingKeys[hash] = struct{}{}
		// 记录上次事件
		p.preHisEvents.Set(hash, event)
		if mute.IsMuted(cachedRule, event, p.TargetCache, p.alertMuteCache) {
			//logger.Debugf("Eval recoverPoints ismuted, cachedRule = %+v , anomalyPoints = %+v, from = %+v, inhibit = %+v", cachedRule, anomalyPoints, from, inhibit)
			logger.Debugf("Eval recoverPoints ismuted, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			p.Stats.CounterMuteTotal.WithLabelValues(event.GroupName).Inc()
			//logger.Debugf("rule_eval:%s event:%v is muted", p.Key(), event)
			continue
		}

		if p.EventMuteHook(event) {
			//logger.Debugf("Eval recoverPoints EventMuteHook, cachedRule = %+v , anomalyPoints = %+v, from = %+v, inhibit = %+v", cachedRule, anomalyPoints, from, inhibit)
			logger.Debugf("Eval EventMuteHook, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			continue
		}

		tagHash := TagHash(anomalyPoint)
		eventsMap[tagHash] = append(eventsMap[tagHash], event)
	}

	//logger.Debugf("Eval recoverPoints EventMuteHook, cachedRule = %+v , anomalyPoints = %+v, from = %+v, inhibit = %+v, eventsMap = %+v", cachedRule, anomalyPoints, from, inhibit, eventsMap)

	for _, events := range eventsMap {
		//logger.Debugf("Eval recoverPoints EventMuteHook, cachedRule = %+v , anomalyPoints = %+v, from = %+v, inhibit = %+v, events = %+v", cachedRule, anomalyPoints, from, inhibit, events)
		p.handleEvent(events)
	}
	// 处理恢复事件逻辑
	p.HandleRecover(alertingKeys, now)
}

func (p *Processor) BuildEvent(anomalyPoint common.AnomalyPoint, from string, now int64) *models.AlertCurEvent {
	p.fillTags(anomalyPoint)
	p.mayHandleIdent()
	hash := Hash(p.rule.Id, p.datasourceId, anomalyPoint)
	ds := p.datasourceCache.GetById(p.datasourceId)
	var dsName string
	if ds != nil {
		dsName = ds.Name
	}

	event := p.rule.GenerateNewEvent(p.ctx)
	event.TriggerTime = anomalyPoint.Timestamp
	event.TagsMap = p.tagsMap
	event.DatasourceId = p.datasourceId
	event.Cluster = dsName
	event.Hash = hash
	event.TargetIdent = p.target
	event.TargetNote = p.targetNote
	event.TriggerValue = anomalyPoint.ReadableValue()
	event.TagsJSON = p.tagsArr
	event.GroupName = p.groupName
	event.Tags = strings.Join(p.tagsArr, ",,")
	event.IsRecovered = false
	event.Callbacks = p.rule.Callbacks
	event.CallbacksJSON = p.rule.CallbacksJSON
	event.Annotations = p.rule.Annotations
	event.AnnotationsJSON = make(map[string]string)
	event.RuleConfig = p.rule.RuleConfig
	event.RuleConfigJson = p.rule.RuleConfigJson
	event.Severity = anomalyPoint.Severity
	event.ExtraConfig = p.rule.ExtraConfigJSON
	event.PromQl = anomalyPoint.Query

	if from == "inner" {
		event.LastEvalTime = now
	} else {
		event.LastEvalTime = event.TriggerTime
	}
	return event
}

func (p *Processor) buildTemplatePromQlEvenInfo(labelSet map[string]string, value string) []*models.AlertEvenMetricInfo {
	pqBuilder := p.rule.PromQLBuilderJson
	if pqBuilder == nil || len(pqBuilder.MetricSelects) == 0 {
		return nil
	}

	metricInfoMap := map[int64]*models.AlertEvenMetricInfo{}
	var infoLst []*models.AlertEvenMetricInfo

	for _, metricSelect := range pqBuilder.MetricSelects {
		var alertEventMetricInfo *models.AlertEvenMetricInfo
		metric := p.alertMetricAliasCache.GetMetricAliasById(metricSelect.MetricAliasId)
		// 替换单位
		unit := metricSelect.ChangeUnit(metric.Unit)
		// 存在相同指标，一般是范围查询和或条件 或者 波动条件
		if info, has := metricInfoMap[metricSelect.MetricAliasId]; has && !rule.IsMomOperator(metricSelect.Operator) {
			if len(info.MetricThresholdCondition) == 0 {
				info.Describe = metricSelect.GentDescribe(metric.Name, unit, false)
			} else {
				info.Describe = info.Describe + metricSelect.GentDescribe("", unit, true)
			}
			info.MetricThresholdCondition = append(info.MetricThresholdCondition, &models.ThresholdCondition{Operator: metricSelect.Operator, Value: metricSelect.Value})
			info.MainMetric = info.MainMetric | metricSelect.MainMetric
			alertEventMetricInfo = info
		} else {
			if metric == nil {
				logger.Errorf("metric alias id %d name not exist", metricSelect.MetricAliasId)
				continue
			}
			ql := metricSelect.GentEventMetricQl(p.ctx, metric, labelSet, pqBuilder.LabelGroup, metricSelect.Operator)
			// 替换附加标签
			ql, err := pqBuilder.ReplaceAttachFilter(ql)
			if err != nil {
				logger.Errorf("replace attach fileter err:%s", err)
				continue
			}
			alertEventMetricInfo = &models.AlertEvenMetricInfo{
				MetricName: metric.Name,
				MetricQl:   ql,
				Unit:       unit,
				MainMetric: metricSelect.MainMetric,
				Describe:   metricSelect.GentDescribe(metric.Name, unit, false),
				MetricThresholdCondition: []*models.ThresholdCondition{
					{
						Operator: metricSelect.Operator,
						Value:    metricSelect.Value,
					},
				},
			}
			// 波动操作不与其他operator合并
			if rule.IsMomOperator(metricSelect.Operator) {
				alertEventMetricInfo.MetricName = fmt.Sprintf("%s%s", alertEventMetricInfo.MetricName, rule.GetOperatorName(metricSelect.Operator))
				infoLst = append(infoLst, alertEventMetricInfo)
				if _, ok := metricInfoMap[metricSelect.MetricAliasId]; !ok {
					// 再加一条当前指标条件原查询语句
					rawInfo := &models.AlertEvenMetricInfo{
						MetricName:               metric.Name,
						MetricQl:                 metricSelect.GentEventMetricQl(p.ctx, metric, labelSet, pqBuilder.LabelGroup, ""),
						Unit:                     metric.Unit,
						Describe:                 alertEventMetricInfo.Describe,
						MetricThresholdCondition: []*models.ThresholdCondition{},
					}
					metricInfoMap[metricSelect.MetricAliasId] = rawInfo
				}
				continue
			}
			metricInfoMap[metricSelect.MetricAliasId] = alertEventMetricInfo
		}
		// 该值为主条件值
		if alertEventMetricInfo.MainMetric == 1 {
			alertEventMetricInfo.Value = value
		}
	}

	for _, info := range metricInfoMap {
		infoLst = append(infoLst, info)
	}
	return infoLst
}

func (p *Processor) buildMetricGroupAlertEvenInfo(labelSet map[string]string) []*models.AlertEvenMetricInfo {
	// 后续这块查询如果改为ql实时生成，那么这里就需要单独请求获取最的ql 不然会导致告警和详情图表不一致
	if p.rule.MetricAlertRuleBuilder == nil || len(p.rule.MetricAlertRuleBuilder.MetricAlertRuleConditions) == 0 {
		return nil
	}
	var infoList []*models.AlertEvenMetricInfo

	if err := p.rule.MetricAlertRuleBuilder.SetAlertEvenInfoQl(p.ctx, labelSet); err != nil {
		logger.Errorf("set alert even info ql err:%s", err)
		return nil
	}

	conditionMap := make(map[int64][]*models.MetricAlertRuleCondition)
	for _, condition := range p.rule.MetricAlertRuleBuilder.MetricAlertRuleConditions {
		if _, exist := conditionMap[condition.MetricRegistryId]; !exist {
			conditionMap[condition.MetricRegistryId] = make([]*models.MetricAlertRuleCondition, 0)
		}
		conditionMap[condition.MetricRegistryId] = append(conditionMap[condition.MetricRegistryId], condition)
	}

	for _, conditions := range conditionMap {
		var info *models.AlertEvenMetricInfo
		triggerDesc := make([]string, 0)
		if len(conditions) == 0 {
			continue
		}

		for _, condition := range conditions {
			if !rule.IsMomOperator(condition.RuleOperator) {
				// 普通触发条件，如果存在多条，可能为范围查询，合并为一条
				if info == nil {
					info = &models.AlertEvenMetricInfo{
						MetricName:               condition.MetricName,
						MetricQl:                 condition.BaseMetricQl,
						MainMetric:               condition.MainMetric,
						Unit:                     condition.Unit,
						MetricThresholdCondition: []*models.ThresholdCondition{},
					}
				}
				info.MetricThresholdCondition = append(info.MetricThresholdCondition, &models.ThresholdCondition{
					Operator: condition.RuleOperator,
					Value:    condition.TriggerValue,
				})
				triggerDesc = append(triggerDesc, condition.GetTriggerDesc())
			} else {
				// 环比条件要 单独创建一条
				momInfo := &models.AlertEvenMetricInfo{
					MetricName: fmt.Sprintf("%s%s", condition.MetricName, rule.GetOperatorName(condition.RuleOperator)),
					MetricQl:   condition.OperatorExpressQl,
					MainMetric: condition.MainMetric,
					Unit:       condition.Unit,
					MetricThresholdCondition: []*models.ThresholdCondition{{
						Operator: condition.RuleOperator,
						Value:    condition.TriggerValue,
					}},
					Describe: fmt.Sprintf("%s%s", condition.MetricName, condition.GetTriggerDesc()),
				}
				infoList = append(infoList, momInfo)
			}
		}
		// 如果普通条件都没有，说明都是环比，单独添加一条基础ql
		condition := conditions[0]
		if info == nil {
			info = &models.AlertEvenMetricInfo{
				MetricName: condition.MetricName,
				MetricQl:   condition.BaseMetricQl,
				MainMetric: 0,
				Describe:   condition.MetricName,
			}
		} else {
			info.Describe = fmt.Sprintf("%s%s", condition.MetricName, strings.Join(triggerDesc, " 且 "))
		}
		infoList = append(infoList, info)
	}
	return infoList
}

func (p *Processor) HandleRecover(alertingKeys map[string]struct{}, now int64) {
	for _, hash := range p.pendings.Keys() {
		if _, has := alertingKeys[hash]; has {
			continue
		}
		p.pendings.Delete(hash)
	}
	// 从DB恢复
	p.fromDBRecover(alertingKeys, now)
	// 从活跃事件恢复
	for hash := range p.fires.GetAll() {
		if _, has := alertingKeys[hash]; has {
			continue
		}
		p.RecoverSingle(hash, now, nil, p.fires)
	}
}

func (p *Processor) fromDBRecover(alertingKeys map[string]struct{}, now int64) {
	//logger.Debugf("HandleRecover rule:%+v, preHisEvents:%+v", p.rule, p.preHisEvents.GetAll)
	// 如果没有查询数据，根据上次查到的结果来恢复
	// 从数据库查询数据
	curEvents, err := models.AlertCurEventGetByRuleIdAndDsId(p.ctx, p.rule.Id, p.datasourceId)
	if err != nil {
		logger.Errorf("recover event from db for rule:%s failed, err:%s", p.Key(), err)
		return
	}
	hisEvents := make(map[string]*models.AlertCurEvent)
	for _, event := range curEvents {
		event.DB2Mem()
		hisEvents[event.Hash] = event
	}
	// 从DB捞取数据
	preHisEvents := NewAlertCurEventMap(hisEvents)
	//logger.Debugf("HandleRecover rule:%+v, preHisEvents:%+v", p.rule, preHisEvents.GetAll)
	for hash := range preHisEvents.GetAll() {
		if _, has := alertingKeys[hash]; has {
			//logger.Debugf("HandleRecover alertingKeys rule:%+v, hash:%+v", p.rule, hash)
			continue
		}
		event, has := preHisEvents.Get(hash)
		if !has {
			//logger.Debugf("HandleRecover preHisEvents rule:%+v, hash:%+v", p.rule, hash)
			continue
		}
		if event.IsRecovered {
			//logger.Debugf("HandleRecover preHisEvents IsRecovered rule:%+v, hash:%+v", p.rule, hash)
			continue
		}
		// 大于3个查询周期，自动恢复
		duration := int64(p.rule.PromForDuration)
		gap := now - event.LastEvalTime
		if duration > 0 && gap < (3*duration) {
			//logger.Debugf("HandleRecover duration:%+v, gap:%+v event:%+v recover, has:%+v", duration, gap, event, has)
			continue
		}
		interval := int64(p.rule.PromEvalInterval)
		if interval > 0 && gap < (5*interval) {
			//logger.Debugf("HandleRecover interval:%+v, gap:%+v event:%+v recover, has:%+v", interval, gap, event, has)
			continue
		}
		//logger.Debugf("HandleRecover RecoverSingle interval:%+v, gap:%+v event:%+v recover, has:%+v", interval, gap, event, has)
		p.RecoverSingle(hash, now, nil, preHisEvents)
	}
}

func (p *Processor) RecoverSingle(hash string, now int64, value *string, events *AlertCurEventMap) {
	cachedRule := p.rule
	if cachedRule == nil {
		return
	}
	if events == nil {
		events = p.fires
	}
	event, has := events.Get(hash)
	//logger.Debugf("rule_eval:%+v event:%+v recover, has:%+v", cachedRule, event, has)
	if !has {
		return
	}
	// 如果配置了留观时长，就不能立马恢复了
	if cachedRule.RecoverDuration > 0 && now-event.LastEvalTime < cachedRule.RecoverDuration {
		//logger.Debugf("rule_eval:%s event:%v not recover", p.Key(), event)
		return
	}
	if value != nil {
		event.TriggerValue = *value
	}

	// 没查到触发阈值的vector，姑且就认为这个vector的值恢复了
	// 我确实无法分辨，是prom中有值但是未满足阈值所以没返回，还是prom中确实丢了一些点导致没有数据可以返回，尴尬
	p.fires.Delete(hash)
	p.pendings.Delete(hash)
	p.preHisEvents.Delete(hash)

	// 可能是因为调整了promql才恢复的，所以事件里边要体现最新的promql，否则用户会比较困惑
	// 当然，其实rule的各个字段都可能发生变化了，都更新一下吧
	cachedRule.UpdateEvent(event)
	event.IsRecovered = true
	event.LastEvalTime = now

	p.HandleRecoverEventHook(event)
	p.pushEventToQueue(event)
}

func (p *Processor) handleEvent(events []*models.AlertCurEvent) {
	var fireEvents []*models.AlertCurEvent
	// severity 初始为 4, 一定为遇到比自己优先级高的事件
	severity := 4
	for _, event := range events {
		if event == nil {
			continue
		}
		if p.rule.PromForDuration == 0 {
			fireEvents = append(fireEvents, event)
			if severity > event.Severity {
				severity = event.Severity
			}
			//logger.Debugf("handleEvent event = %+v ,severity = %+v ", event, severity)
			logger.Debugf("handleEvent PromForDuration, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			continue
		}

		var preTriggerTime int64
		preEvent, has := p.pendings.Get(event.Hash)
		if has {
			p.pendings.UpdateLastEvalTime(event.Hash, event.LastEvalTime)
			preTriggerTime = preEvent.TriggerTime
		} else {
			p.pendings.Set(event.Hash, event)
			preTriggerTime = event.TriggerTime
		}

		if event.LastEvalTime-preTriggerTime+int64(event.PromEvalInterval) >= int64(p.rule.PromForDuration) {
			fireEvents = append(fireEvents, event)
			if severity > event.Severity {
				severity = event.Severity
			}
			//logger.Debugf("handleEvent LastEvalTime, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			//logger.Debugf("handleEvent event = %+v ,severity = %+v ", event, severity)
			continue
		}
		//logger.Debugf("handleEvent event = %+v  ", event)
	}

	p.inhibitEvent(fireEvents, severity)
}

func (p *Processor) inhibitEvent(events []*models.AlertCurEvent, highSeverity int) {
	for _, event := range events {
		//logger.Debugf("inhibitEvent event = %+v   ", event)
		if p.inhibit && event.Severity > highSeverity {
			//logger.Debugf("rule_eval:%s event:%+v inhibit highSeverity:%d", p.Key(), event, highSeverity)
			logger.Debugf("inhibitEvent, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			continue
		}
		p.fireEvent(event)
	}
}

func (p *Processor) fireEvent(event *models.AlertCurEvent) {
	// As p.rule maybe outdated, use rule from cache
	cachedRule := p.rule
	if cachedRule == nil {
		return
	}

	//logger.Debugf("rule_eval:%s event:%+v fire", p.Key(), event)
	if fired, has := p.fires.Get(event.Hash); has {
		p.fires.UpdateLastEvalTime(event.Hash, event.LastEvalTime)
		event.FirstTriggerTime = fired.FirstTriggerTime
		p.HandleFireEventHook(event)

		if cachedRule.NotifyRepeatStep == 0 {
			//logger.Debugf("rule_eval:%s event:%+v repeat is zero nothing to do", p.Key(), event)
			logger.Debugf("fireEvent NotifyRepeatStep == 0, RuleId = %v , RuleName = %v", event.RuleId, event.RuleName)
			// 说明不想重复通知，那就直接返回了，nothing to do
			// do not need to send alert again
			return
		}

		// 之前发送过告警了，这次是否要继续发送，要看是否过了通道静默时间
		if event.LastEvalTime >= fired.LastSentTime+int64(cachedRule.NotifyRepeatStep)*60 {
			if cachedRule.NotifyMaxNumber == 0 {
				//logger.Debugf("inhibitEvent event = %+v  ,cachedRule= %+v  ", event, cachedRule)
				// 最大可以发送次数如果是0，表示不想限制最大发送次数，一直发即可
				event.NotifyCurNumber = fired.NotifyCurNumber + 1
				p.pushEventToQueue(event)
			} else {
				// 有最大发送次数的限制，就要看已经发了几次了，是否达到了最大发送次数
				if fired.NotifyCurNumber >= cachedRule.NotifyMaxNumber {
					//logger.Debugf("rule_eval:%s event:%+v reach max number", p.Key(), event)
					//logger.Debugf("inhibitEvent event = %+v  ,cachedRule= %+v  ", event, cachedRule)
					return
				} else {
					//logger.Debugf("inhibitEvent push event = %+v  ,cachedRule= %+v  ", event, cachedRule)
					event.NotifyCurNumber = fired.NotifyCurNumber + 1
					p.pushEventToQueue(event)

				}
			}
		}
		//logger.Debugf("fireEvent, RuleId = %v , RuleName = %v, LastEvalTime = %v, LastSentTime = %v, NotifyRepeatStep = %v", event.RuleId, event.RuleName, event.LastEvalTime, fired.LastSentTime, cachedRule.NotifyRepeatStep)
	} else {
		//logger.Debugf("inhibitEvent event = %+v  ,cachedRule= %+v  ", event, cachedRule)
		event.NotifyCurNumber = 1
		event.FirstTriggerTime = event.TriggerTime
		p.HandleFireEventHook(event)
		p.pushEventToQueue(event)
	}
}

func (p *Processor) pushEventToQueue(e *models.AlertCurEvent) {
	if !e.IsRecovered {
		e.LastSentTime = e.LastEvalTime
		p.fires.Set(e.Hash, e)
	}

	// 生成故障指标
	if p.rule.PromQLBuilderJson != nil && len(p.rule.PromQLBuilderJson.MetricSelects) > 0 {
		e.AlertEventMetricInfo = p.buildTemplatePromQlEvenInfo(p.getAnomalyPointTags(e), e.TriggerValue)
	} else if p.rule.RuleType == models.PROMQL_METRIC_GROUP {
		e.AlertEventMetricInfo = p.buildMetricGroupAlertEvenInfo(p.getAnomalyPointTags(e))
	}

	// 告警事件开始事件,即连续查询命中的开始时间，为 now - duration - interval,减一次间隔时间，从第一次触发点开始算
	alertRule := p.atertRuleCache.Get(e.RuleId)
	var duration int64
	if alertRule != nil {
		if alertRule.PromForDuration >= alertRule.PromEvalInterval {
			duration = int64(alertRule.PromForDuration - alertRule.PromEvalInterval)
		}
	}
	e.EventBeginTime = e.FirstTriggerTime - duration

	dispatch.LogEvent(e, "push_queue")
	if !queue.EventQueue.PushFront(e) {
		logger.Warningf("event_push_queue: queue is full, event:%+v", e)
	}
	logger.Debugf("pushEventToQueue, RuleId = %v , RuleName = %v", e.RuleId, e.RuleName)
}

func (p *Processor) RecoverAlertCurEventFromDb() {
	p.pendings = NewAlertCurEventMap(nil)

	curEvents, err := models.AlertCurEventGetByRuleIdAndDsId(p.ctx, p.rule.Id, p.datasourceId)
	if err != nil {
		logger.Errorf("recover event from db for rule:%s failed, err:%s", p.Key(), err)
		p.fires = NewAlertCurEventMap(nil)
		p.preHisEvents = NewAlertCurEventMap(nil)
		return
	}

	fireMap := make(map[string]*models.AlertCurEvent)
	hisEvents := make(map[string]*models.AlertCurEvent)
	for _, event := range curEvents {
		event.DB2Mem()
		fireMap[event.Hash] = event
		hisEvents[event.Hash] = event
	}
	//logger.Debugf("RecoverAlertCurEventFromDb hisEvents:%+v, rule:%+v ", hisEvents, p.rule)
	p.fires = NewAlertCurEventMap(fireMap)
	p.preHisEvents = NewAlertCurEventMap(hisEvents)
}

func (p *Processor) fillTags(anomalyPoint common.AnomalyPoint) {
	// handle series tags
	tagsMap := make(map[string]string)
	for label, value := range anomalyPoint.Labels {
		tagsMap[string(label)] = string(value)
	}

	var e = &models.AlertCurEvent{
		TagsMap: tagsMap,
	}

	// handle rule tags
	for _, tag := range p.rule.AppendTagsJSON {
		arr := strings.SplitN(tag, "=", 2)

		var defs = []string{
			"{{$labels := .TagsMap}}",
			"{{$value := .TriggerValue}}",
		}
		tagValue := arr[1]
		text := strings.Join(append(defs, tagValue), "")
		t, err := template.New(fmt.Sprint(p.rule.Id)).Funcs(template.FuncMap(tplx.TemplateFuncMap)).Parse(text)
		if err != nil {
			tagValue = fmt.Sprintf("parse tag value failed, err:%s", err)
			tagsMap[arr[0]] = tagValue
			continue
		}

		var body bytes.Buffer
		err = t.Execute(&body, e)
		if err != nil {
			tagValue = fmt.Sprintf("parse tag value failed, err:%s", err)
			tagsMap[arr[0]] = tagValue
			continue
		}

		tagsMap[arr[0]] = body.String()
	}

	tagsMap["rulename"] = p.rule.Name
	p.tagsMap = tagsMap

	if anomalyPoint.LogSample != "" {
		tagsMap["log_sample"] = anomalyPoint.LogSample
	}

	// handle tagsArr
	p.tagsArr = labelMapToArr(tagsMap)
}

func (p *Processor) mayHandleIdent() {
	// handle ident
	if ident, has := p.tagsMap["ident"]; has {
		if target, exists := p.TargetCache.Get(ident); exists {
			p.target = target.Ident
			p.targetNote = target.Note
		} else {
			p.target = ident
			p.targetNote = ""
		}
	} else {
		p.target = ""
		p.targetNote = ""
	}
}

func (p *Processor) mayHandleGroup() {
	// handle bg
	bg := p.BusiGroupCache.GetByBusiGroupId(p.rule.GroupId)
	if bg != nil {
		p.groupName = bg.Name
	}
}

func (p *Processor) getAnomalyPointTags(e *models.AlertCurEvent) map[string]string {
	appendTag := make(map[string]string)
	for _, tag := range p.rule.AppendTagsJSON {
		arr := strings.SplitN(tag, "=", 2)
		appendTag[arr[0]] = arr[1]
	}
	appendTag["rulename"] = p.rule.Name

	anomalyPointTag := make(map[string]string)
	for k, v := range e.TagsMap {
		if _, has := appendTag[k]; has {
			continue
		}
		anomalyPointTag[k] = v
	}
	logger.Debugf("appendTag:%s, anomalyPointTag:%s", appendTag, anomalyPointTag)
	return anomalyPointTag
}

func labelMapToArr(m map[string]string) []string {
	numLabels := len(m)

	labelStrings := make([]string, 0, numLabels)
	for label, value := range m {
		labelStrings = append(labelStrings, fmt.Sprintf("%s=%s", label, value))
	}

	if numLabels > 1 {
		sort.Strings(labelStrings)
	}
	return labelStrings
}

func Hash(ruleId, datasourceId int64, vector common.AnomalyPoint) string {
	return str.MD5(fmt.Sprintf("%d_%s_%d_%d_%s", ruleId, vector.Labels.String(), datasourceId, vector.Severity, vector.Query))
}

func TagHash(vector common.AnomalyPoint) string {
	return str.MD5(vector.Labels.String())
}
