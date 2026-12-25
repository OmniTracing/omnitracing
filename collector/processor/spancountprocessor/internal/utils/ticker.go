package utils

import "time"

// TTicker interface allows easier testing of PolicyTicker related functionality
type TTicker interface {
	// Start sets the frequency of the PolicyTicker and starts the periodic calls to OnTick.
	Start(d time.Duration)
	// OnTick is called when the PolicyTicker fires.
	OnTick()
	// Stop firing the PolicyTicker.
	Stop()
}

// PolicyTicker Implements TTicker and abstracts underlying time ticker's functionality to make usage
// simpler.
type PolicyTicker struct {
	ticker     *time.Ticker
	onTickFunc func()
	stopCh     chan struct{}
}

// NewPolicyTicker constructs a PolicyTicker with the given tick callback.
func NewPolicyTicker(onTick func()) *PolicyTicker {
	return &PolicyTicker{onTickFunc: onTick}
}

// Ensure PolicyTicker implements TTicker interface
var _ TTicker = (*PolicyTicker)(nil)

func (pt *PolicyTicker) Start(d time.Duration) {
	pt.ticker = time.NewTicker(d)
	pt.stopCh = make(chan struct{})
	go func() {
		for {
			select {
			case <-pt.ticker.C:
				pt.OnTick()
			case <-pt.stopCh:
				return
			}
		}
	}()
}

func (pt *PolicyTicker) OnTick() {
	pt.onTickFunc()
}

func (pt *PolicyTicker) Stop() {
	if pt.stopCh == nil {
		return
	}
	close(pt.stopCh)
	pt.ticker.Stop()
}
