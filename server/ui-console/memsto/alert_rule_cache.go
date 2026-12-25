package memsto

import (
	"fmt"
	"github.com/ccfos/nightingale/v6/pkg/util"
	"sync"
	"time"

	"github.com/ccfos/nightingale/v6/dumper"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"

	"github.com/pkg/errors"
	"github.com/toolkits/pkg/logger"
)

type AlertRuleCacheType struct {
	statTotal             int64
	statLastUpdated       int64
	ctx                   *ctx.Context
	stats                 *Stats
	metricIds             []int64
	metricStatLastUpdated int64

	sync.RWMutex
	rules map[int64]*models.AlertRule // key: rule id
}

func NewAlertRuleCache(ctx *ctx.Context, stats *Stats) *AlertRuleCacheType {
	arc := &AlertRuleCacheType{
		statTotal:             -1,
		statLastUpdated:       -1,
		ctx:                   ctx,
		stats:                 stats,
		rules:                 make(map[int64]*models.AlertRule),
		metricIds:             make([]int64, 0),
		metricStatLastUpdated: -1,
	}
	arc.SyncAlertRules()
	return arc
}

func (arc *AlertRuleCacheType) Reset() {
	arc.Lock()
	defer arc.Unlock()

	arc.statTotal = -1
	arc.statLastUpdated = -1
	arc.rules = make(map[int64]*models.AlertRule)
}

func (arc *AlertRuleCacheType) StatChanged(total, lastUpdated int64) bool {
	if arc.statTotal == total && arc.statLastUpdated == lastUpdated {
		return false
	}

	return true
}

func (arc *AlertRuleCacheType) MetricStatChanged(total, lastUpdated int64) bool {
	if len(arc.metricIds) == int(total) && arc.metricStatLastUpdated == lastUpdated {
		return false
	}

	return true
}

func (arc *AlertRuleCacheType) Set(m map[int64]*models.AlertRule, total, lastUpdated int64) {
	arc.Lock()
	arc.rules = m
	arc.Unlock()

	// only one goroutine used, so no need lock
	arc.statTotal = total
	arc.statLastUpdated = lastUpdated
}

func (arc *AlertRuleCacheType) SetMetricStat(ids []int64, lastUpdated int64) {
	arc.metricIds = ids
	arc.metricStatLastUpdated = lastUpdated
}

func (arc *AlertRuleCacheType) Get(ruleId int64) *models.AlertRule {
	arc.RLock()
	defer arc.RUnlock()
	return arc.rules[ruleId]
}

func (arc *AlertRuleCacheType) GetRuleIds() []int64 {
	arc.RLock()
	defer arc.RUnlock()

	count := len(arc.rules)
	list := make([]int64, 0, count)
	for ruleId := range arc.rules {
		list = append(list, ruleId)
	}

	return list
}

func (arc *AlertRuleCacheType) SyncAlertRules() {
	err := arc.syncAlertRules()
	if err != nil {
		fmt.Println("failed to sync alert rules:", err)
		exit(1)
	}

	go arc.loopSyncAlertRules()
}

func (arc *AlertRuleCacheType) loopSyncAlertRules() {
	duration := time.Duration(9000) * time.Millisecond
	for {
		time.Sleep(duration)
		if err := arc.syncAlertRules(); err != nil {
			logger.Warning("failed to sync alert rules:", err)
		}
	}
}

func (arc *AlertRuleCacheType) syncAlertRules() error {
	start := time.Now()
	stat, err := models.AlertRuleStatistics(arc.ctx)
	if err != nil {
		dumper.PutSyncRecord("alert_rules", start.Unix(), -1, -1, "failed to query statistics: "+err.Error())
		logger.Error("failed to sync alert rules", err)
		return errors.WithMessage(err, "failed to exec AlertRuleStatistics")
	}
	metricStat, err := models.MetricRegistryStatistics(arc.ctx, arc.metricIds)
	if err != nil {
		dumper.PutSyncRecord("alert_rules", start.Unix(), -1, -1, "failed to query metric statistics: "+err.Error())
		logger.Error("failed to sync metric stats", err)
		return errors.WithMessage(err, "failed to exec AlertRuleStatistics")
	}
	// TODO 告警规则同步失败，可能存在告警标题不变，加个todo快速定位下
	if !arc.StatChanged(stat.Total, stat.LastUpdated) && !arc.MetricStatChanged(metricStat.Total, metricStat.LastUpdated) {
		arc.stats.GaugeCronDuration.WithLabelValues("sync_alert_rules").Set(0)
		arc.stats.GaugeSyncNumber.WithLabelValues("sync_alert_rules").Set(0)
		dumper.PutSyncRecord("alert_rules", start.Unix(), -1, -1, "not changed")
		return nil
	}
	lst, err := models.AlertRuleGetsAll(arc.ctx)
	if err != nil {
		dumper.PutSyncRecord("alert_rules", start.Unix(), -1, -1, "failed to query records: "+err.Error())
		logger.Error("failed to sync alert rules", err)
		return errors.WithMessage(err, "failed to exec AlertRuleGetsByCluster")
	}

	m := make(map[int64]*models.AlertRule)

	metricIdsMap := make(map[int64]any)
	for i := 0; i < len(lst); i++ {
		m[lst[i].Id] = lst[i]
		// 记录下使用到的指标组id
		for _, mid := range lst[i].GetRelateMetricIds() {
			metricIdsMap[mid] = nil
		}
	}

	arc.Set(m, stat.Total, stat.LastUpdated)
	arc.SetMetricStat(util.MapKeys(metricIdsMap), metricStat.LastUpdated)

	ms := time.Since(start).Milliseconds()
	arc.stats.GaugeCronDuration.WithLabelValues("sync_alert_rules").Set(float64(ms))
	arc.stats.GaugeSyncNumber.WithLabelValues("sync_alert_rules").Set(float64(len(m)))
	logger.Infof("timer: sync rules done, cost: %dms, number: %d", ms, len(m))
	dumper.PutSyncRecord("alert_rules", start.Unix(), ms, len(m), "success")

	return nil
}
