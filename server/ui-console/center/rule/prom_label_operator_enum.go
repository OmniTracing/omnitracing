package rule

import "github.com/ccfos/nightingale/v6/center/enum"

// PromLabelOperatorType 标签操作符
type PromLabelOperatorType int

const (
	Eql              = "="  // 等于
	Neq              = "!=" // 不等于
	Match_regexp     = "=~" // 匹配
	Match_not_regexp = "!~" // 不匹配
	EXISTS           = "exists"
	NEXISTS          = "!exists"
	Eqa              = "==" // 汇总
)

// 定义时间单位描述结构体
type PromLabelOperatorEnum struct {
	Name string `json:"name"` // 名称
	Code string `json:"code"` // 编码
}

var PromLabelOperatorEnumList = []PromLabelOperatorEnum{
	{Name: "等于", Code: Eql},
	{Name: "不等于", Code: Neq},
	{Name: "匹配", Code: Match_regexp},
	{Name: "不匹配", Code: Match_not_regexp},
}

var (
	valueTrue  = true
	valueFalse = false
)

var PromLabelOperatorOptions = []enum.Options{
	//{Name: "等于", Code: Eql, Multiple: &valueFalse},
	//{Name: "不等于", Code: Neq, Multiple: &valueFalse},
	{Name: "等于", Code: Match_regexp, Multiple: &valueTrue},
	{Name: "不等于", Code: Match_not_regexp, Multiple: &valueTrue},
	{Name: "存在", Code: EXISTS, Multiple: &valueTrue},
	{Name: "不存在", Code: NEXISTS, Multiple: &valueTrue},
	{Name: "汇总", Code: Eqa, Multiple: &valueFalse},
}
var CustomMetricBoardFilterOptions = []enum.Options{
	{Name: "等于", Code: Match_regexp, Multiple: &valueTrue},
	{Name: "不等于", Code: Match_not_regexp, Multiple: &valueTrue},
}

var FilterConditionOperatorOptions = []enum.Options{
	{Name: "匹配", Code: Match_regexp, Multiple: &valueFalse},
	{Name: "不匹配", Code: Match_not_regexp, Multiple: &valueFalse},
}
