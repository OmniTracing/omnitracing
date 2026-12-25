package memsto

import (
	"fmt"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/pkg/errors"
	"github.com/toolkits/pkg/logger"
	"sync"
	"time"
)

type AlertMetricAliasCacheType struct {
	statTotal       int64
	statLastUpdated int64
	ctx             *ctx.Context
	stats           *Stats

	sync.RWMutex
	metricAliasMap map[int64]*models.AlertMetricAlias
}

func NewAlertMetricAliasCache(ctx *ctx.Context, stats *Stats) *AlertMetricAliasCacheType {
	mac := &AlertMetricAliasCacheType{
		statTotal:       -1,
		statLastUpdated: -1,
		ctx:             ctx,
		stats:           stats,
		metricAliasMap:  make(map[int64]*models.AlertMetricAlias),
	}

	mac.SyncMetricAlias()
	return mac
}

func (c *AlertMetricAliasCacheType) SyncMetricAlias() {
	err := c.syncMetricAlias()
	if err != nil {
		fmt.Println("failed to sync alert metric alias :", err)
	}
	go c.loopSyncMetricAlias()
}

func (c *AlertMetricAliasCacheType) syncMetricAlias() error {
	start := time.Now()

	stat, err := models.AlertMetricAliasStatistics(c.ctx)
	if err != nil {
		return errors.WithMessage(err, "failed to exec AlertMuteStatistics")
	}
	// 总数和最近更新事件没变，则跳过
	if !c.StatChanged(stat.Total, stat.LastUpdated) {
		// not changed
		return nil
	}

	lst, err := models.AlertMetricAliasGetAll(c.ctx)
	if err != nil {
		return errors.WithMessage(err, "failed to exec AlertMetricAliasGetAll")
	}
	m := make(map[int64]*models.AlertMetricAlias)
	for i := 0; i < len(lst); i++ {
		m[lst[i].Id] = lst[i]
	}

	c.Set(m, stat.Total, stat.LastUpdated)

	ms := time.Since(start).Milliseconds()
	logger.Infof("timer: sync alert metric alias done, cost: %dms, number: %d", ms, len(m))
	return nil
}

func (c *AlertMetricAliasCacheType) loopSyncMetricAlias() {
	duration := time.Duration(5) * time.Minute
	for {
		time.Sleep(duration)
		if err := c.syncMetricAlias(); err != nil {
			logger.Error("failed to sync metric alias:", err)
		}
	}
}

func (c *AlertMetricAliasCacheType) StatChanged(total, lastUpdated int64) bool {
	if c.statTotal == total && c.statLastUpdated == lastUpdated {
		return false
	}

	return true
}

func (c *AlertMetricAliasCacheType) Set(m map[int64]*models.AlertMetricAlias, total, lastUpdated int64) {
	c.Lock()
	c.metricAliasMap = m
	c.Unlock()

	// only one goroutine used, so no need lock
	c.statTotal = total
	c.statLastUpdated = lastUpdated
}

func (c *AlertMetricAliasCacheType) GetMetricAliasById(id int64) *models.AlertMetricAlias {
	c.RLock()
	defer c.RUnlock()
	if metricAlias, has := c.metricAliasMap[id]; has {
		return metricAlias
	}
	return nil
}

func (c *AlertMetricAliasCacheType) Size() int {
	return len(c.metricAliasMap)
}
