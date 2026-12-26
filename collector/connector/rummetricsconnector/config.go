package rummetricsconnector

import "time"

// Config defines configuration for the rummetrics Logs-to-Metrics connector.
type Config struct {
	// FlushInterval controls how frequently cumulative frontend RUM metrics are emitted.
	FlushInterval time.Duration `mapstructure:"flush_interval"`
}

func createDefaultConfig() *Config {
	return &Config{
		FlushInterval: 5 * time.Second,
	}
}
