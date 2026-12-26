package config

import (
	"fmt"
	"os"
	"strconv"
	"strings"
	"time"

	"gopkg.in/yaml.v3"
)

// Config holds immutable runtime settings loaded at startup.
type Config struct {
	Server ServerConfig `yaml:"server"`
	LLM    LLMConfig    `yaml:"llm"`
	MCP    MCPConfig    `yaml:"mcp"`
	Skills SkillsConfig `yaml:"skills"`
	Redis  RedisConfig  `yaml:"redis"`
}

type ServerConfig struct {
	Addr                     string `yaml:"addr"`
	ReadHeaderTimeoutSeconds int    `yaml:"read_header_timeout_seconds"`
}

type LLMConfig struct {
	BaseURL     string   `yaml:"base_url"`
	APIKey      string   `yaml:"api_key"`
	Model       string   `yaml:"model"`
	MaxLLMCalls int      `yaml:"max_llm_calls"`
	Temperature *float32 `yaml:"temperature"`
}

type MCPConfig struct {
	Endpoint             string `yaml:"endpoint"`
	APIKey               string `yaml:"api_key"`
	TimeoutSeconds       int    `yaml:"timeout_seconds"`
	DisableStandaloneSSE bool   `yaml:"disable_standalone_sse"`
}

type SkillsConfig struct {
	ExternalDir string `yaml:"external_dir"`
}

type RedisConfig struct {
	Address         string `yaml:"address"`
	Password        string `yaml:"password"`
	DB              int    `yaml:"db"`
	SessionTTLHours int    `yaml:"session_ttl_hours"`
	KeyPrefix       string `yaml:"key_prefix"`
}

// Default returns defaults aligned with OmniTracing Kubernetes deployment.
func Default() Config {
	temp := float32(0.2)
	return Config{
		Server: ServerConfig{
			Addr:                     ":8090",
			ReadHeaderTimeoutSeconds: 10,
		},
		LLM: LLMConfig{
			BaseURL:     "https://api.deepseek.com/v1",
			Model:       "deepseek-chat",
			MaxLLMCalls: 12,
			Temperature: &temp,
		},
		MCP: MCPConfig{
			Endpoint:             "http://data-api-server:8080/mcp",
			TimeoutSeconds:       30,
			DisableStandaloneSSE: true,
		},
		Redis: RedisConfig{
			DB:              0,
			SessionTTLHours: 24,
			KeyPrefix:       "davis:adk:session:",
		},
	}
}

// Load reads an optional YAML file and overlays environment variables.
func Load(path string) (Config, error) {
	cfg := Default()
	if err := mergeYAMLFile(&cfg, path); err != nil {
		return cfg, err
	}
	applyServerAndLLMEnv(&cfg)
	applyRuntimeEnv(&cfg)
	normalize(&cfg)
	return cfg, nil
}

// HasLLMKey reports whether an LLM API key is configured.
func HasLLMKey(cfg Config) bool {
	return strings.TrimSpace(cfg.LLM.APIKey) != ""
}

// MCPTimeout returns the configured per-call MCP HTTP timeout.
func MCPTimeout(cfg MCPConfig) time.Duration {
	if cfg.TimeoutSeconds <= 0 {
		return 30 * time.Second
	}
	return time.Duration(cfg.TimeoutSeconds) * time.Second
}

func mergeYAMLFile(cfg *Config, path string) error {
	clean := strings.TrimSpace(path)
	if clean == "" {
		return nil
	}
	raw, err := os.ReadFile(clean)
	if err != nil {
		if os.IsNotExist(err) {
			return nil
		}
		return fmt.Errorf("read config %q: %w", clean, err)
	}
	if err := yaml.Unmarshal(raw, cfg); err != nil {
		return fmt.Errorf("parse config %q: %w", clean, err)
	}
	return nil
}

func applyServerAndLLMEnv(c *Config) {
	setIfEnv(&c.Server.Addr, "DAVIS_HTTP_ADDR", "SERVER_ADDR")
	setIfEnv(&c.LLM.BaseURL, "DAVIS_LLM_BASE_URL", "DEEPSEEK_BASE_URL", "OPENAI_BASE_URL")
	setIfEnv(&c.LLM.APIKey, "DEEPSEEK_API_KEY", "DAVIS_LLM_API_KEY", "OPENAI_API_KEY")
	setIfEnv(&c.LLM.Model, "DAVIS_LLM_MODEL", "DEEPSEEK_MODEL")
	setPositiveIntEnv(&c.LLM.MaxLLMCalls, "DAVIS_MAX_LLM_CALLS")
}

func applyRuntimeEnv(c *Config) {
	setIfEnv(&c.MCP.Endpoint, "DAVIS_MCP_ENDPOINT", "MCP_ENDPOINT")
	setIfEnv(&c.MCP.APIKey, "DAVIS_MCP_API_KEY", "MCP_API_KEY")
	setPositiveIntEnv(&c.MCP.TimeoutSeconds, "DAVIS_MCP_TIMEOUT_SECONDS")
	setIfEnv(&c.Skills.ExternalDir, "DAVIS_SKILLS_DIR")
	setIfEnv(&c.Redis.Address, "DAVIS_REDIS_ADDRESS", "REDIS_ADDRESS")
	setIfEnv(&c.Redis.Password, "DAVIS_REDIS_PASSWORD", "REDIS_PASSWORD")
	setNonNegativeIntEnv(&c.Redis.DB, "DAVIS_REDIS_DB")
	setPositiveIntEnv(&c.Redis.SessionTTLHours, "DAVIS_SESSION_TTL_HOURS")
}

func normalize(c *Config) {
	defaultString(&c.Server.Addr, ":8090")
	defaultPositive(&c.Server.ReadHeaderTimeoutSeconds, 10)
	c.LLM.BaseURL = strings.TrimRight(strings.TrimSpace(c.LLM.BaseURL), "/")
	defaultString(&c.LLM.BaseURL, "https://api.deepseek.com/v1")
	c.LLM.APIKey = strings.TrimSpace(c.LLM.APIKey)
	defaultString(&c.LLM.Model, "deepseek-chat")
	defaultPositive(&c.LLM.MaxLLMCalls, 12)
	defaultPositive(&c.MCP.TimeoutSeconds, 30)
	defaultPositive(&c.Redis.SessionTTLHours, 24)
	defaultString(&c.Redis.KeyPrefix, "davis:adk:session:")
}

func setIfEnv(dst *string, keys ...string) {
	for _, k := range keys {
		if v := strings.TrimSpace(os.Getenv(k)); v != "" {
			*dst = v
			return
		}
	}
}

func setPositiveIntEnv(dst *int, key string) {
	if n, ok := parseIntEnv(key); ok && n > 0 {
		*dst = n
	}
}

func setNonNegativeIntEnv(dst *int, key string) {
	if n, ok := parseIntEnv(key); ok && n >= 0 {
		*dst = n
	}
}

func parseIntEnv(key string) (int, bool) {
	raw := strings.TrimSpace(os.Getenv(key))
	if raw == "" {
		return 0, false
	}
	n, err := strconv.Atoi(raw)
	if err != nil {
		return 0, false
	}
	return n, true
}

func defaultString(dst *string, fallback string) {
	*dst = strings.TrimSpace(*dst)
	if *dst == "" {
		*dst = fallback
	}
}

func defaultPositive(dst *int, fallback int) {
	if *dst <= 0 {
		*dst = fallback
	}
}
