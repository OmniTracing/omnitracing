package rule

// just for log rule operation
const (
	Prefix     = "prefix"      // 前缀匹配
	Suffix     = "suffix"      // 后缀匹配
	Include    = "include"     // 包含
	NotInclude = "not_include" // 不包含
	Empty      = "empty"       // 为空
	Exist      = "exist"       // 存在
	NotExist   = "not_exist"   // 不存在
)

type LogOptions struct {
	Code     string `json:"code"`
	Name     string `json:"name"`
	Multiple *bool  `json:"multiple,omitempty"`
	HasValue *bool  `json:"has_value,omitempty"`
}

var LogOperatorOptions = []LogOptions{
	{Name: "等于", Code: EQL, Multiple: &valueTrue, HasValue: &valueTrue},
	{Name: "不等于", Code: NEQ, Multiple: &valueTrue, HasValue: &valueTrue},
	{Name: "前缀匹配", Code: Prefix, Multiple: &valueFalse, HasValue: &valueTrue},
	{Name: "后缀匹配", Code: Suffix, Multiple: &valueFalse, HasValue: &valueTrue},
	{Name: "包含", Code: Include, Multiple: &valueTrue, HasValue: &valueTrue},
	{Name: "不包含", Code: NotInclude, Multiple: &valueTrue, HasValue: &valueTrue},
	{Name: "为空", Code: Empty, Multiple: nil, HasValue: &valueFalse},
	{Name: "存在", Code: Exist, Multiple: nil, HasValue: &valueFalse},
	{Name: "不存在", Code: NotExist, Multiple: nil, HasValue: &valueFalse},
}
