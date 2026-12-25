package rule

// 定义时间单位枚举类型
type PromTimeUnit int

// 使用iota定义枚举值
const (
	Second = "s"
	Minute = "m"
	Hour   = "h"
	Day    = "d"
	Week   = "w"
)

// 定义时间单位描述结构体
type PromTimeUnitEnum struct {
	Name string `json:"name"` // 名称
	Code string `json:"code"` // 编码
}

var PromTimeUnitEnumList = []PromTimeUnitEnum{
	{Name: "秒", Code: Second},
	{Name: "分钟", Code: Minute},
	{Name: "小时", Code: Hour},
	{Name: "天", Code: Day},
	{Name: "周", Code: Week},
}

// 根据Code获取时间单位信息
func GetTimeUnit(code string) (PromTimeUnitEnum, bool) {
	for _, v := range PromTimeUnitEnumList {
		if v.Code == code {
			return v, true
		}
	}
	return PromTimeUnitEnum{}, false
}