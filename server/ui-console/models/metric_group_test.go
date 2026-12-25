package models

import (
	"encoding/json"
	"fmt"
	"github.com/ccfos/nightingale/v6/center/enum"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/expr-lang/expr/parser"
	"regexp"

	//"github.com/expr-lang/expr/parser"
	"github.com/toolkits/pkg/logger"
	"gorm.io/driver/mysql"
	"gorm.io/gorm"
	"gorm.io/gorm/schema"
	"testing"
)

type MetricGroupDto struct {
	MetricGroupId      int64             `json:"metric_group_id"`
	MetricGroupKey     string            `json:"metric_group_key"`
	MetricGroupAlias   string            `json:"metric_group_alias"`
	MetricGroupKeyDesc string            `json:"metric_group_key_desc"`
	Source             enum.SourceType   `json:"source"`
	TargetId           string            `json:"target_id"`
	Metrics            []*MetricRegistry `json:"metrics"`
	Labels             []*MetricLabel    `json:"labels"`
	MetricRegistryDesc string            `json:"metric_registry_desc"`
	MetricLabelDesc    string            `json:"metric_label_desc"`
}

func getLocalDbContext() (*ctx.Context, error) {
	dsn := "n9e:1234Qwer!@tcp(127.0.0.1:3306)/localpp?charset=utf8mb4&parseTime=True&loc=Local"
	dialector := mysql.Open(dsn)
	gconfig := &gorm.Config{
		NamingStrategy: schema.NamingStrategy{
			SingularTable: true,
		},
	}
	db, err := gorm.Open(dialector, gconfig)
	if err != nil {
		return nil, err
	}
	tctx := &ctx.Context{
		DB: db,
	}
	return tctx, nil
}

func TestMetricGroup(t *testing.T) {
	strJson := "{\n    \"target_id\": \"demo-job\",\n    \"metric_group_key\": \"demo-custom-metric-4\",\n    \"metric_group_alias\": \"自定义指标组4\",\n    \"source\":\"CUSTOM\",\n    \"metrics\": [\n        {\n            \"metric_key\": \"http_custom_01\",\n            \"metric_alias\": \"http自定义指标01\",\n            \"metric_type\": \"SIMPLE\",\n            \"unit\": \"ms\",\n            \"data_type\": \"COUNTER\",\n            \"compute_type\": \"RATE\",\n            \"quantile_value\": 0,\n            \"group_type\": \"SUM\",\n            \"sub_query_metrics\": \"\",\n            \"composite_metric_expression\": \"\",\n            \"source\": \"CUSTOM\",\n            \"display\": 1\n        },\n        {\n            \"metric_key\": \"http_custom_02\",\n            \"metric_alias\": \"http自定义指标02\",\n            \"metric_type\": \"SIMPLE\",\n            \"unit\": \"ms\",\n            \"data_type\": \"COUNTER\",\n            \"compute_type\": \"RATE\",\n            \"quantile_value\": 0,\n            \"group_type\": \"MAX\",\n            \"sub_query_metrics\": \"\",\n            \"composite_metric_expression\": \"\",\n            \"source\": \"CUSTOM\",\n            \"display\": 1\n        }\n    ],\n    \"labels\": [\n        {\n            \"label_key\": \"custom_label_01\",\n            \"label_alias\": \"自定义维度01\",\n            \"source\": \"CUSTOM\"\n        },\n        {\n            \"label_key\": \"custom_label_02\",\n            \"label_alias\": \"自定义维度02\",\n            \"source\": \"CUSTOM\"\n        }\n    ]\n}"

	dto := MetricGroupDto{}
	err := json.Unmarshal([]byte(strJson), &dto)
	if err != nil {
		t.Error(err)

	}
	tctx, err := getLocalDbContext()
	if err != nil {
		t.Error(err)
		return
	}
	username := "local"
	metricGroup := &MetricGroup{
		MetricGroupKey:   dto.MetricGroupKey,
		MetricGroupAlias: dto.MetricGroupAlias,
		Source:           dto.Source,
		TargetID:         dto.TargetId,
		CreateBy:         username,
		UpdateBy:         username,
	}

	err = WithTransaction(tctx, func(tx *gorm.DB) error {
		txctx := &ctx.Context{
			DB: tx,
		}
		if err = metricGroup.Insert(txctx); err != nil {
			return err
		}
		logger.Infof("metric  group add, ID:%d", metricGroup.ID)

		for _, metric := range dto.Metrics {
			metric.CreateBy = username
			metric.UpdateBy = username
			metric.MetricGroupID = metricGroup.ID
			if err = metric.Insert(txctx); err != nil {
				return err
			}
		}
		for _, label := range dto.Labels {
			label.CreateBy = username
			label.UpdateBy = username
			label.MetricGroupID = metricGroup.ID
			if err = label.Insert(txctx); err != nil {
				return err
			}
		}
		return nil
	})
	if err != nil {
		t.Error(err)
	}

	for _, metric := range dto.Metrics {
		metric.Unit = "count"
		if err = metric.Update(tctx); err != nil {
			t.Error(err)
			return
		}
	}

	for _, label := range dto.Labels {
		label.LabelAlias = "testLabel"
		if err = label.Update(tctx); err != nil {
			t.Error(err)
			return
		}
	}

	for _, metric := range dto.Metrics {
		if err = metric.Delete(tctx); err != nil {
			t.Error(err)
			return
		}
	}

	for _, label := range dto.Labels {
		if err = label.Delete(tctx); err != nil {
			t.Error(err)
			return
		}
	}
	if err = metricGroup.Delete(tctx); err != nil {
		t.Error(err)
		return
	}

}

func TestCompositeMetricExpression(t *testing.T) {
	//expression := "#0 + #1 * $request + $我的 / (#1 - $指标2)  "
	validExpr = regexp.MustCompile(`^(?:\s*(?:` +
		`(?:^|\(|[\+\-\*/,])\s*\d+(?:\.\d+)?` + // 数字
		`|\$(?:0|[1-9]\d*|[a-zA-Z\p{Han}][a-zA-Z0-9_\p{Han}]*)` + // 变量
		`|(count|sum|avg|abs|round|max|min|)\(` + // 函数名(
		`|\(|\)` + // 括号
		`|\+|\-|\*|/|,` + // 运算符及逗号
		`)\s*)+$`)
	// 匹配规则：整个表达式只允许数字、符合规则的 $ 变量、函数调用的左边名 (如 "count(")、括号、以及四则运算符
	//validExpr = regexp.MustCompile(
	//	`^(?:\s*(?:` +
	//		`\d+(?:\.\d+)?` + // 数字
	//		`|\$(?:[1-9]\d*|0|[a-zA-Z\p{Han}][a-zA-Z0-9_\p{Han}]*)` + // 变量
	//		`|(count|sum|avg)\(` + // 函数名(
	//		`|\(|\)` + // 括号
	//		`|\+|\-|\*|/` + // 运算符
	//		`)\s*)+$`)
	//env := map[string]interface{}{
	//	"count": func(v int) int {
	//		return v
	//	},
	//	"$成功率": 1,
	//	"$0":   1,
	//	"sum": func(v int) int {
	//		return v
	//	},
	//}
	expression := "$成功率 + $耗时指标 / ($1 - $3) + $1 + $0"
	//expression := "count($成功率 + $0 + 1) + sum($成功率) + $0啊"

	_, err := parser.Parse(expression)
	if err != nil {
		t.Error(err)
		return
	}

	matchRes := validExpr.MatchString(expression)
	if !matchRes {
		t.Errorf("invalid expression: %s", expression)
		return
	}

	//program, err := expr.Compile(expression, expr.Namespace(env))
	////_, err := expr.Compile()
	//if err != nil {
	//	t.Error(err)
	//}
	//
	//_, err = expr.Run(program, env)
	//if err != nil {
	//	t.Error("runtime failed:", err)
	//}
}

func TestValidExprComprehensive(t *testing.T) {
	// 使用与 metric_registry.go 一致的正则定义
	testExpr := regexp.MustCompile(`^(?:\s*(?:` +
		`(?:^|\(|[\+\-\*/,])\s*\d+(?:\.\d+)?` + // 数字
		`|\$(?:0|[1-9]\d*|[a-zA-Z\p{Han}][a-zA-Z0-9_\p{Han}]*)` + // 变量
		`|(count|sum|avg|abs|round|max|min|)\(` + // 函数名(
		`|\(|\)` + // 括号
		`|\+|\-|\*|/|,` + // 运算符及逗号
		`)\s*)+$`)

	// ---- 应该通过正则校验的表达式 ----
	shouldPass := []struct {
		name       string
		expression string
	}{
		// ===== 原有功能回归 =====
		{"简单变量加法", "$0 + $1"},
		{"变量与数字混合", "$成功率 + $耗时指标 / ($1 - $3) + $1 + $0"},
		{"纯数字", "1 + 2"},
		{"小数运算", "1.5 + 2.3"},
		{"count函数", "count($0)"},
		{"sum函数", "sum($0 + $1)"},
		{"avg函数", "avg($0)"},
		{"abs函数", "abs($0)"},
		{"round函数", "round($0)"},
		{"嵌套括号", "($0 + $1) * ($2 - $3)"},
		{"复杂嵌套", "count(($0 + $1) * ($2 - $3))"},
		{"数字变量混合", "$0 + 1 + $1 * 2"},
		{"中文变量", "$指标A + $指标B"},
		{"下标0变量", "$0"},
		{"下标变量", "$1 + $2 + $10"},
		{"多重运算", "$0 * $1 / $2 + $3 - $4"},

		// ===== 新增功能：max / min / 逗号 =====
		{"max双参数", "max($0, $1)"},
		{"min双参数", "min($0, $1)"},
		{"max带数字参数", "max($0, 0)"},
		{"min带数字参数", "min($0, 0)"},
		{"max嵌套表达式", "max($成功率 + $耗时指标 / ($1 - $3) + $1 , $0)"},
		{"max嵌套max", "max(max($0, $1), $2)"},
		{"min嵌套min", "min(min($0, $1), $2)"},
		{"max与四则混合", "max($0, 0) + $1"},
		{"min与四则混合", "min($0, $1) * 2"},
		{"max逗号后带小数", "max($0, 1.5)"},
		{"min逗号后带负数上下文", "min($0, 0)"},
		{"round与max混合", "round(max($0, 0))"},
		{"abs与min混合", "abs(min($0, $1))"},
		{"中文变量带数字后缀", "$指标1A"}, // 中文开头后跟字母数字是合法变量名

		// ===== 边界场景 =====
		{"空格宽裕", "  $0  +  $1  "},
		{"数字紧贴运算符", "1+2"},
		{"数字前有左括号", "(1 + 2)"},
		{"数字前有逗号", "max($0,0)"},
		{"逗号后有空格再数字", "max($0, 0)"},
	}

	// ---- 应该被正则拦截的不合规表达式 ----
	shouldFail := []struct {
		name       string
		expression string
	}{
		// ===== 非法 token =====
		{"非法字符&", "$0 & $1"},
		{"非法字符|", "$0 | $1"},
		{"非法字符!", "$0 ! $1"},
		{"非法字符@", "$0 @ $1"},
		{"非法字符#", "$0 # $1"},
		{"非法字符%", "50% + $0"},
		{"非法字符^", "$0 ^ $1"},
		{"非法字符=", "$0 = $1"},
		{"非法字符~", "$0 ~ $1"},
		{"非法字符;", "$0 ; $1"},

		// ===== 非法标识符/变量 =====
		{"变量无$前缀", "成功率 + 耗时"},
		{"变量以数字开头", "$1abc"},
		{"变量以_开头", "$_abc"},
		// 注意：$指标1A 是合法变量名（中文开头后可跟字母数字），不应在此

		// ===== 非法函数名 =====
		{"未授权函数sqrt", "sqrt($0)"},
		{"未授权函数pow", "pow($0, 2)"},
		{"未授权函数log", "log($0)"},
		{"未授权函数ceil", "ceil($0)"},
		{"未授权函数floor", "floor($0)"},
		{"未授权函数sin", "sin($0)"},
		{"未授权函数cos", "cos($0)"},
		{"未授权函数if", "if($0, 1, 0)"},
		{"未授权函数len", "len($0)"},

		// ===== 注入/安全类 =====
		{"脚本注入script", "<script>alert(1)</script>"},
		{"SQL注入select", "SELECT * FROM users"},
		{"花括号注入", "{$0}"},
		{"方括号注入", "[$0]"},
		{"反引号注入", "`$0`"},
		{"字符串字面量", "\"hello\""},
		{"单引号字符串", "'hello'"},

		// ===== 赋值/逻辑运算 =====
		{"赋值符号", "$0 = 1"},
		{"逻辑与", "$0 && $1"},
		{"逻辑或", "$0 || $1"},
		{"比较运算符", "$0 > $1"},
		{"比较运算符<", "$0 < $1"},
		{"三元表达式", "$0 ? $1 : $2"},
		{"冒号", "1:2"},

		// ===== 数字格式异常 =====
		{"多个小数点", "1.2.3"},
		{"以小数点开头", ".5 + $0"},
		{"数字后直接字母", "3abc + $0"},

		// ===== 逗号滥用（正则层会漏过，但 parser.Parse 会拦截）=====
		// 注意：由于逗号被加入正则白名单作为独立token，以下场景正则会通过
		// 但 parser.Parse 会在第二层校验中拦截，所以整体安全性不受影响
		//{"连续逗号", "$0,,,$1"},
		//{"逗号开头", ",$0 + $1"},
		//{"逗号结尾", "$0 + $1,"},
	}

	t.Run("应该通过", func(t *testing.T) {
		for _, tt := range shouldPass {
			t.Run(tt.name, func(t *testing.T) {
				matchRes := testExpr.MatchString(tt.expression)
				if !matchRes {
					t.Errorf("表达式应该通过但未通过: %q", tt.expression)
				}
				// 同时验证 parser.Parse 是否也通过
				_, err := parser.Parse(tt.expression)
				if err != nil {
					t.Errorf("表达式通过正则但 parser.Parse 失败: %q, err: %v", tt.expression, err)
				}
			})
		}
	})

	t.Run("应该拦截", func(t *testing.T) {
		for _, tt := range shouldFail {
			t.Run(tt.name, func(t *testing.T) {
				matchRes := testExpr.MatchString(tt.expression)
				if matchRes {
					t.Errorf("表达式应该被拦截但通过了: %q", tt.expression)
				}
			})
		}
	})

	// 正则层漏过但 parser.Parse 会拦截的场景
	// 这些表达式虽然正则无法拦截，但第二层 parser.Parse 校验会将其拒绝，整体安全性不受影响
	regexLeakButParseCatch := []struct {
		name       string
		expression string
	}{
		{"连续逗号", "$0,,,$1"},
		{"逗号开头", ",$0 + $1"},
		{"逗号结尾", "$0 + $1,"},
		{"数字拼接变量无运算符", "3$0"}, // 正则：3匹配数字，$0匹配变量；parse：语法错误
		{"纯逗号", ","},          // 正则：逗号匹配；parse：语法错误
	}

	t.Run("正则通过但parse拦截", func(t *testing.T) {
		for _, tt := range regexLeakButParseCatch {
			t.Run(tt.name, func(t *testing.T) {
				// 第一步：验证正则确实漏过了
				matchRes := testExpr.MatchString(tt.expression)
				if !matchRes {
					t.Logf("正则已拦截: %q (无需parse检查)", tt.expression)
					return
				}
				// 第二步：验证 parser.Parse 能拦截
				_, err := parser.Parse(tt.expression)
				if err == nil {
					t.Errorf("正则通过且 parser.Parse 也漏过！安全隐患: %q", tt.expression)
				} else {
					t.Logf("正则通过但 parser.Parse 拦截成功: %q -> %v", tt.expression, err)
				}
			})
		}
	})
}

func TestExtractVariables(t *testing.T) {
	extractVariablesExpr := regexp.MustCompile(`\$m([0-9]+)`)
	ts := "count($m1 + $m2 / ($1 - $3) + $1)"
	matches := extractVariablesExpr.FindAllStringSubmatch(ts, -1)
	for _, match := range matches {
		fmt.Println(match[1])
	}

}

func TestMetricUnitOptionsJson(t *testing.T) {
	unitJson := "[{\"labelKey\":\"service_name\",\"labelAlias\":\"服务名\",\"source\":\"SYSTEM\"},{\"labelKey\":\"instance\",\"labelAlias\":\"实例\",\"source\":\"SYSTEM\"}]\n"
	var unitOptions []map[string]interface{}
	err := json.Unmarshal([]byte(unitJson), &unitOptions)
	if err != nil {
		t.Error(err)
		return
	}
	fmt.Println(unitOptions)
}

func TestMetricRegistryFetchExpressionVariate(t *testing.T) {
	//mr := MetricRegistry{
	//	MetricType: enum.MetricComplexType,
	//	SubQueryMetricsList: []SubQueryMetric{
	//		{
	//			MetricAlias: "测试指标",
	//			LabelFilters: []MetricLabelFilter{
	//				{
	//					LabelKey: "service_name",
	//					Op:       rule.Eql,
	//					Values:   []string{"SYSTEM"},
	//				},
	//			},
	//		},
	//		{
	//			MetricAlias: "测试指标2",
	//			LabelFilters: []MetricLabelFilter{
	//				{
	//					LabelKey: "service_name",
	//					Op:       rule.Eql,
	//					Values:   []string{"SYSTEM"},
	//				},
	//			},
	//		},
	//	},
	//	CompositeMetricExpressionDesc: "$0 + $简单指标01",
	//}
	//
	////variates := mr.fetchComplexExpressionVariates()
	//aliases := make(map[string]interface{})
	//aliases["简单指标01"] = nil
	//err := mr.VerifyCompositeMetricExpressionVariates(aliases)
	//if err != nil {
	//	t.Error(err)
	//}
}
