package agent_collector

import (
	"encoding/json"
	"fmt"
	"strings"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

// timeNow 用于测试的时间函数，可以被替换
var timeNow = time.Now

func TestProbabilitySamplingPolicy_Validate(t *testing.T) {
	tests := []struct {
		name    string
		policy  *ProbabilitySamplingPolicy
		wantErr bool
	}{
		{
			name: "valid policy",
			policy: &ProbabilitySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "test-policy",
					Type: SamplingPolicyTypeProbability,
				},
				Probabilistic: struct {
					SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
				}{
					SamplingPercentage: 0.5,
				},
			},
			wantErr: false,
		},
		{
			name: "valid policy with empty time range",
			policy: &ProbabilitySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "test-policy",
					Type: SamplingPolicyTypeProbability,
				},
				Probabilistic: struct {
					SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
				}{
					SamplingPercentage: 0.5,
				},
			},
			wantErr: false,
		},
		{
			name: "invalid sampling rate too high",
			policy: &ProbabilitySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "test-policy",
					Type: SamplingPolicyTypeProbability,
				},
				Probabilistic: struct {
					SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
				}{
					SamplingPercentage: 1.5,
				},
			},
			wantErr: true,
		},
		{
			name: "invalid sampling rate negative",
			policy: &ProbabilitySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "test-policy",
					Type: SamplingPolicyTypeProbability,
				},
				Probabilistic: struct {
					SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
				}{
					SamplingPercentage: -0.1,
				},
			},
			wantErr: true,
		},
		{
			name: "missing name",
			policy: &ProbabilitySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "",
					Type: SamplingPolicyTypeProbability,
				},
				Probabilistic: struct {
					SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
				}{
					SamplingPercentage: 0.5,
				},
			},
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := tt.policy.Validate("default")
			if (err != nil) != tt.wantErr {
				t.Errorf("ProbabilitySamplingPolicy.Validate() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestLatencySamplingPolicy_Validate(t *testing.T) {
	tests := []struct {
		name    string
		policy  *LatencySamplingPolicy
		wantErr bool
	}{
		{
			name: "valid policy",
			policy: &LatencySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "latency-policy",
					Type: SamplingPolicyTypeLatency,
				},
				Latency: struct {
					ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
				}{ThresholdMs: 1000},
			},
			wantErr: false,
		},
		{
			name: "invalid threshold",
			policy: &LatencySamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "latency-policy",
					Type: SamplingPolicyTypeLatency,
				},
				Latency: struct {
					ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
				}{ThresholdMs: 0},
			},
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := tt.policy.Validate("default")
			if (err != nil) != tt.wantErr {
				t.Errorf("LatencySamplingPolicy.Validate() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestStringMatchSamplingPolicy_Validate(t *testing.T) {
	tests := []struct {
		name    string
		policy  *StringAttributeSamplingPolicy
		wantErr bool
	}{
		{
			name: "valid policy",
			policy: &StringAttributeSamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "string-match-policy",
					Type: SamplingPolicyTypeStringAttribute,
				},
				StringAttribute: struct {
					Key                  string   `yaml:"key" json:"key"`
					Values               []string `yaml:"values" json:"values"`
					EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
				}{
					Key:    "http.url",
					Values: []string{"/api/.*"},
				},
			},
			wantErr: false,
		},
		{
			name: "missing attribute name",
			policy: &StringAttributeSamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "string-match-policy",
					Type: SamplingPolicyTypeStringAttribute,
				},
				StringAttribute: struct {
					Key                  string   `yaml:"key" json:"key"`
					Values               []string `yaml:"values" json:"values"`
					EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
				}{
					Key:    "",
					Values: []string{"/api/.*"},
				},
			},
			wantErr: true,
		},
		{
			name: "missing match pattern",
			policy: &StringAttributeSamplingPolicy{
				BaseSamplingPolicy: BaseSamplingPolicy{
					Name: "string-match-policy",
					Type: SamplingPolicyTypeStringAttribute,
				},
				StringAttribute: struct {
					Key                  string   `yaml:"key" json:"key"`
					Values               []string `yaml:"values" json:"values"`
					EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
				}{
					Key:    "http.url",
					Values: []string{},
				},
			},
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := tt.policy.Validate("default")
			if (err != nil) != tt.wantErr {
				t.Errorf("StringAttributeSamplingPolicy.Validate() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestPoliciesToYAMLArray(t *testing.T) {
	tests := []struct {
		name     string
		policies []SamplingPolicy
		wantErr  bool
	}{
		{
			name: "multiple policies",
			policies: []SamplingPolicy{
				&ProbabilitySamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name:        "prob-policy",
						Type:        SamplingPolicyTypeProbability,
						Description: "概率采样策略",
					},
					Probabilistic: struct {
						SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
					}{
						SamplingPercentage: 0.5,
					}},
				&LatencySamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name:        "latency-policy",
						Type:        SamplingPolicyTypeLatency,
						Description: "耗时采样策略",
					},
					Latency: struct {
						ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
					}{ThresholdMs: 1000},
				},
				&StringAttributeSamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name:        "string-policy",
						Type:        SamplingPolicyTypeStringAttribute,
						Description: "字符串匹配策略",
					},
					StringAttribute: struct {
						Key                  string   `yaml:"key" json:"key"`
						Values               []string `yaml:"values" json:"values"`
						EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
					}{
						Key:    "http.url",
						Values: []string{"/api/.*"},
					},
				},
			},
			wantErr: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			yamlStr, err := PoliciesToYAMLArray(tt.policies)
			if (err != nil) != tt.wantErr {
				t.Errorf("PoliciesToYAMLArray() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			fmt.Print(yamlStr)

			if err == nil {
				// 验证返回的YAML字符串不为空
				if yamlStr == "" {
					t.Errorf("PoliciesToYAMLArray() returned empty string")
					return
				}

				// 验证格式是 policies: 开头的 YAML 格式
				if len(tt.policies) == 0 {
					if yamlStr != "policies: []" {
						t.Errorf("PoliciesToYAMLArray() for empty policies should return \"policies: []\", got: %s", yamlStr)
					}
				} else {
					if !strings.HasPrefix(yamlStr, "policies:\n") {
						t.Errorf("PoliciesToYAMLArray() result should start with 'policies:\\n', got: %s", yamlStr[:min(20, len(yamlStr))])
					}
				}

				// 验证每个策略的YAML格式
				for _, policy := range tt.policies {
					// 检查是否包含策略的基本信息
					if !strings.Contains(yamlStr, policy.GetName()) {
						t.Errorf("PoliciesToYAMLArray() result should contain policy name: %s", policy.GetName())
					}
					if !strings.Contains(yamlStr, string(policy.GetType())) {
						t.Errorf("PoliciesToYAMLArray() result should contain policy type: %s", policy.GetType())
					}
				}
			}
		})
	}
}

func TestPoliciesToJSONArray(t *testing.T) {
	tests := []struct {
		name     string
		policies []SamplingPolicy
		wantErr  bool
	}{
		{
			name:     "empty policies",
			policies: []SamplingPolicy{},
			wantErr:  false,
		},
		{
			name: "single probability policy",
			policies: []SamplingPolicy{
				&ProbabilitySamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name: "test-probability",
						Type: SamplingPolicyTypeProbability,
					},
					Probabilistic: struct {
						SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
					}{
						SamplingPercentage: 0.5,
					}},
			},
			wantErr: false,
		},
		{
			name: "multiple policies",
			policies: []SamplingPolicy{
				&ProbabilitySamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name: "test-probability",
						Type: SamplingPolicyTypeProbability,
					},
					Probabilistic: struct {
						SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
					}{
						SamplingPercentage: 0.5,
					},
				},
				&LatencySamplingPolicy{
					BaseSamplingPolicy: BaseSamplingPolicy{
						Name: "test-latency",
						Type: SamplingPolicyTypeLatency,
					},
					Latency: struct {
						ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
					}{ThresholdMs: 1000},
				},
			},
			wantErr: false,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			jsonStr, err := PoliciesToJSONArray(tt.policies)
			if (err != nil) != tt.wantErr {
				t.Errorf("PoliciesToJSONArray() error = %v, wantErr %v", err, tt.wantErr)
				return
			}

			if !tt.wantErr && jsonStr == "" {
				t.Error("PoliciesToJSONArray() returned empty string for valid policies")
			}

			// 验证JSON格式是否正确
			if !tt.wantErr && jsonStr != "[]" {
				if !strings.HasPrefix(jsonStr, "[") || !strings.HasSuffix(jsonStr, "]") {
					t.Errorf("PoliciesToJSONArray() returned invalid JSON format: %s", jsonStr)
				}
			}
		})
	}
}

func TestJSONToPolicies(t *testing.T) {
	tests := []struct {
		name    string
		jsonStr string
		wantErr bool
	}{
		{
			name: "multiple policies",
			jsonStr: `[
				  {
					"name": "test-probability",
					"type": "probabilistic",
					"scope": "default",
					"probabilistic": {
					  "sampling_percentage": 0.5
					},
					"start_date": 1672531200,
					"end_date": 1673136000,
					"target_id": "target-123"
				  },
				  {
					"name": "test-latency",
					"type": "latency",
					"scope": "default",
					"threshold_ms": 1000,
					"probabilistic": {
					  "sampling_percentage": 0.5
                  	},
					"start_date": 1672531200,
					"end_date": 1673136000,
					"target_id": "target-123"
                  }
				]`,
			wantErr: false,
		},
		{
			name:    "invalid JSON",
			jsonStr: "invalid json",
			wantErr: true,
		},
		{
			name:    "missing type field",
			jsonStr: `[{"name": "test"}]`,
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			policies, err := JSONToPolicies(tt.jsonStr)
			if (err != nil) != tt.wantErr {
				t.Errorf("JSONToPolicies() error = %v, wantErr %v", err, tt.wantErr)
				return
			}

			if !tt.wantErr {
				// 验证返回的策略数量是否正确
				expectedCount := 0
				if tt.jsonStr != "[]" {
					expectedCount = strings.Count(tt.jsonStr, "\"type\"")
				}
				if len(policies) != expectedCount {
					t.Errorf("JSONToPolicies() returned %d policies, expected %d", len(policies), expectedCount)
				}

				// 验证往返序列化的一致性
				if len(policies) > 0 {
					jsonStr, err := PoliciesToJSONArray(policies)
					if err != nil {
						t.Errorf("PoliciesToJSONArray() after JSONToPolicies failed: %v", err)
					}

					// 重新解析验证一致性
					policies2, err := JSONToPolicies(jsonStr)
					if err != nil {
						t.Errorf("JSONToPolicies() after PoliciesToJSONArray failed: %v", err)
					}

					if len(policies2) != len(policies) {
						t.Errorf("Round-trip serialization failed: expected %d policies, got %d", len(policies), len(policies2))
					}
				}
			}
		})
	}
}

func TestPoliciesToJSONArrayAndBack(t *testing.T) {
	// 创建测试策略
	originalPolicies := []SamplingPolicy{
		&ProbabilitySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name:        "test-probability",
				Type:        SamplingPolicyTypeProbability,
				Description: "Test probability policy",
			},
			Probabilistic: struct {
				SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
			}{
				SamplingPercentage: 0.5,
			}},
		&LatencySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name:        "test-latency",
				Type:        SamplingPolicyTypeLatency,
				Description: "Test latency policy",
			},
			Latency: struct {
				ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
			}{ThresholdMs: 500},
		},
	}

	// 序列化为JSON
	jsonStr, err := PoliciesToJSONArray(originalPolicies)
	if err != nil {
		t.Fatalf("PoliciesToJSONArray failed: %v", err)
	}

	// 反序列化回策略
	parsedPolicies, err := JSONToPolicies(jsonStr)
	if err != nil {
		t.Fatalf("JSONToPolicies failed: %v", err)
	}

	// 验证策略数量
	if len(parsedPolicies) != len(originalPolicies) {
		t.Errorf("Expected %d policies, got %d", len(originalPolicies), len(parsedPolicies))
	}

	// 验证策略内容
	for i, policy := range parsedPolicies {
		if policy.GetName() != originalPolicies[i].GetName() {
			t.Errorf("Policy %d name mismatch: expected %s, got %s", i, originalPolicies[i].GetName(), policy.GetName())
		}
		if policy.GetType() != originalPolicies[i].GetType() {
			t.Errorf("Policy %d type mismatch: expected %s, got %s", i, originalPolicies[i].GetType(), policy.GetType())
		}
	}

	t.Logf("Successfully tested round-trip serialization with %d policies", len(originalPolicies))
}

// ---- AndSamplingPolicy 测试 ----

// newValidAndPolicy 构造一个合法的 AndSamplingPolicy（子策略已解析到 SubPolicies）
func newValidAndPolicy() *AndSamplingPolicy {
	p := &AndSamplingPolicy{}
	p.Name = "and-policy-1"
	p.Type = SamplingPolicyAnd
	// 直接写入已解析的子策略
	p.And.SubPolicies = []SamplingPolicy{
		&LatencySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "sub-latency",
				Type: SamplingPolicyTypeLatency,
			},
			Latency: struct {
				ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
			}{ThresholdMs: 500},
		},
		&StringAttributeSamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "sub-string",
				Type: SamplingPolicyTypeStringAttribute,
			},
			StringAttribute: struct {
				Key                  string   `yaml:"key" json:"key"`
				Values               []string `yaml:"values" json:"values"`
				EnabledRegexMatching bool     `yaml:"enabled_regex_matching" json:"enabled_regex_matching"`
			}{Key: "http.url", Values: []string{"/api/.*"}},
		},
	}
	return p
}

func TestAndSamplingPolicy_GenDescription(t *testing.T) {
	tests := []struct {
		name     string
		policy   *AndSamplingPolicy
		wantSubs []string // 描述中应包含的关键字
	}{
		{
			name:     "无子策略",
			policy:   &AndSamplingPolicy{},
			wantSubs: []string{"AND 组合策略（无子策略）"},
		},
		{
			name:   "有子策略",
			policy: newValidAndPolicy(),
			wantSubs: []string{
				"AND 组合策略，同时满足",
				"500",      // 来自 latency 子策略描述
				"http.url", // 来自 string_attribute 子策略描述
			},
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			desc := tt.policy.GenDescription()
			for _, sub := range tt.wantSubs {
				if !strings.Contains(desc, sub) {
					t.Errorf("GenDescription() = %q, 期望包含 %q", desc, sub)
				}
			}
		})
	}
}

func TestAndSamplingPolicy_Validate(t *testing.T) {
	tests := []struct {
		name    string
		policy  *AndSamplingPolicy
		wantErr bool
	}{
		{
			name:    "合法策略",
			policy:  newValidAndPolicy(),
			wantErr: false,
		},
		{
			name: "缺少 name",
			policy: func() *AndSamplingPolicy {
				p := newValidAndPolicy()
				p.Name = ""
				return p
			}(),
			wantErr: true,
		},
		{
			name: "子策略为空",
			policy: func() *AndSamplingPolicy {
				p := newValidAndPolicy()
				p.And.SubPolicies = nil
				return p
			}(),
			wantErr: true,
		},
		{
			name: "子策略本身不合法（latency threshold=0）",
			policy: func() *AndSamplingPolicy {
				p := newValidAndPolicy()
				p.And.SubPolicies = []SamplingPolicy{
					&LatencySamplingPolicy{
						BaseSamplingPolicy: BaseSamplingPolicy{
							Name: "bad-latency",
							Type: SamplingPolicyTypeLatency,
						},
						Latency: struct {
							ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
						}{ThresholdMs: 0},
					},
				}
				return p
			}(),
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := tt.policy.Validate("default")
			if (err != nil) != tt.wantErr {
				t.Errorf("Validate() error = %v, wantErr %v", err, tt.wantErr)
			}
		})
	}
}

func TestAndSamplingPolicy_FromJSON(t *testing.T) {
	tests := []struct {
		name         string
		jsonStr      string
		wantErr      bool
		wantSubCount int
	}{
		{
			name: "正常解析两个子策略",
			jsonStr: `{
				"name": "and-policy-1",
				"type": "and",
				"scope": "default",
				"namespace": "test-ns",
				"and": {
					"and_sub_policy": [
						{
							"name": "sub-latency",
							"type": "latency",
							"scope": "default",
							"namespace": "test-ns",
							"latency": {"threshold_ms": 500}
						},
						{
							"name": "sub-string",
							"type": "string_attribute",
							"scope": "default",
							"namespace": "test-ns",
							"string_attribute": {"key": "http.url", "values": ["/api/.*"]}
						}
					]
				}
			}`,
			wantErr:      false,
			wantSubCount: 2,
		},
		{
			name: "子策略为空数组",
			jsonStr: `{
				"name": "and-policy-empty",
				"type": "and",
				"scope": "default",
				"namespace": "test-ns",
				"and": {"and_sub_policy": []}
			}`,
			wantErr:      false,
			wantSubCount: 0,
		},
		{
			name:    "非法 JSON",
			jsonStr: `{invalid}`,
			wantErr: true,
		},
		{
			name: "子策略类型未知",
			jsonStr: `{
				"name": "and-policy-bad",
				"type": "and",
				"scope": "default",
				"namespace": "test-ns",
				"and": {
					"and_sub_policy": [
						{"name": "x", "type": "unknown_type"}
					]
				}
			}`,
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			p := &AndSamplingPolicy{}
			err := p.FromJSON(tt.jsonStr)
			if (err != nil) != tt.wantErr {
				t.Errorf("FromJSON() error = %v, wantErr %v", err, tt.wantErr)
				return
			}
			if !tt.wantErr && len(p.And.SubPolicies) != tt.wantSubCount {
				t.Errorf("FromJSON() 子策略数量 = %d, 期望 %d", len(p.And.SubPolicies), tt.wantSubCount)
			}
		})
	}
}

func TestAndSamplingPolicy_ToYAML_FromYAML(t *testing.T) {
	original := &AndSamplingPolicy{}
	// ToYAML/FromYAML 只序列化 AndSubPolicyRaw，先通过 FromJSON 填充 RawMessage
	jsonStr := `{
		"name": "and-yaml-policy",
		"type": "and",
		"scope": "default",
		"namespace": "test-ns",
		"and": {
			"and_sub_policy": [
				{
					"name": "sub-latency",
					"type": "latency",
					"scope": "default",
					"namespace": "test-ns",
					"latency": {"threshold_ms": 300}
				},
				{
					"name": "sub-string",
					"type": "string_attribute",
					"scope": "default",
					"namespace": "test-ns",
					"string_attribute": {"key": "key2", "values": ["value1", "value2"]}
				}
			]
		}
	}`
	if err := original.FromJSON(jsonStr); err != nil {
		t.Fatalf("FromJSON() 准备阶段失败: %v", err)
	}

	// ToYAML
	yamlStr, err := original.ToYAML()
	if err != nil {
		t.Fatalf("ToYAML() error = %v", err)
	}
	if yamlStr == "" {
		t.Fatal("ToYAML() 返回空字符串")
	}
	if !strings.Contains(yamlStr, "and-yaml-policy") {
		t.Errorf("ToYAML() 结果不包含策略名称: %s", yamlStr)
	}
	t.Logf("ToYAML 结果:\n%s", yamlStr)

	// 将 and 策略转回 JSON，验证子策略信息完整保留
	jsonBytes, err := json.Marshal(original)
	if err != nil {
		t.Fatalf("json.Marshal() error = %v", err)
	}
	jsonOut := string(jsonBytes)
	t.Logf("ToJSON 结果:\n%s", jsonOut)

	// 验证 JSON 中包含关键字段
	if !strings.Contains(jsonOut, "and-yaml-policy") {
		t.Errorf("ToJSON 结果不包含策略名称: %s", jsonOut)
	}
	if !strings.Contains(jsonOut, "sub-latency") {
		t.Errorf("ToJSON 结果不包含子策略名称 sub-latency: %s", jsonOut)
	}
	if !strings.Contains(jsonOut, "300") {
		t.Errorf("ToJSON 结果不包含子策略 threshold_ms=300: %s", jsonOut)
	}

	// 再次通过 FromJSON 解析，验证往返一致性
	roundTrip := &AndSamplingPolicy{}
	if err := roundTrip.FromJSON(jsonOut); err != nil {
		t.Fatalf("往返 FromJSON() error = %v", err)
	}
	if roundTrip.Name != original.Name {
		t.Errorf("往返 Name = %q, 期望 %q", roundTrip.Name, original.Name)
	}
	if len(roundTrip.And.SubPolicies) != 2 {
		t.Errorf("往返子策略数量 = %d, 期望 2", len(roundTrip.And.SubPolicies))
	}
	t.Logf("ToYAML -> ToJSON -> FromJSON 往返验证通过，子策略数量: %d", len(roundTrip.And.SubPolicies))
}

func TestAndSamplingPolicy_JSONRoundTrip(t *testing.T) {
	// 通过 JSONToPolicies 解析包含 and 策略的 JSON 数组，验证递归解析和往返一致性
	jsonArr := `[
		{
			"name": "and-policy-1",
			"type": "and",
			"scope": "default",
			"namespace": "test-ns",
			"and": {
				"and_sub_policy": [
					{
						"name": "sub-latency",
						"type": "latency",
						"scope": "default",
						"namespace": "test-ns",
						"latency": {"threshold_ms": 500}
					},
					{
						"name": "sub-string",
						"type": "string_attribute",
						"scope": "default",
						"namespace": "test-ns",
						"string_attribute": {"key": "key2", "values": ["value1", "value2"]}
					}
				]
			}
		}
	]`

	policies, err := JSONToPolicies(jsonArr)
	if err != nil {
		t.Fatalf("JSONToPolicies() error = %v", err)
	}
	if len(policies) != 1 {
		t.Fatalf("期望 1 个策略，实际 %d 个", len(policies))
	}

	andPolicy, ok := policies[0].(*AndSamplingPolicy)
	if !ok {
		t.Fatalf("期望 *AndSamplingPolicy，实际 %T", policies[0])
	}
	if len(andPolicy.And.SubPolicies) != 2 {
		t.Errorf("子策略数量 = %d，期望 2", len(andPolicy.And.SubPolicies))
	}
	if andPolicy.And.SubPolicies[0].GetType() != SamplingPolicyTypeLatency {
		t.Errorf("子策略[0] 类型 = %s，期望 latency", andPolicy.And.SubPolicies[0].GetType())
	}
	if andPolicy.And.SubPolicies[1].GetType() != SamplingPolicyTypeStringAttribute {
		t.Errorf("子策略[1] 类型 = %s，期望 string_attribute", andPolicy.And.SubPolicies[1].GetType())
	}

	// 再序列化回 JSON，验证往返
	jsonOut, err := PoliciesToJSONArray(policies)
	if err != nil {
		t.Fatalf("PoliciesToJSONArray() error = %v", err)
	}
	policies2, err := JSONToPolicies(jsonOut)
	if err != nil {
		t.Fatalf("二次 JSONToPolicies() error = %v", err)
	}
	if len(policies2) != 1 {
		t.Errorf("往返后策略数量 = %d，期望 1", len(policies2))
	}
	andPolicy2, ok := policies2[0].(*AndSamplingPolicy)
	if !ok {
		t.Fatalf("往返后期望 *AndSamplingPolicy，实际 %T", policies2[0])
	}
	if len(andPolicy2.And.SubPolicies) != 2 {
		t.Errorf("往返后子策略数量 = %d，期望 2", len(andPolicy2.And.SubPolicies))
	}
	t.Logf("JSON 往返测试通过，子策略数量: %d", len(andPolicy2.And.SubPolicies))
}

// TestYAMLToPoliciesArray_Empty 测试空输入
func TestYAMLToPoliciesArray_Empty(t *testing.T) {
	cases := []string{"", "policies: []", "  policies: []  "}
	for _, input := range cases {
		policies, err := YAMLToPoliciesArray(input)
		require.NoError(t, err, "input: %q", input)
		assert.Empty(t, policies, "input: %q", input)
	}
}

// TestYAMLToPoliciesArray_Probability 测试概率采样策略往返
func TestYAMLToPoliciesArray_Probability(t *testing.T) {
	original := []SamplingPolicy{
		&ProbabilitySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "prob-policy",
				Type: SamplingPolicyTypeProbability,
			},
			Probabilistic: struct {
				SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
			}{SamplingPercentage: 0.5},
		},
	}

	yamlStr, err := PoliciesToYAMLArray(original)
	require.NoError(t, err)
	t.Logf("序列化 YAML:\n%s", yamlStr)

	parsed, err := YAMLToPoliciesArray(yamlStr)
	require.NoError(t, err)
	require.Len(t, parsed, 1)

	p, ok := parsed[0].(*ProbabilitySamplingPolicy)
	require.True(t, ok, "期望类型 *ProbabilitySamplingPolicy")
	assert.Equal(t, "prob-policy", p.Name)
	assert.Equal(t, SamplingPolicyTypeProbability, p.Type)
	assert.InDelta(t, 0.5, p.Probabilistic.SamplingPercentage, 1e-9)
}

// TestYAMLToPoliciesArray_Latency 测试耗时采样策略往返
func TestYAMLToPoliciesArray_Latency(t *testing.T) {
	original := []SamplingPolicy{
		&LatencySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "latency-policy",
				Type: SamplingPolicyTypeLatency,
			},
			Latency: struct {
				ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
			}{ThresholdMs: 500},
		},
	}

	yamlStr, err := PoliciesToYAMLArray(original)
	require.NoError(t, err)
	t.Logf("序列化 YAML:\n%s", yamlStr)

	parsed, err := YAMLToPoliciesArray(yamlStr)
	require.NoError(t, err)
	require.Len(t, parsed, 1)

	l, ok := parsed[0].(*LatencySamplingPolicy)
	require.True(t, ok, "期望类型 *LatencySamplingPolicy")
	assert.Equal(t, "latency-policy", l.Name)
	assert.Equal(t, int64(500), l.Latency.ThresholdMs)
}

// TestYAMLToPoliciesArray_MultiPolicies 测试多策略混合往返
func TestYAMLToPoliciesArray_MultiPolicies(t *testing.T) {
	original := []SamplingPolicy{
		&ProbabilitySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "prob-policy",
				Type: SamplingPolicyTypeProbability,
			},
			Probabilistic: struct {
				SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
			}{SamplingPercentage: 0.3},
		},
		&LatencySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "latency-policy",
				Type: SamplingPolicyTypeLatency,
			},
			Latency: struct {
				ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
			}{ThresholdMs: 1000},
		},
	}

	yamlStr, err := PoliciesToYAMLArray(original)
	require.NoError(t, err)
	t.Logf("序列化 YAML:\n%s", yamlStr)

	parsed, err := YAMLToPoliciesArray(yamlStr)
	require.NoError(t, err)
	require.Len(t, parsed, 2)

	// 验证第一个策略
	p, ok := parsed[0].(*ProbabilitySamplingPolicy)
	require.True(t, ok)
	assert.Equal(t, "prob-policy", p.Name)
	assert.InDelta(t, 0.3, p.Probabilistic.SamplingPercentage, 1e-9)

	// 验证第二个策略
	l, ok := parsed[1].(*LatencySamplingPolicy)
	require.True(t, ok)
	assert.Equal(t, "latency-policy", l.Name)
	assert.Equal(t, int64(1000), l.Latency.ThresholdMs)
}

// TestYAMLToPoliciesArray_UnknownType 测试未知类型返回错误
func TestYAMLToPoliciesArray_UnknownType(t *testing.T) {
	yamlStr := `policies:
  - name: unknown-policy
    type: unknown_type
`
	_, err := YAMLToPoliciesArray(yamlStr)
	assert.Error(t, err)
	assert.Contains(t, err.Error(), "unknown policy type")
}

// TestYAMLToPoliciesArray_MissingType 测试缺少 type 字段返回错误
func TestYAMLToPoliciesArray_MissingType(t *testing.T) {
	yamlStr := `policies:
  - name: no-type-policy
`
	_, err := YAMLToPoliciesArray(yamlStr)
	assert.Error(t, err)
	assert.Contains(t, err.Error(), "policy type field is missing")
}

// TestYamlConfigEqual_SameContent 相同内容应判定为一致（无需更新）
func TestYamlConfigEqual_SameContent(t *testing.T) {
	policies := []SamplingPolicy{
		&ProbabilitySamplingPolicy{
			BaseSamplingPolicy: BaseSamplingPolicy{
				Name: "prob-policy",
				Type: SamplingPolicyTypeProbability,
			},
			Probabilistic: struct {
				SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
			}{SamplingPercentage: 0.5},
		},
	}

	yaml1, err := PoliciesToYAMLArray(policies)
	require.NoError(t, err)

	// 相同内容，应判定一致
	assert.True(t, yamlConfigEqual(yaml1, yaml1), "相同 YAML 应判定为一致")
}

// TestYamlConfigEqual_DifferentOrder 策略顺序不同但内容相同，应判定为一致
func TestYamlConfigEqual_DifferentOrder(t *testing.T) {
	policy1 := &ProbabilitySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "prob-policy",
			Type: SamplingPolicyTypeProbability,
		},
		Probabilistic: struct {
			SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
		}{SamplingPercentage: 0.5},
	}
	policy2 := &LatencySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "latency-policy",
			Type: SamplingPolicyTypeLatency,
		},
		Latency: struct {
			ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
		}{ThresholdMs: 500},
	}

	// 顺序 A: policy1, policy2
	yaml1, err := PoliciesToYAMLArray([]SamplingPolicy{policy1, policy2})
	require.NoError(t, err)

	// 顺序 B: policy2, policy1
	yaml2, err := PoliciesToYAMLArray([]SamplingPolicy{policy2, policy1})
	require.NoError(t, err)

	assert.True(t, yamlConfigEqual(yaml1, yaml2), "顺序不同但内容相同，应判定为一致")
}

// TestYamlConfigEqual_DifferentContent 内容不同应判定为不一致（需要更新）
func TestYamlConfigEqual_DifferentContent(t *testing.T) {
	policy1 := &ProbabilitySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "prob-policy",
			Type: SamplingPolicyTypeProbability,
		},
		Probabilistic: struct {
			SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
		}{SamplingPercentage: 0.5},
	}
	policy2 := &ProbabilitySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "prob-policy",
			Type: SamplingPolicyTypeProbability,
		},
		Probabilistic: struct {
			SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
		}{SamplingPercentage: 0.8}, // 采样率不同
	}

	yaml1, err := PoliciesToYAMLArray([]SamplingPolicy{policy1})
	require.NoError(t, err)

	yaml2, err := PoliciesToYAMLArray([]SamplingPolicy{policy2})
	require.NoError(t, err)

	assert.False(t, yamlConfigEqual(yaml1, yaml2), "采样率不同，应判定为不一致")
}

// TestYamlConfigEqual_AddPolicy 新增策略应判定为不一致（需要更新）
func TestYamlConfigEqual_AddPolicy(t *testing.T) {
	policy1 := &ProbabilitySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "prob-policy",
			Type: SamplingPolicyTypeProbability,
		},
		Probabilistic: struct {
			SamplingPercentage float64 `yaml:"sampling_percentage" json:"sampling_percentage"`
		}{SamplingPercentage: 0.5},
	}
	policy2 := &LatencySamplingPolicy{
		BaseSamplingPolicy: BaseSamplingPolicy{
			Name: "latency-policy",
			Type: SamplingPolicyTypeLatency,
		},
		Latency: struct {
			ThresholdMs int64 `yaml:"threshold_ms" json:"threshold_ms"`
		}{ThresholdMs: 500},
	}

	// 旧配置只有 policy1
	yamlOld, err := PoliciesToYAMLArray([]SamplingPolicy{policy1})
	require.NoError(t, err)

	// 新配置增加了 policy2
	yamlNew, err := PoliciesToYAMLArray([]SamplingPolicy{policy1, policy2})
	require.NoError(t, err)

	assert.False(t, yamlConfigEqual(yamlOld, yamlNew), "新增策略后，应判定为不一致")
}

// TestYamlConfigEqual_EmptyPolicies 空策略列表应判定为一致
func TestYamlConfigEqual_EmptyPolicies(t *testing.T) {
	yaml1, err := PoliciesToYAMLArray([]SamplingPolicy{})
	require.NoError(t, err)

	assert.True(t, yamlConfigEqual(yaml1, yaml1), "空策略列表相同，应判定为一致")
}
