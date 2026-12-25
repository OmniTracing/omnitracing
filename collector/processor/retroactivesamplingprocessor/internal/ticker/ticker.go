// Copyright The OpenTelemetry Authors
// SPDX-License-Identifier: Apache-2.0
//
// 从 opentelemetry-collector-contrib 内联而来（Apache-2.0）：
//   upstream: github.com/open-telemetry/opentelemetry-collector-contrib/internal/coreinternal/timeutils
//   原因：该包位于 contrib 的 internal/ 下，Go 不允许外部模块引用。
//   内容与原实现逐行等价，仅改包名。

package internal

import "time"

// TTicker 抽象底层 time.Ticker，便于单测。
type TTicker interface {
	// Start 设置 ticker 频率并开始周期性调用 OnTick。
	Start(d time.Duration)
	// OnTick 在 ticker 触发时被调用。
	OnTick()
	// Stop 停止触发。
	Stop()
}

// PolicyTicker 实现 TTicker。
type PolicyTicker struct {
	Ticker     *time.Ticker
	OnTickFunc func()
	StopCh     chan struct{}
}

var _ TTicker = (*PolicyTicker)(nil)

func (pt *PolicyTicker) Start(d time.Duration) {
	pt.Ticker = time.NewTicker(d)
	pt.StopCh = make(chan struct{})
	go func() {
		for {
			select {
			case <-pt.Ticker.C:
				pt.OnTick()
			case <-pt.StopCh:
				return
			}
		}
	}()
}

func (pt *PolicyTicker) OnTick() {
	pt.OnTickFunc()
}

func (pt *PolicyTicker) Stop() {
	if pt.StopCh == nil {
		return
	}
	close(pt.StopCh)
	pt.Ticker.Stop()
}
