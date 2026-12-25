package spancountprocessor

import (
	"fmt"
)

type Config struct {
	// If the number of spans of a Trace exceeds the threshold, the subsequent span data of that trace will be discarded
	CountThreshold int `mapstructure:"count_threshold"`

	CountCacheSize int `mapstructure:"count_cache_size"`
	// unit:second
	CountCacheExpireTime int `mapstructure:"count_cache_expire_time"`

	BlackCacheSize int `mapstructure:"black_cache_size"`
}

func (cfg *Config) Validate() error {
	if cfg.CountThreshold <= 0 {
		return fmt.Errorf("count_threshold must be greater 0")
	}
	return nil
}

func formatConfig(cfg *Config) string {
	return fmt.Sprintf("count_threshold: %d, count_cache_size:%d, count_cache_expire_time:%d, black_cache_size:%d",
		cfg.CountThreshold, cfg.CountCacheSize, cfg.CountCacheExpireTime, cfg.BlackCacheSize)
}
