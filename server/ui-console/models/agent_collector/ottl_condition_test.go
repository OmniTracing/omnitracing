package agent_collector

import (
	"testing"
)

func TestValidateOTTL(t *testing.T) {
	tests := []struct {
		name    string
		expr    string
		wantErr bool
	}{
		// ===== 合法表达式 =====
		{
			name:    "合法: 比较 span name",
			expr:    `name == "test"`,
			wantErr: false,
		},
		{
			name:    "合法: 比较 status code",
			expr:    `status.code == 1`,
			wantErr: false,
		},
		{
			name:    "合法: 检查 attributes 存在",
			expr:    `attributes["http.method"] == "GET"`,
			wantErr: false,
		},
		{
			name:    "合法: 比较 kind",
			expr:    `kind == 2`,
			wantErr: false,
		},
		{
			name:    "合法: 使用 and 组合条件",
			expr:    `name == "test" and status.code == 1`,
			wantErr: false,
		},
		{
			name:    "合法: 使用 or 组合条件",
			expr:    `name == "test" or status.code == 2`,
			wantErr: false,
		},
		// ===== 内置函数（Converter）=====
		{
			name:    "合法: Duration 函数 - 耗时过滤",
			expr:    `attributes["db.system"] == "mysql" and end_time - start_time > Duration("100ms")`,
			wantErr: false,
		},
		{
			name:    "合法: Duration 函数 - 单独使用",
			expr:    `end_time - start_time > Duration("5s")`,
			wantErr: false,
		},
		{
			name:    "合法: Int 函数",
			expr:    `Int(attributes["http.status_code"]) >= 400`,
			wantErr: false,
		},
		{
			name:    "合法: Concat 函数",
			expr:    `Concat([attributes["host"], ":", attributes["port"]], "") == "localhost:8080"`,
			wantErr: false,
		},
		{
			name:    "合法: IsMatch 函数 - 正则匹配",
			expr:    `IsMatch(name, "GET /api/.*")`,
			wantErr: false,
		},
		{
			name:    "合法: Len 函数",
			expr:    `Len(name) > 0`,
			wantErr: false,
		},
		{
			name:    "合法: Substring 函数",
			expr:    `Substring(name, 0, 3) == "GET"`,
			wantErr: false,
		},

		// ===== Span 字段路径 =====
		{
			name:    "合法: trace_id 字段",
			expr:    `trace_id != nil`,
			wantErr: false,
		},
		{
			name:    "合法: span_id 字段",
			expr:    `span_id != nil`,
			wantErr: false,
		},
		{
			name:    "合法: trace_state 字段",
			expr:    `trace_state["key"] == "value"`,
			wantErr: false,
		},
		{
			name:    "合法: parent_span_id 字段",
			expr:    `parent_span_id != nil`,
			wantErr: false,
		},
		{
			name:    "合法: start_time_unix_nano 字段",
			expr:    `start_time_unix_nano > 0`,
			wantErr: false,
		},
		{
			name:    "合法: end_time_unix_nano 字段",
			expr:    `end_time_unix_nano > 0`,
			wantErr: false,
		},
		{
			name:    "合法: start_time / end_time 字段",
			expr:    `end_time - start_time > Duration("1s")`,
			wantErr: false,
		},
		{
			name:    "合法: dropped_attributes_count 字段",
			expr:    `dropped_attributes_count == 0`,
			wantErr: false,
		},
		{
			name:    "合法: dropped_events_count 字段",
			expr:    `dropped_events_count == 0`,
			wantErr: false,
		},
		{
			name:    "合法: dropped_links_count 字段",
			expr:    `dropped_links_count == 0`,
			wantErr: false,
		},
		{
			name:    "合法: status.message 字段",
			expr:    `status.message == "OK"`,
			wantErr: false,
		},
		{
			name:    "合法: resource.attributes 字段",
			expr:    `resource.attributes["service.name"] == "my-service"`,
			wantErr: false,
		},
		{
			name:    "合法: instrumentation_scope.name 字段",
			expr:    `instrumentation_scope.name == "my-library"`,
			wantErr: false,
		},

		// ===== 枚举常量 =====
		{
			name:    "合法: SPAN_KIND 枚举 - SERVER",
			expr:    `kind == SPAN_KIND_SERVER`,
			wantErr: false,
		},
		{
			name:    "合法: SPAN_KIND 枚举 - CLIENT",
			expr:    `kind == SPAN_KIND_CLIENT`,
			wantErr: false,
		},
		{
			name:    "合法: SPAN_KIND 枚举 - INTERNAL",
			expr:    `kind == SPAN_KIND_INTERNAL`,
			wantErr: false,
		},
		{
			name:    "合法: SPAN_KIND 枚举 - PRODUCER",
			expr:    `kind == SPAN_KIND_PRODUCER`,
			wantErr: false,
		},
		{
			name:    "合法: SPAN_KIND 枚举 - CONSUMER",
			expr:    `kind == SPAN_KIND_CONSUMER`,
			wantErr: false,
		},
		{
			name:    "合法: STATUS_CODE 枚举 - OK",
			expr:    `status.code == STATUS_CODE_OK`,
			wantErr: false,
		},
		{
			name:    "合法: STATUS_CODE 枚举 - ERROR",
			expr:    `status.code == STATUS_CODE_ERROR`,
			wantErr: false,
		},
		{
			name:    "合法: STATUS_CODE 枚举 - UNSET",
			expr:    `status.code == STATUS_CODE_UNSET`,
			wantErr: false,
		},

		// ===== 复杂组合表达式 =====
		{
			name:    "合法: 复杂组合 - 多条件 and/or",
			expr:    `(status.code == STATUS_CODE_ERROR or kind == SPAN_KIND_SERVER) and attributes["http.method"] == "POST"`,
			wantErr: false,
		},
		{
			name:    "合法: 复杂组合 - 慢查询 + 服务过滤",
			expr:    `resource.attributes["service.name"] == "payment" and end_time - start_time > Duration("500ms") and status.code == STATUS_CODE_ERROR`,
			wantErr: false,
		},

		// ===== 非法表达式 =====
		{
			name:    "非法: 不存在的内置函数",
			expr:    `attributes["key"] == NotExistFunc("value")`,
			wantErr: true,
		},
		{
			name:    "非法: 空字符串",
			expr:    ``,
			wantErr: true,
		},
		{
			name:    "非法: 随意乱写",
			expr:    `this is not a valid expression!!!`,
			wantErr: true,
		},
		{
			name:    "非法: 缺少右操作数",
			expr:    `name ==`,
			wantErr: true,
		},
		{
			name:    "非法: 不存在的操作符",
			expr:    `name LIKE "test"`,
			wantErr: true,
		},
		{
			name:    "非法: 未闭合的引号",
			expr:    `name == "test`,
			wantErr: true,
		},
		{
			name:    "非法: 未闭合的括号",
			expr:    `attributes["http.method" == "GET"`,
			wantErr: true,
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			err := validateOTTL(tt.expr)
			if tt.wantErr && err == nil {
				t.Errorf("validateOTTL(%q) 期望返回错误，但返回了 nil", tt.expr)
			}
			if !tt.wantErr && err != nil {
				t.Errorf("validateOTTL(%q) 期望通过校验，但返回了错误: %v", tt.expr, err)
			}
			// 打印结果方便观察
			if err != nil {
				t.Logf("表达式: %q => 错误: %v", tt.expr, err)
			} else {
				t.Logf("表达式: %q => 通过校验 ✓", tt.expr)
			}
		})
	}
}
