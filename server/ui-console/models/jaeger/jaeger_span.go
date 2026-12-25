package jaeger

type SlowSqlAgg struct {
	SqlCount      int64  `json:"sqlCount"`
	SqlTemplate   string `json:"sqlTemplate"`
	MinDuration   string `json:"minDuration"`
	MaxDuration   string `json:"maxDuration"`
	AvgDuration   string `json:"avgDuration"`
	DbInstance    string `json:"dbInstance"`
	DbRegion      string `json:"dbRegion"`
	DbAddress     string `json:"dbAddress"`
	DbPort        int    `json:"dbPort"`
	DbIp          string `json:"dbIp"`
	DbName        string `json:"dbName"`
	DbInstanceUrl string `json:"dbInstanceUrl"`
	DetailUrl     string `json:"detailUrl"`
}

type SlowSqlDetail struct {
	StartTimeMillis int64  `json:"startTimeMillis"`
	SqlTemplate     string `json:"sqlTemplate"`
	DbName          string `json:"dbName"`
	Username        string `json:"username"`
	ExecuteThread   string `json:"executeThread"`
	RefererHost     string `json:"refererHost"`
	TraceId         string `json:"traceId"`
	TraceUrl        string `json:"traceIdUrl"`
	Duration        string `json:"duration"`
	SpanID          string `json:"spanID"`
}

type SlowSqlChatExecuteInfoAgg struct {
	TimeStamp float64 `json:"timeStamp"`
	Value     int64   `json:"sqlCount"`
}

type DbMonitorRateAgg struct {
	TimeStamp float64 `json:"timeStamp"`
	Value     float64 `json:"sqlCount"`
}

type SlowSqlChatTimeCostAgg struct {
	Key   string  `json:"key"`
	Count int64   `json:"count"`
	from  float64 "from"
	to    float64 "to"
}

type Tag struct {
	Key   string `json:"key"`
	Value string `json:"value"`
	Type  string `json:"type"`
}

// 根结构体：对应整个 hit 结果
type JaegerSpan struct {
	TraceID         string        `json:"traceID"`
	SpanID          string        `json:"spanID"`
	OperationName   string        `json:"operationName"`
	References      []Reference   `json:"references"`
	StartTime       int64         `json:"startTime"`       // 原始时间戳（微秒）
	StartTimeMillis int64         `json:"startTimeMillis"` // 毫秒级时间戳
	Duration        int64         `json:"duration"`        // 耗时（微秒）
	Tags            []Tag         `json:"tags"`            // 嵌套的 tags 数组
	Logs            []interface{} `json:"logs"`            // 日志数组（空，暂定义为 interface{}）
	Process         Process       `json:"process"`         // 嵌套的 process 结构体
}

type TagBucket struct {
	Key      *string `json:"key"`
	DocCount int64   `json:"docCount"`
}

// Reference：对应 references 数组元素
type Reference struct {
	RefType string `json:"refType"`
	TraceID string `json:"traceID"`
	SpanID  string `json:"spanID"`
}

// Process：对应 process 字段
type Process struct {
	ServiceName string `json:"serviceName"`
	Tags        []Tag  `json:"tags"` // process 下的 tags 数组
}
