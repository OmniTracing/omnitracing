package rule

// PromOperatorType 定义比较符枚举
type PromOperatorType int

const (
	EQL     = "=="      // 等于
	NEQ     = "!="      // 不等于
	GTR     = ">"       // 大于
	LSS     = "<"       // 小于
	GTE     = ">="      // 大于等于
	LTE     = "<="      // 小于等于
	MomWave = "MomWave" // 环比波动
	MomUp   = "MomUp"   // 环比上升
	MomDown = "MomDown" // 环比下降
)

const (
	MomWaveExpress = "abs(round(__METRIC__) /round(__METRIC__ offset __N9E_RANGE__ ) * 100 - 100)"
	MomUpExpress   = "abs(round(__METRIC__) /round(__METRIC__ offset __N9E_RANGE__ ) * 100 - 100 > 0)"
	MomDownExpress = "abs(round(__METRIC__) /round(__METRIC__ offset __N9E_RANGE__ ) * 100 - 100 < 0)"
)

// 定义时间单位描述结构体
type PromOperatorEnum struct {
	Name string `json:"name"` // 名称
	Code string `json:"code"` // 编码
	Unit string `json:"unit"`
}

var PromOperatorEnumList = []PromOperatorEnum{
	{Name: "等于", Code: EQL},
	{Name: "不等于", Code: NEQ},
	{Name: "大于", Code: GTR},
	{Name: "小于", Code: LSS},
	{Name: "大于等于", Code: GTE},
	{Name: "小于等于", Code: LTE},
	{Name: "环比波动", Code: MomWave, Unit: "%"},
	{Name: "环比上升", Code: MomUp, Unit: "%"},
	{Name: "环比下降", Code: MomDown, Unit: "%"},
}

// 标签名
type LabelName struct {
	Name  string `json:"name"`  // 名称
	Label string `json:"label"` // 标签
}

// 根据Code获取时间单位信息
//func GetOperatorEnum(code int) (PromOperatorEnum, bool) {
//	tu, ok := PromOperatorEnumMap[PromOperatorType(code)]
//	return tu, ok
//}

func GetOperatorName(code string) string {
	switch code {
	case EQL:
		return "等于"
	case NEQ:
		return "不等于"
	case GTR:
		return "大于"
	case LSS:
		return "小于"
	case GTE:
		return "大于等于"
	case LTE:
		return "小于等于"
	case MomWave:
		return "环比波动"
	case MomUp:
		return "环比上升"
	case MomDown:
		return "环比下降"
	default:
		return code
	}
}

func IsMomOperator(code string) bool {
	if code == MomWave || code == MomUp || code == MomDown {
		return true
	}
	return false
}
