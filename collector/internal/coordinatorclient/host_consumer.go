package conn

import "go.uber.org/zap"

type HostConsumer struct {
	logger *zap.Logger
	url    string
}

func NewHostConsumer(logger *zap.Logger, url string) *HostConsumer {
	return &HostConsumer{
		logger: logger,
		url:    url,
	}
}

func (hc *HostConsumer) GetInstanceIp() (string, error) {
	return hc.url, nil
}

func (hc *HostConsumer) Close() {
}
