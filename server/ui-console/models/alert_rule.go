package models

import (
	"encoding/json"
	"fmt"
	"runtime/debug"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"

	"gorm.io/gorm"

	"github.com/ccfos/nightingale/v6/center/rule"
	"github.com/ccfos/nightingale/v6/pkg/ctx"
	"github.com/ccfos/nightingale/v6/pkg/poster"
	"github.com/pkg/errors"
	"github.com/prometheus/common/model"
	"github.com/toolkits/pkg/logger"
	"github.com/toolkits/pkg/str"
)

const (
	METRIC  = "metric"
	ERR_LOG = "error_log"
	HOST    = "host"
	LOKI    = "loki"

	PROMETHEUS = "prometheus"
	TDENGINE   = "tdengine"
	VLOGS      = "vlogs" // VictoriaLogs Storage with no datasource id

	PROMQL_CUSTOM       = "promql_custom"       // 自定义promeql
	PROMQL_TEMPLATE     = "promql_template"     // promeql模板
	PROMQL_METRIC_GROUP = "promql_metric_group" // 指标组生成的promql
	//PROMQL_GRAPH    = "promql_graph"    // promeql图形化页面编辑
	TARGET_LABEL_KEY = "service_name"
)

type AlertRule struct {
	Id                         int64                   `json:"id" gorm:"primaryKey"`
	GroupId                    int64                   `json:"group_id"`                                  // busi group id
	Prod                       string                  `json:"prod"`                                      // product empty means n9e
	Cate                       string                  `json:"cate"`                                      // storage cate (prometheus | es | vlogs)
	DatasourceIds              string                  `json:"-" gorm:"datasource_ids"`                   // datasource ids
	DatasourceIdsJson          []int64                 `json:"datasource_ids" gorm:"-"`                   // for fe
	Cluster                    string                  `json:"cluster"`                                   // take effect by clusters, seperated by space
	Name                       string                  `json:"name"`                                      // rule name
	Note                       string                  `json:"note"`                                      // will sent in notify
	Algorithm                  string                  `json:"algorithm"`                                 // algorithm (''|holtwinters), empty means threshold
	AlgoParams                 string                  `json:"-" gorm:"algo_params"`                      // params algorithm need
	AlgoParamsJson             interface{}             `json:"algo_params" gorm:"-"`                      // for fe
	Delay                      int                     `json:"delay"`                                     // Time (in seconds) to delay evaluation
	Severity                   int                     `json:"severity"`                                  // 1: Emergency 2: Warning 3: Notice
	Severities                 []int                   `json:"severities" gorm:"-"`                       // 1: Emergency 2: Warning 3: Notice
	Disabled                   int                     `json:"disabled"`                                  // 0: enabled, 1: disabled
	PromForDuration            int                     `json:"prom_for_duration"`                         // prometheus for, unit:s
	PromForTriggerTimes        int                     `json:"prom_for_trigger_times" gorm:"-"`           // 连续触发指定次数后告警，为PromForDuration/PromEvalInterval,不能为0,最少为1,为1则Duration为0
	PromQl                     string                  `json:"prom_ql"`                                   // just one ql
	RuleConfig                 string                  `json:"-" gorm:"rule_config"`                      // rule config
	RuleConfigJson             interface{}             `json:"rule_config" gorm:"-"`                      // rule config for fe
	PromEvalInterval           int                     `json:"prom_eval_interval"`                        // unit:s
	EnableStime                string                  `json:"-"`                                         // split by space: "00:00 10:00 12:00"
	EnableStimeJSON            string                  `json:"enable_stime" gorm:"-"`                     // for fe
	EnableStimesJSON           []string                `json:"enable_stimes" gorm:"-"`                    // for fe
	EnableEtime                string                  `json:"-"`                                         // split by space: "00:00 10:00 12:00"
	EnableEtimeJSON            string                  `json:"enable_etime" gorm:"-"`                     // for fe
	EnableEtimesJSON           []string                `json:"enable_etimes" gorm:"-"`                    // for fe
	EnableDaysOfWeek           string                  `json:"-"`                                         // eg: "0 1 2 3 4 5 6 ; 0 1 2"
	EnableDaysOfWeekJSON       []string                `json:"enable_days_of_week" gorm:"-"`              // for fe
	EnableDaysOfWeeksJSON      [][]string              `json:"enable_days_of_weeks" gorm:"-"`             // for fe
	EnableInBG                 int                     `json:"enable_in_bg"`                              // 0: global 1: enable one busi-group
	NotifyRecovered            int                     `json:"notify_recovered"`                          // whether notify when recovery
	NotifyChannels             string                  `json:"-"`                                         // split by space: sms voice email dingtalk wecom
	NotifyChannelsJSON         []string                `json:"notify_channels" gorm:"-"`                  // for fe
	NotifyGroups               string                  `json:"-"`                                         // 分派组, split by space: 233 43
	NotifyGroupsObj            []UserGroup             `json:"notify_groups_obj" gorm:"-"`                // for fe
	NotifyGroupsJSON           []string                `json:"notify_groups" gorm:"-"`                    // for fe
	NotifyRepeatStep           int                     `json:"notify_repeat_step"`                        // notify repeat interval, unit: min
	NotifyMaxNumber            int                     `json:"notify_max_number"`                         // notify: max number
	RecoverDuration            int64                   `json:"recover_duration"`                          // unit: s
	Callbacks                  string                  `json:"-"`                                         // split by space: http://a.com/api/x http://a.com/api/y'
	CallbacksJSON              []string                `json:"callbacks" gorm:"-"`                        // for fe
	RunbookUrl                 string                  `json:"runbook_url"`                               // sop url
	AppendTags                 string                  `json:"-"`                                         // split by space: service=n9e mod=api
	AppendTagsJSON             []string                `json:"append_tags" gorm:"-"`                      // for fe
	Annotations                string                  `json:"-"`                                         //
	AnnotationsJSON            map[string]string       `json:"annotations" gorm:"-"`                      // for fe
	ExtraConfig                string                  `json:"-" gorm:"extra_config"`                     // extra config
	ExtraConfigJSON            interface{}             `json:"extra_config" gorm:"-"`                     // for fe
	CreateAt                   int64                   `json:"create_at"`                                 //
	CreateBy                   string                  `json:"create_by"`                                 //
	UpdateAt                   int64                   `json:"update_at"`                                 //
	UpdateBy                   string                  `json:"update_by"`                                 //
	BizExtJson                 string                  `json:"biz_ext_json"`                              // 业务拓展json
	Source                     string                  `json:"source"`                                    // 类型,自定义告警规则, 通过模板创建规则
	PromQLBuilder              string                  `json:"-"  gorm:"prom_ql_builder"`                 // for db, QL图形操作页面数据
	PromQLBuilderJson          *PromQLEasyBuilder      `json:"prom_ql_builder" gorm:"-"`                  // for fe, QL图形操作页面数据 PromQLEasyBuilder
	MetricAlertRuleBuilderJson string                  `json:"-" gorm:"column:metric_alert_rule_builder"` //
	MetricAlertRuleBuilder     *MetricAlertRuleBuilder `json:"metric_alert_rule" gorm:"-"`                // 指标组告警规则创建相关配置
	NotifyUsers                string                  `json:"-"`                                         // 分派用户, split by space: 233 43
	NotifyUsersJson            []string                `json:"notify_users" gorm:"-"`                     // 分派用户, split by space: 233 43
	NotifyUsersName            []string                `json:"notify_users_name" gorm:"-"`                // 分派用户名
	NotifyUsersObj             []User                  `json:"notify_users_obj"  gorm:"-"`                // for fe分派用户, split by space: 233 43
	EnableDispatchStrategy     bool                    `json:"enable_dispatch_strategy"`                  // 使用分派策略
	NotifyTemplateId           int64                   `json:"notify_template_id"`                        // 通知模版id
	NotifyTransformRule        string                  `json:"notify_transform_rule"`                     // 通知模版转换脚本内容
	AlertConditionDesc         []string                `json:"alert_condition_desc" gorm:"-"`             // 告警检测条件描述`
	LogAlertRuleJson           string                  `json:"-" gorm:"column:log_alert_rule_config"`     // 日志告警规则
	LogAlertRuleBuilder        *LogAlertRuleCondition  `json:"log_alert_rule" gorm:"-"`
	RuleType                   string                  `json:"rule_type"`
	TargetId                   string                  `json:"target_id"`            // target 归属
	DispatchStrategyId         int64                   `json:"dispatch_strategy_id"` // 绑定的分派策略ID
}

type PromRuleConfig struct {
	Queries    []PromQuery `json:"queries"`
	Inhibit    bool        `json:"inhibit"`
	PromQl     string      `json:"prom_ql"`
	Severity   int         `json:"severity"`
	AlgoParams interface{} `json:"algo_params"`
}

type HostRuleConfig struct {
	Queries  []HostQuery   `json:"queries"`
	Triggers []HostTrigger `json:"triggers"`
	Inhibit  bool          `json:"inhibit"`
}

type PromQuery struct {
	PromQl   string `json:"prom_ql"`
	Severity int    `json:"severity"`
}

type HostTrigger struct {
	Type     string `json:"type"`
	Duration int    `json:"duration"`
	Percent  int    `json:"percent"`
	Severity int    `json:"severity"`
}

type RuleQuery struct {
	Inhibit  bool          `json:"inhibit"`
	Queries  []interface{} `json:"queries"`
	Triggers []Trigger     `json:"triggers"`
}

type Trigger struct {
	Expressions interface{} `json:"expressions"`
	Mode        int         `json:"mode"`
	Exp         string      `json:"exp"`
	Severity    int         `json:"severity"`
}

/*
	{
		"conditions": [
			{
				"field": "_msg",
				"op": "contains",
				"values": ["error", ""]
			}
		],
		"group_by": "host",
		"window_minutes": 3,
		"comparator": ">",
		"threshold": 100,
		"sample_log": true
	}
*/
type LogFieldCondition struct {
	Field  string   `json:"field"`  // e.g. "message"
	Op     string   `json:"op"`     // 等于 | 不等于 | 前缀匹配 | 后缀匹配 ｜ 包含 ｜ 不包含 ｜ 存在 ｜ 不存在 ｜ 为空
	Values []string `json:"values"` // e.g. "error"
}

// 生成 Log Query 必备的条件统一声明在配置项中
type LogAlertRuleCondition struct {
	Conditions     []LogFieldCondition `json:"conditions"`     // 匹配条件，按并且关系连接
	GroupBy        []string            `json:"group_by"`       // 可选，用于聚合分组字段
	WindowMinutes  int                 `json:"window_minutes"` // 检测窗口, 单位: 分钟
	Freq           int                 `json:"freq"`           // 出现频次
	Comparator     string              `json:"comparator"`     // ">" | "<" | "range_in" | "range_out"  // TODO 暂时只支持 > 即可
	Threshold      int                 `json:"threshold"`      // 阈值
	FetchSampleLog bool                `json:"sample_log"`     // 获取触发期间日志样本, 辅助告警通知
}

type LogAlarmRuleConfig struct {
	RuleCondition  LogAlertRuleCondition `json:"rule_condition"`
	LogQL          string                `json:"log_ql"`
	Severity       int                   `json:"severity"`
	FetchSampleLog bool                  `json:"sample_log"` // 获取触发期间日志样本, 辅助告警通知
}

/*
 * 基于 LogAlertRuleCondition 生成 LogQL
 * 格式: _time:Xm [conditions] | stats by (group_fields) count() as hitlogs | filter hitlogs:comparator threshold
 * 例如: _time:3m service.name: gateway-service AND severity: ERROR | stats by (service.name) count() as hitlogs | filter hitlogs:> 0
 */
func (lrc *LogAlertRuleCondition) GenerateLogQL() (string, error) {
	if lrc == nil {
		return "", fmt.Errorf("LogAlertRuleCondition is nil")
	}
	if len(lrc.Conditions) == 0 {
		return "", fmt.Errorf("at least one condition is required")
	}

	var ql strings.Builder

	// step 1: build time window query:  _time:Xm
	if lrc.WindowMinutes <= 0 {
		return "", fmt.Errorf("window_minutes must be greater than 0")
	}
	ql.WriteString(fmt.Sprintf("_time: %dm ", lrc.WindowMinutes))

	// step 2: build (conditions)
	conditionStrs := make([]string, 0, len(lrc.Conditions))
	for _, cond := range lrc.Conditions {
		condStr, err := buildLogFieldCondition(cond)
		if err != nil {
			return "", fmt.Errorf("failed to build condition: %w", err)
		}
		conditionStrs = append(conditionStrs, condStr)
	}
	ql.WriteString(strings.Join(conditionStrs, " AND "))

	var hitlogs = "hitlogs"
	// step 3: build stats pipe : | stats by ({group_fields}) count() as hitlogs
	ql.WriteString(" | stats by (")
	if len(lrc.GroupBy) > 0 {
		ql.WriteString(strings.Join(lrc.GroupBy, ", "))
	}
	ql.WriteString(") count() as " + hitlogs)

	// step 4: build filter pipe : | filter hitlogs:{comparator} threshold
	comparator := lrc.Comparator
	// TODO 操作符验证
	if comparator == "" {
		comparator = ">"
	}
	ql.WriteString(fmt.Sprintf(" | filter %s:%s %d", hitlogs, comparator, lrc.Threshold))

	return ql.String(), nil
}

// 生成样本日志查询语句 (排除 stats 和 filter 管道) _time:Xm [conditions] AND [label_conditions]
func (lrc *LogAlertRuleCondition) GenerateSampleLogQL(labels map[string]string) (string, error) {
	if lrc == nil {
		return "", fmt.Errorf("LogAlertRuleCondition is nil")
	}
	if len(lrc.Conditions) == 0 {
		return "", fmt.Errorf("at least one condition is required")
	}

	var ql strings.Builder

	if lrc.WindowMinutes <= 0 {
		lrc.WindowMinutes = 1
	}
	ql.WriteString(fmt.Sprintf("_time: %dm", lrc.WindowMinutes))

	conditionStrs := make([]string, 0, len(lrc.Conditions))
	for _, cond := range lrc.Conditions {
		condStr, err := buildLogFieldCondition(cond)
		if err != nil {
			return "", fmt.Errorf("failed to build condition: %w", err)
		}
		conditionStrs = append(conditionStrs, condStr)
	}

	if len(conditionStrs) > 0 {
		ql.WriteString(" ")
		ql.WriteString(strings.Join(conditionStrs, " AND "))
	}

	if len(labels) > 0 {
		// Create a set of field names from conditions to avoid duplicates
		//conditionFields := make(map[string]bool)
		//for _, cond := range lrc.Conditions {
		//	if cond.Op == EQL {
		//		conditionFields[cond.Field] = true
		//	}
		//}

		labelConditions := make([]string, 0)
		for labelKey, labelValue := range labels {
			if labelKey == "__name__" || labelKey == string(model.MetricNameLabel) {
				//	continue
				//}
				//// Skip if this label key already exists in conditions
				//if conditionFields[labelKey] {
				continue
			}
			labelConditions = append(labelConditions, fmt.Sprintf("%s:%s", labelKey, escapeLogValue(labelValue)))
		}

		if len(labelConditions) > 0 {
			ql.WriteString(" AND ")
			ql.WriteString(strings.Join(labelConditions, " AND "))
		}
	}

	return ql.String(), nil
}

// 匹配条件转义处理
func escapeLogValue(value string) string {
	trimmedValue := strings.TrimSpace(value)
	if len(trimmedValue) >= 2 && trimmedValue[0] == '`' && trimmedValue[len(trimmedValue)-1] == '`' {
		return trimmedValue
	}

	// backtick quoted 不需要转义内部的特殊字符，包括反斜杠、双引号和单引号
	return fmt.Sprintf("`%s`", trimmedValue)
}

func buildLogFieldCondition(cond LogFieldCondition) (string, error) {
	if cond.Field == "" {
		return "", fmt.Errorf("field cannot be empty")
	}
	if len(cond.Values) == 0 {
		return "", fmt.Errorf("values cannot be empty for field %s", cond.Field)
	}

	var result string

	switch cond.Op {
	case rule.EQL: // 等于
		if len(cond.Values) == 1 {
			result = fmt.Sprintf("%s:= %s", cond.Field, escapeLogValue(cond.Values[0]))
		} else {
			valueConditions := make([]string, 0, len(cond.Values))
			for _, val := range cond.Values {
				valueConditions = append(valueConditions, fmt.Sprintf("%s:= %s", cond.Field, escapeLogValue(val)))
			}
			result = "(" + strings.Join(valueConditions, " OR ") + ")"
		}

	case rule.NEQ: // 不等于
		if len(cond.Values) == 1 {
			result = fmt.Sprintf("NOT %s:= %s", cond.Field, escapeLogValue(cond.Values[0]))
		} else {
			// 多个值都不等于，使用 AND 关系
			valueConditions := make([]string, 0, len(cond.Values))
			for _, val := range cond.Values {
				valueConditions = append(valueConditions, fmt.Sprintf("NOT %s:= %s", cond.Field, escapeLogValue(val)))
			}
			result = "(" + strings.Join(valueConditions, " AND ") + ")"
		}

	case rule.Prefix: // 前缀匹配 (不支持多值)
		if len(cond.Values) > 1 {
			return "", fmt.Errorf("prefix operator only supports single value")
		}
		result = fmt.Sprintf("%s:%s*", cond.Field, escapeLogValue(cond.Values[0]))

	case rule.Suffix: // 后缀匹配 (不支持多值)
		if len(cond.Values) > 1 {
			return "", fmt.Errorf("suffix operator only supports single value")
		}
		result = fmt.Sprintf("%s:*%s", cond.Field, escapeLogValue(cond.Values[0]))

	case rule.Include: // 包含
		if len(cond.Values) == 1 {
			result = fmt.Sprintf("%s:*%s*", cond.Field, escapeLogValue(cond.Values[0]))
		} else {
			valueConditions := make([]string, 0, len(cond.Values))
			for _, val := range cond.Values {
				valueConditions = append(valueConditions, fmt.Sprintf("%s:*%s*", cond.Field, escapeLogValue(val)))
			}
			result = "(" + strings.Join(valueConditions, " OR ") + ")"
		}

	case rule.NotInclude: // 不包含
		if len(cond.Values) == 1 {
			result = fmt.Sprintf("NOT %s:*%s*", cond.Field, escapeLogValue(cond.Values[0]))
		} else {
			valueConditions := make([]string, 0, len(cond.Values))
			for _, val := range cond.Values {
				valueConditions = append(valueConditions, fmt.Sprintf("NOT %s:*%s*", cond.Field, escapeLogValue(val)))
			}
			result = "(" + strings.Join(valueConditions, " AND ") + ")"
		}

	case rule.Exist: // 字段存在
		result = fmt.Sprintf("%s:*", cond.Field)

	case rule.NotExist: // 字段不存在
		result = fmt.Sprintf("NOT %s:*", cond.Field)

	case rule.Empty: // 字段为空
		result = fmt.Sprintf("%s:\"\"", cond.Field)

	default:
		return "", fmt.Errorf("unsupported operator: %s", cond.Op)
	}

	return result, nil
}

func GetHostsQuery(queries []HostQuery) []map[string]interface{} {
	var query []map[string]interface{}
	for _, q := range queries {
		m := make(map[string]interface{})
		switch q.Key {
		case "group_ids":
			ids := ParseInt64(q.Values)
			if q.Op == "==" {
				m["group_id in (?)"] = ids
			} else {
				m["group_id not in (?)"] = ids
			}
		case "tags":
			lst := []string{}
			for _, v := range q.Values {
				if v == nil {
					continue
				}
				lst = append(lst, v.(string))
			}
			if q.Op == "==" {
				blank := " "
				for _, tag := range lst {
					m["tags like ?"+blank] = "%" + tag + "%"
					blank += " "
				}
			} else {
				blank := " "
				for _, tag := range lst {
					m["tags not like ?"+blank] = "%" + tag + "%"
					blank += " "
				}
			}
		case "hosts":
			lst := []string{}
			for _, v := range q.Values {
				if v == nil {
					continue
				}
				lst = append(lst, v.(string))
			}
			if q.Op == "==" {
				m["ident in (?)"] = lst
			} else if q.Op == "!=" {
				m["ident not in (?)"] = lst
			} else if q.Op == "=~" {
				blank := " "
				for _, host := range lst {
					m["ident like ?"+blank] = strings.ReplaceAll(host, "*", "%")
					blank += " "
				}
			} else if q.Op == "!~" {
				blank := " "
				for _, host := range lst {
					m["ident not like ?"+blank] = strings.ReplaceAll(host, "*", "%")
					blank += " "
				}
			}
		}
		query = append(query, m)
	}
	return query
}

func ParseInt64(values []interface{}) []int64 {
	b, _ := json.Marshal(values)
	var ret []int64
	json.Unmarshal(b, &ret)
	return ret
}

type HostQuery struct {
	Key    string        `json:"key"`
	Op     string        `json:"op"`
	Values []interface{} `json:"values"`
}

func Str2Int(arr []string) []int64 {
	var ret []int64
	for _, v := range arr {
		i, _ := strconv.ParseInt(v, 10, 64)
		ret = append(ret, i)
	}
	return ret
}

func (ar *AlertRule) TableName() string {
	return "alert_rule"
}

func (ar *AlertRule) Verify() error {
	if ar.GroupId < 0 {
		return fmt.Errorf("GroupId(%d) invalid", ar.GroupId)
	}

	if IsAllDatasource(ar.DatasourceIdsJson) {
		ar.DatasourceIdsJson = []int64{0}
	}

	if str.Dangerous(ar.Name) {
		return errors.New("Name has invalid characters")
	}

	if ar.Name == "" {
		return errors.New("name is blank")
	}

	if ar.Prod == "" {
		ar.Prod = METRIC
	}

	if ar.Cate == "" {
		ar.Cate = PROMETHEUS
	}

	if ar.RuleConfig == "" {
		return errors.New("rule_config is blank")
	}

	if ar.PromEvalInterval <= 0 {
		ar.PromEvalInterval = 15
	}

	// check in front-end
	// if _, err := parser.ParseExpr(ar.PromQl); err != nil {
	// 	return errors.New("prom_ql parse error: %")
	// }

	ar.AppendTags = strings.TrimSpace(ar.AppendTags)
	arr := strings.Fields(ar.AppendTags)
	for i := 0; i < len(arr); i++ {
		if len(strings.Split(arr[i], "=")) != 2 {
			return fmt.Errorf("AppendTags(%s) invalid", arr[i])
		}
	}

	gids := strings.Fields(ar.NotifyGroups)
	for i := 0; i < len(gids); i++ {
		if _, err := strconv.ParseInt(gids[i], 10, 64); err != nil {
			return fmt.Errorf("NotifyGroups(%s) invalid", ar.NotifyGroups)
		}
	}

	// 不能同时设置通知模版和通知模版脚本
	if ar.NotifyTemplateId > 0 && ar.NotifyTransformRule != "" {
		return errors.New("Both template id and template content are set")
	}

	// 如果携带target字段，要检查配置的条件是否包含当前条件
	if err := ar.checkRuleTarget(); err != nil {
		return err
	}

	return nil
}

func (ar *AlertRule) Add(ctx *ctx.Context) error {
	if err := ar.Verify(); err != nil {
		return err
	}

	exists, err := AlertRuleExists(ctx, 0, ar.GroupId, ar.DatasourceIdsJson, ar.Name, ar.TargetId)
	if err != nil {
		return err
	}

	if exists {
		return errors.New("AlertRule already exists")
	}

	now := time.Now().Unix()
	ar.CreateAt = now
	ar.UpdateAt = now

	err = Insert(ctx, ar)
	if err != nil {
		logger.Errorf("insert alert rule failed, err = %v", err)
		return err
	}
	// 插入到ES
	if err = UpdateToES(ctx, ar.Id); err != nil {
		logger.Errorf("update to es failed, id = %d, err = %v", ar.Id, err)
		return err
	}
	return err
}

func (ar *AlertRule) Update(ctx *ctx.Context, arf AlertRule) error {
	if ar.Name != arf.Name {
		exists, err := AlertRuleExists(ctx, ar.Id, ar.GroupId, ar.DatasourceIdsJson, arf.Name, ar.TargetId)
		if err != nil {
			return err
		}

		if exists {
			return errors.New("AlertRule already exists")
		}
	}

	err := arf.FE2DB(ctx)
	if err != nil {
		return err
	}

	arf.Id = ar.Id
	arf.GroupId = ar.GroupId
	arf.CreateAt = ar.CreateAt
	arf.CreateBy = ar.CreateBy
	arf.UpdateAt = time.Now().Unix()

	// 从数据拿旧数据
	var exists []AlertRule
	existErr := DB(ctx).Where("id = ?", ar.Id).Find(&exists).Error
	logger.Debugf("existErr = %v, exists = %v", existErr, exists)
	if existErr != nil {
		logger.Debugf("has existErr = %v", existErr)
		return existErr
	}
	// 用数据库的值替换未填的值
	if len(exists) > 0 {
		rule := exists[0]
		if len(arf.DatasourceIds) == 0 {
			arf.DatasourceIds = rule.DatasourceIds
		}
		if arf.Severity == 0 {
			arf.Severity = rule.Severity
		}
		if arf.NotifyRecovered == 0 {
			arf.NotifyRecovered = rule.NotifyRecovered
		}
		if arf.NotifyRepeatStep == 0 {
			arf.NotifyRepeatStep = rule.NotifyRepeatStep
		}
		if len(arf.Annotations) == 0 || arf.Annotations == "{}" {
			arf.Annotations = rule.Annotations
		}
		if len(arf.Cluster) == 0 || arf.Cluster == "" {
			arf.Cluster = rule.Cluster
		}
		if arf.RecoverDuration == 0 {
			arf.RecoverDuration = rule.RecoverDuration
		}
		if len(arf.BizExtJson) == 0 {
			arf.BizExtJson = rule.BizExtJson
		}
		if len(arf.Callbacks) == 0 {
			arf.Callbacks = rule.Callbacks
		}
		// 不允许修改source
		arf.Source = rule.Source
		arf.RuleType = rule.RuleType
		arf.TargetId = rule.TargetId
	}
	// TODO 写死开启恢复通知
	arf.NotifyRecovered = 1
	err = arf.Verify()
	if err != nil {
		return err
	}
	err = DB(ctx).Model(ar).Select("*").Updates(arf).Error
	if err != nil {
		return err
	}
	// 插入到ES
	if err = UpdateToES(ctx, ar.Id); err != nil {
		logger.Errorf("updateToES err: %v", err)
		return err
	}
	return err
}

// AlertRuleUpdateGroupByTargetId 根据 target_id 批量把告警规则迁移到新的业务组，
func AlertRuleUpdateGroupByTargetId(ctx *ctx.Context, targetId string, groupId int64, updateBy string) error {
	var ruleIds []int64
	if err := DB(ctx).Model(&AlertRule{}).
		Where("target_id = ?", targetId).
		Pluck("id", &ruleIds).Error; err != nil {
		return err
	}

	if len(ruleIds) == 0 {
		return nil
	}

	// 批量更新 MySQL
	if err := DB(ctx).Model(&AlertRule{}).
		Where("id in (?)", ruleIds).
		Updates(map[string]interface{}{
			"group_id":  groupId,
			"update_by": updateBy,
			"update_at": time.Now().Unix(),
		}).Error; err != nil {
		return err
	}

	// 并发同步到 ES
	BatchUpdateToES(ctx, ruleIds)

	return nil
}

// BatchUpdateToES 按照ruleId维度，批量同步到 ES：
func BatchUpdateToES(ctx *ctx.Context, ruleIds []int64) {
	if len(ruleIds) == 0 {
		return
	}

	const maxConcurrency = 10
	sem := make(chan struct{}, maxConcurrency)
	var wg sync.WaitGroup

	// safeUpdateToES 封装单条规则的 ES 同步：
	// 1. 自动释放令牌
	// 2. 自动 recover panic，避免拖垮进程
	// 3. 统一错误日志
	safeUpdateToES := func(ruleId int64) {
		defer wg.Done()
		defer func() { <-sem }()
		defer func() {
			if r := recover(); r != nil {
				logger.Errorf("BatchUpdateToES panic, rule_id: %d, panic: %v, stack: %s",
					ruleId, r, debug.Stack())
			}
		}()
		if err := UpdateToES(ctx, ruleId); err != nil {
			logger.Errorf("BatchUpdateToES failed, rule_id: %d, err: %v", ruleId, err)
		}
	}

	for _, id := range ruleIds {
		wg.Add(1)
		sem <- struct{}{} // 获取令牌
		go safeUpdateToES(id)
	}
	wg.Wait()
}

func (ar *AlertRule) UpdateColumn(ctx *ctx.Context, column string, value interface{}) error {
	if value == nil {
		return nil
	}

	if column == "datasource_ids" {
		b, err := json.Marshal(value)
		if err != nil {
			return err
		}
		return doUpdateColumn(ctx, ar, column, string(b))
	}

	if column == "severity" {
		severity := int(value.(float64))
		if ar.Cate == PROMETHEUS {
			var ruleConfig PromRuleConfig
			err := json.Unmarshal([]byte(ar.RuleConfig), &ruleConfig)
			if err != nil {
				return err
			}

			if len(ruleConfig.Queries) < 1 {
				ruleConfig.Severity = severity
				b, err := json.Marshal(ruleConfig)
				if err != nil {
					return err
				}
				return doUpdateColumn(ctx, ar, "rule_config", string(b))
			}

			if len(ruleConfig.Queries) != 1 {
				return nil
			}

			ruleConfig.Queries[0].Severity = severity
			b, err := json.Marshal(ruleConfig)
			if err != nil {
				return err
			}
			return doUpdateColumn(ctx, ar, "rule_config", string(b))
		} else if ar.Cate == HOST {
			var ruleConfig HostRuleConfig
			err := json.Unmarshal([]byte(ar.RuleConfig), &ruleConfig)
			if err != nil {
				return err
			}

			if len(ruleConfig.Triggers) != 1 {
				return nil
			}

			ruleConfig.Triggers[0].Severity = severity

			b, err := json.Marshal(ruleConfig)
			if err != nil {
				return err
			}
			return doUpdateColumn(ctx, ar, "rule_config", string(b))
		} else {
			var ruleConfig RuleQuery
			err := json.Unmarshal([]byte(ar.RuleConfig), &ruleConfig)
			if err != nil {
				return err
			}

			if len(ruleConfig.Triggers) != 1 {
				return nil
			}

			ruleConfig.Triggers[0].Severity = severity
			b, err := json.Marshal(ruleConfig)
			if err != nil {
				return err
			}
			return doUpdateColumn(ctx, ar, "rule_config", string(b))
		}
	}

	if column == "runbook_url" {
		url := value.(string)

		err := json.Unmarshal([]byte(ar.Annotations), &ar.AnnotationsJSON)
		if err != nil {
			return err
		}

		if ar.AnnotationsJSON == nil {
			ar.AnnotationsJSON = make(map[string]string)
		}

		ar.AnnotationsJSON["runbook_url"] = url

		b, err := json.Marshal(ar.AnnotationsJSON)
		if err != nil {
			return err
		}
		return doUpdateColumn(ctx, ar, "annotations", string(b))
	}
	return doUpdateColumn(ctx, ar, column, value)
}

func (ar *AlertRule) UpdateFieldsMap(ctx *ctx.Context, fields map[string]interface{}) error {
	// 同步到ES
	err := DB(ctx).Model(ar).Updates(fields).Error
	if err != nil {
		return err
	}
	if err = UpdateToES(ctx, ar.Id); err != nil {
		logger.Errorf("update to es failed, rule_id: %d, err: %v", ar.Id, err)
		return err
	}
	return err
}

// for v5 rule
func (ar *AlertRule) FillDatasourceIds() error {
	if ar.DatasourceIds != "" {
		json.Unmarshal([]byte(ar.DatasourceIds), &ar.DatasourceIdsJson)
		return nil
	}
	return nil
}

// TODO 告警级别
func (ar *AlertRule) FillSeverities() error {
	if ar.RuleConfig != "" {
		if ar.Cate == PROMETHEUS || ar.Cate == LOKI {
			var rule PromRuleConfig
			if err := json.Unmarshal([]byte(ar.RuleConfig), &rule); err != nil {
				return err
			}

			if len(rule.Queries) == 0 {
				ar.Severities = append(ar.Severities, rule.Severity)
				return nil
			}

			for i := range rule.Queries {
				ar.Severities = append(ar.Severities, rule.Queries[i].Severity)
			}
		} else {
			var rule HostRuleConfig
			if err := json.Unmarshal([]byte(ar.RuleConfig), &rule); err != nil {
				return err
			}
			for i := range rule.Triggers {
				ar.Severities = append(ar.Severities, rule.Triggers[i].Severity)
			}
		}
	}
	return nil
}

// TODO
func (ar *AlertRule) FillNotifyGroups(ctx *ctx.Context, cache map[int64]*UserGroup) error {
	// some user-group already deleted ?
	count := len(ar.NotifyGroupsJSON)
	if count == 0 {
		ar.NotifyGroupsObj = []UserGroup{}
		return nil
	}

	exists := make([]string, 0, count)
	delete := false
	for i := range ar.NotifyGroupsJSON {
		id, _ := strconv.ParseInt(ar.NotifyGroupsJSON[i], 10, 64)

		ug, has := cache[id]
		if has {
			exists = append(exists, ar.NotifyGroupsJSON[i])
			ar.NotifyGroupsObj = append(ar.NotifyGroupsObj, *ug)
			continue
		}

		ug, err := UserGroupGetById(ctx, id)
		if err != nil {
			return err
		}

		if ug == nil {
			delete = true
		} else {
			exists = append(exists, ar.NotifyGroupsJSON[i])
			ar.NotifyGroupsObj = append(ar.NotifyGroupsObj, *ug)
			cache[id] = ug
		}
	}

	if delete {
		// some user-group already deleted
		ar.NotifyGroupsJSON = exists
		ar.NotifyGroups = strings.Join(exists, " ")
		DB(ctx).Model(ar).Update("notify_groups", ar.NotifyGroups)
	}

	return nil
}

// 填充分派规则的用户信息
func (ar *AlertRule) FillNotifyUsers(ctx *ctx.Context) error {
	// 没有数据return
	count := len(ar.NotifyUsersJson)
	if count == 0 {
		ar.NotifyUsersObj = []User{}
		return nil
	}
	// 从数据中获取用户信息
	exists := make([]string, 0, count)

	var userIds []int64
	for i := range ar.NotifyUsersJson {
		id, _ := strconv.ParseInt(ar.NotifyUsersJson[i], 10, 64)
		userIds = append(userIds, id)
	}
	users, err := UserGetsByIds(ctx, userIds)
	if err != nil {
		return err
	}

	userMap := make(map[int64]User)
	for _, user := range users {
		userMap[user.Id] = user
	}
	// 组装用户信息
	delete := false
	for i := range ar.NotifyUsersJson {
		id, _ := strconv.ParseInt(ar.NotifyUsersJson[i], 10, 64)
		// 缓存map中获取
		user, has := userMap[id]
		if has {
			exists = append(exists, ar.NotifyUsersJson[i])
			ar.NotifyUsersObj = append(ar.NotifyUsersObj, user)
			continue
		}
		delete = true
	}
	// 用户若是找不到,则从告警分派中删除该用户
	if delete {
		ar.NotifyUsers = strings.Join(exists, " ")
		DB(ctx).Model(ar).Update("notify_users", ar.NotifyUsers)
	}
	return nil
}

func (ar *AlertRule) FE2DB(ctx *ctx.Context) error {

	if len(ar.Prod) == 0 {
		ar.Prod = METRIC
	}

	if ar.Prod == METRIC {
		// 通过模板、图形界面编辑prom ql
		promQLBuilderJson := ar.PromQLBuilderJson

		// promql_template 类型构造promql
		if promQLBuilderJson != nil && len(promQLBuilderJson.MetricSelects) > 0 {
			b, err := json.Marshal(promQLBuilderJson)
			if err != nil {
				logger.Errorf("marshal prom ql builder err:%v", err)
				return err
			}
			ar.PromQLBuilder = string(b)
			// 通过模板、图形界面编辑prom ql
			// 生成prome ql
			ql, err := promQLBuilderJson.GenPromQL(ctx)
			if err != nil {
				logger.Errorf("gen prom ql err:%v", err)
				return err
			}
			query := PromQuery{
				PromQl:   ql,
				Severity: promQLBuilderJson.Severity,
			}
			ar.RuleConfigJson = PromRuleConfig{
				Queries: []PromQuery{query},
			}
		} else if ar.RuleType == PROMQL_METRIC_GROUP && ar.MetricAlertRuleBuilder != nil {
			// promql_metric_group 类型构造promql
			if err := ar.MetricGroupBuilder2DB(ctx); err != nil {
				return err
			}
		}
	} else if ar.Prod == ERR_LOG {
		if ar.LogAlertRuleBuilder != nil {
			if len(ar.LogAlertRuleBuilder.Conditions) == 0 {
				return errors.New("条件不能为空")
			}

			// 使用 GenerateLogQL 生成日志查询语法
			ql, err := ar.LogAlertRuleBuilder.GenerateLogQL()
			if err != nil {
				logger.Errorf("generate log ql failed: %v", err)
				return err
			}
			logger.Infof("generate log ql: %s", ql)

			query := LogAlertRuleCondition{
				Conditions:    ar.LogAlertRuleBuilder.Conditions,
				GroupBy:       ar.LogAlertRuleBuilder.GroupBy,
				WindowMinutes: ar.LogAlertRuleBuilder.WindowMinutes,
				Comparator:    ar.LogAlertRuleBuilder.Comparator,
				Threshold:     ar.LogAlertRuleBuilder.Threshold,
			}

			// _time:3m service.name: gateway-service AND service.namespace: uat AND severity: ERROR | stats by (service.name) count() as hitlogs | filter hitlogs:> 0
			ar.RuleConfigJson = LogAlarmRuleConfig{
				RuleCondition:  query,
				LogQL:          ql,
				Severity:       ar.Severity,
				FetchSampleLog: true, // default
			}
			builderJson, err := json.Marshal(ar.LogAlertRuleBuilder)
			if err != nil {
				return err
			}
			ar.LogAlertRuleJson = string(builderJson)
		}
	}

	if len(ar.EnableStimesJSON) > 0 {
		ar.EnableStime = strings.Join(ar.EnableStimesJSON, " ")
		ar.EnableEtime = strings.Join(ar.EnableEtimesJSON, " ")
	} else {
		ar.EnableStime = ar.EnableStimeJSON
		ar.EnableEtime = ar.EnableEtimeJSON
	}

	if len(ar.EnableDaysOfWeeksJSON) > 0 {
		for i := 0; i < len(ar.EnableDaysOfWeeksJSON); i++ {
			if len(ar.EnableDaysOfWeeksJSON) == 1 {
				ar.EnableDaysOfWeek = strings.Join(ar.EnableDaysOfWeeksJSON[i], " ")
			} else {
				if i == len(ar.EnableDaysOfWeeksJSON)-1 {
					ar.EnableDaysOfWeek += strings.Join(ar.EnableDaysOfWeeksJSON[i], " ")
				} else {
					ar.EnableDaysOfWeek += strings.Join(ar.EnableDaysOfWeeksJSON[i], " ") + ";"
				}
			}
		}
	} else {
		ar.EnableDaysOfWeek = strings.Join(ar.EnableDaysOfWeekJSON, " ")
	}

	// 用户转换
	if len(ar.NotifyUsersJson) == 0 && len(ar.NotifyUsersName) > 0 {
		users, err := UserGetsByNames(ctx, ar.NotifyUsersName)
		if err != nil {
			logger.Errorf("get users by names err :%v", err)
			return fmt.Errorf("get users by names err :%v", err)
		}
		dbUserMap := make(map[string]int)
		var notifyUserId []string
		for _, user := range users {
			dbUserMap[user.Username] = 1
			notifyUserId = append(notifyUserId, strconv.FormatInt(user.Id, 10))
		}
		var notExistUser []string
		for _, userName := range ar.NotifyUsersName {
			if _, exist := dbUserMap[userName]; !exist {
				notExistUser = append(notExistUser, userName)
			}
		}
		if len(notExistUser) > 0 {
			err := fmt.Sprintf("notify user %s not exist", strings.Join(notExistUser, ","))
			logger.Errorf(err)
			return fmt.Errorf(err)
		}
		ar.NotifyUsersJson = notifyUserId
	}

	ar.NotifyChannels = strings.Join(ar.NotifyChannelsJSON, " ")
	ar.NotifyGroups = strings.Join(ar.NotifyGroupsJSON, " ")
	ar.NotifyUsers = strings.Join(ar.NotifyUsersJson, " ")
	ar.Callbacks = strings.Join(ar.CallbacksJSON, " ")
	ar.AppendTags = strings.Join(ar.AppendTagsJSON, " ")
	algoParamsByte, err := json.Marshal(ar.AlgoParamsJson)
	if err != nil {
		return fmt.Errorf("marshal algo_params err:%v", err)
	}
	ar.AlgoParams = string(algoParamsByte)

	if len(ar.DatasourceIdsJson) > 0 {
		idsByte, err := json.Marshal(ar.DatasourceIdsJson)
		if err != nil {
			return fmt.Errorf("marshal datasource_ids err:%v", err)
		}
		ar.DatasourceIds = string(idsByte)
	}

	if ar.RuleConfigJson == nil {
		query := PromQuery{
			PromQl:   ar.PromQl,
			Severity: ar.Severity,
		}
		ar.RuleConfigJson = PromRuleConfig{
			Queries: []PromQuery{query},
		}
	}

	// json.Marshal  RuleConfigJson
	if ar.RuleConfigJson != nil {
		b, err := json.Marshal(ar.RuleConfigJson)
		if err != nil {
			return fmt.Errorf("marshal rule_config err:%v", err)
		}
		ar.RuleConfig = string(b)
		ar.PromQl = ""
	}

	if ar.AnnotationsJSON != nil {
		b, err := json.Marshal(ar.AnnotationsJSON)
		if err != nil {
			return fmt.Errorf("marshal annotations err:%v", err)
		}
		ar.Annotations = string(b)
	}

	if ar.ExtraConfigJSON != nil {
		b, err := json.Marshal(ar.ExtraConfigJSON)
		if err != nil {
			return fmt.Errorf("marshal extra_config err:%v", err)
		}
		ar.ExtraConfig = string(b)
	}

	if len(ar.EnableDaysOfWeek) == 0 {
		ar.EnableDaysOfWeek = "0 1 2 3 4 5 6"
	}

	if len(ar.EnableStime) == 0 {
		ar.EnableStime = "00:00"
	}

	if len(ar.EnableEtime) == 0 {
		ar.EnableEtime = "00:00"
	}

	if len(ar.Annotations) == 0 {
		ar.Annotations = "{}"
	}

	// 校验分派逻辑
	if !ar.EnableDispatchStrategy && ar.DispatchStrategyId == 0 && len(ar.NotifyUsersJson) == 0 && len(ar.NotifyGroupsJSON) == 0 {
		return fmt.Errorf("分派配置的个人、团队、是否启用分派策略不能都为空")
	}

	// 检测时间转换
	if ar.PromForTriggerTimes > 0 {
		ar.PromForDuration = GetPromForDurationFromTriggerTimes(ar.PromForTriggerTimes, ar.PromEvalInterval)
	}

	return nil
}

func (ar *AlertRule) DB2FE() error {
	ar.EnableStimesJSON = strings.Fields(ar.EnableStime)
	ar.EnableEtimesJSON = strings.Fields(ar.EnableEtime)
	if len(ar.EnableEtimesJSON) > 0 {
		ar.EnableStimeJSON = ar.EnableStimesJSON[0]
		ar.EnableEtimeJSON = ar.EnableEtimesJSON[0]
	}

	cache := strings.Split(ar.EnableDaysOfWeek, ";")
	for i := 0; i < len(cache); i++ {
		ar.EnableDaysOfWeeksJSON = append(ar.EnableDaysOfWeeksJSON, strings.Fields(cache[i]))
	}
	if len(ar.EnableDaysOfWeeksJSON) > 0 {
		ar.EnableDaysOfWeekJSON = ar.EnableDaysOfWeeksJSON[0]
	}

	ar.NotifyChannelsJSON = strings.Fields(ar.NotifyChannels)
	ar.NotifyGroupsJSON = strings.Fields(ar.NotifyGroups)
	ar.NotifyUsersJson = strings.Fields(ar.NotifyUsers)
	ar.CallbacksJSON = strings.Fields(ar.Callbacks)
	ar.AppendTagsJSON = strings.Fields(ar.AppendTags)
	json.Unmarshal([]byte(ar.AlgoParams), &ar.AlgoParamsJson)
	json.Unmarshal([]byte(ar.RuleConfig), &ar.RuleConfigJson)
	json.Unmarshal([]byte(ar.Annotations), &ar.AnnotationsJSON)
	json.Unmarshal([]byte(ar.ExtraConfig), &ar.ExtraConfigJSON)
	json.Unmarshal([]byte(ar.PromQLBuilder), &ar.PromQLBuilderJson)
	json.Unmarshal([]byte(ar.MetricAlertRuleBuilderJson), &ar.MetricAlertRuleBuilder)
	ar.PromForTriggerTimes = GetPromForTriggerTimes(ar.PromForDuration, ar.PromEvalInterval)
	json.Unmarshal([]byte(ar.LogAlertRuleJson), &ar.LogAlertRuleBuilder)

	err := ar.FillDatasourceIds()
	return err
}

func AlertRuleDels(ctx *ctx.Context, ids []int64, bgid ...int64) error {
	for i := 0; i < len(ids); i++ {
		session := DB(ctx).Where("id = ?", ids[i])
		if len(bgid) > 0 {
			session = session.Where("group_id = ?", bgid[0])
		}
		ret := session.Delete(&AlertRule{})
		if ret.Error != nil {
			return ret.Error
		}

		// 说明确实删掉了，把相关的活跃告警也删了，这些告警永远都不会恢复了，而且策略都没了，说明没人关心了
		if ret.RowsAffected > 0 {
			DB(ctx).Where("rule_id = ?", ids[i]).Delete(new(AlertCurEvent))
			DB(ctx).Where("alert_rule_id = ?", ids[i]).Delete(new(AlertRuleRelateDashboard))
		}
		// 同步到es
		err := UpdateToES(ctx, ids[i])
		if err != nil {
			logger.Errorf("update to es err:%v", err)
			return err
		}
	}

	return nil
}

func AlertRuleExists(ctx *ctx.Context, id, groupId int64, datasourceIds []int64, name, targetId string) (bool, error) {

	var session *gorm.DB
	if targetId != "" {
		session = DB(ctx).Where("id <> ? and group_id = ? and name = ? and target_id = ?", id, groupId, name, targetId)
	} else {
		session = DB(ctx).Where("id <> ? and group_id = ? and name = ?", id, groupId, name)
	}

	var lst []AlertRule
	err := session.Find(&lst).Error
	if err != nil {
		return false, err
	}
	if len(lst) == 0 {
		return false, nil
	}

	// match cluster
	for _, r := range lst {
		r.FillDatasourceIds()
		for _, id := range r.DatasourceIdsJson {
			if MatchDatasource(datasourceIds, id) {
				return true, nil
			}
		}
	}
	return false, nil
}

func AlertRuleGets(ctx *ctx.Context, groupId int64) ([]AlertRule, error) {
	session := DB(ctx).Where("group_id=?", groupId).Order("name")

	var lst []AlertRule
	err := session.Find(&lst).Error
	if err == nil {
		for i := 0; i < len(lst); i++ {
			lst[i].DB2FE()
		}
	}

	return lst, err
}

func AlertRuleGetsByBGIds(ctx *ctx.Context, bgids []int64) ([]AlertRule, error) {
	session := DB(ctx).Where("group_id in (?)", bgids).Order("name")

	var lst []AlertRule
	err := session.Find(&lst).Error
	if err == nil {
		for i := 0; i < len(lst); i++ {
			lst[i].DB2FE()
		}
	}
	return lst, err
}

func AlertRuleGetsAll(ctx *ctx.Context) ([]*AlertRule, error) {
	metricGroupAlertRules := make([]*AlertRule, 0)
	timeStart := time.Now().Unix()
	if !ctx.IsCenter {
		lst, err := poster.GetByUrls[[]*AlertRule](ctx, "/v1/n9e/alert-rules?disabled=0")
		if err != nil {
			return nil, err
		}
		for i := 0; i < len(lst); i++ {
			// 指标组类型规则：RuleConfig 已由中心节点计算并落库，通过 API 返回，
			// 这里直接沿用即可，不再重复调用下游 gen QL 接口。
			if lst[i].IsMetricGroupCorrectRule() {
				continue
			}
			lst[i].FE2DB(ctx)
		}
		return lst, err
	}

	session := DB(ctx).Where("disabled = ?", 0)

	var lst []*AlertRule
	err := session.Find(&lst).Error
	if err != nil {
		return lst, err
	}

	if len(lst) == 0 {
		return lst, nil
	}

	// 收集需要生成 promql 的指标组类型规则，同时收集所有依赖的 metricId 用于批量查询 update_at
	relatedMetricIDSet := make(map[int64]struct{})
	for i := 0; i < len(lst); i++ {
		lst[i].DB2FE()
		if lst[i].IsMetricGroupCorrectRule() {
			metricGroupAlertRules = append(metricGroupAlertRules, lst[i])
			for _, mid := range lst[i].GetRelateMetricIds() {
				relatedMetricIDSet[mid] = struct{}{}
			}
		}
	}

	// 一次性拿到所有依赖指标的 update_at，避免每条规则单独查询
	relatedMetricIDs := make([]int64, 0, len(relatedMetricIDSet))
	for id := range relatedMetricIDSet {
		relatedMetricIDs = append(relatedMetricIDs, id)
	}
	metricUpdateAtMap, mErr := MetricRegistryUpdateAtMap(ctx, relatedMetricIDs)
	if mErr != nil {
		// 出错时降级：不使用增量判断，走全量重算逻辑（等同于旧行为）
		logger.Warningf("query metric registry update_at map failed, fallback to full rebuild: %v", mErr)
		metricUpdateAtMap = nil
	}

	// 记录本轮活跃的规则 id，用于清理已经删除/禁用规则的 snapshot
	activeRuleIDs := make(map[int64]struct{}, len(metricGroupAlertRules))
	for _, r := range metricGroupAlertRules {
		activeRuleIDs[r.Id] = struct{}{}
	}
	cleanupMetricGroupQLSnapshots(activeRuleIDs)

	// 生成最新指标组 promql
	// 每条规则并发处理，共有 4 种处理路径，具体见 processMetricGroupRule
	var wg sync.WaitGroup
	var reusedCount, trustedDBCount, rebuiltCount, degradedCount, failedCount int64
	for _, ar := range metricGroupAlertRules {
		wg.Add(1)
		go func(ar *AlertRule) {
			defer wg.Done()
			processMetricGroupRule(ctx, ar, metricUpdateAtMap,
				&reusedCount, &trustedDBCount, &rebuiltCount, &degradedCount, &failedCount)
		}(ar)
	}
	wg.Wait()

	logger.Debugf("gen last metric group ql success, cost:%d ms, total:%d, reused:%d, trustedDB:%d, rebuilt:%d, degraded:%d, failed:%d",
		time.Now().Unix()-timeStart, len(metricGroupAlertRules),
		reusedCount, trustedDBCount, rebuiltCount, degradedCount, failedCount)

	return lst, nil
}

func AlertRulesGetsBy(ctx *ctx.Context, prods []string, query, algorithm, cluster string, cates []string, disabled int, groupId int, ids []int, note string) ([]*AlertRule, error) {
	session := DB(ctx)

	if len(ids) > 0 {
		session = session.Where(" id in (?) ", ids)
	}

	if len(prods) > 0 {
		session = session.Where("prod in (?)", prods)
	}

	if query != "" {
		arr := strings.Fields(query)
		for i := 0; i < len(arr); i++ {
			qarg := "%" + arr[i] + "%"
			session = session.Where("append_tags like ?", qarg)
		}
	}

	if algorithm != "" {
		session = session.Where("algorithm = ?", algorithm)
	}

	if cluster != "" {
		session = session.Where("cluster like ?", "%"+cluster+"%")
	}

	if len(cates) != 0 {
		session = session.Where("cate in (?)", cates)
	}

	if disabled != -1 {
		session = session.Where("disabled = ?", disabled)
	}

	if groupId != -1 {
		session = session.Where("group_id = ?", groupId)
	}

	if len(note) > 0 {
		session = session.Where("note = ?", note)
	}

	var lst []*AlertRule
	err := session.Find(&lst).Error
	if err == nil {
		for i := 0; i < len(lst); i++ {
			lst[i].DB2FE()
		}
	}

	return lst, err
}

func AlertRuleGet(ctx *ctx.Context, where string, args ...interface{}) (*AlertRule, error) {
	var lst []*AlertRule
	err := DB(ctx).Where(where, args...).Find(&lst).Error
	if err != nil {
		return nil, err
	}

	if len(lst) == 0 {
		return nil, nil
	}

	lst[0].DB2FE()

	return lst[0], nil
}

func AlertRuleGetById(ctx *ctx.Context, id int64) (*AlertRule, error) {
	return AlertRuleGet(ctx, "id=?", id)
}

func AlertRuleGetName(ctx *ctx.Context, id int64) (string, error) {
	var names []string
	err := DB(ctx).Model(new(AlertRule)).Where("id = ?", id).Pluck("name", &names).Error
	if err != nil {
		return "", err
	}

	if len(names) == 0 {
		return "", nil
	}

	return names[0], nil
}

func AlertRuleStatistics(ctx *ctx.Context) (*Statistics, error) {
	if !ctx.IsCenter {
		s, err := poster.GetByUrls[*Statistics](ctx, "/v1/n9e/statistic?name=alert_rule")
		return s, err
	}

	// TODO 告警规则同步失败，可能存在告警标题不变，加个todo快速定位下
	session := DB(ctx).Model(&AlertRule{}).Select("count(*) as total", "max(update_at) as last_updated").Where("disabled = ?", 0)

	var stats []*Statistics
	err := session.Find(&stats).Error
	if err != nil {
		return nil, err
	}

	return stats[0], nil
}

// Metric Alert Rule
func (ar *AlertRule) IsPrometheusRule() bool {
	return ar.Prod == METRIC && ar.Cate == PROMETHEUS
}

// Logs Alert Rule
func (ar *AlertRule) IsLogRule() bool {
	return ar.Prod == ERR_LOG && ar.Cate == VLOGS
}

func (ar *AlertRule) IsLokiRule() bool {
	return ar.Prod == LOKI || ar.Cate == LOKI
}

func (ar *AlertRule) IsHostRule() bool {
	return ar.Prod == HOST
}

func (ar *AlertRule) IsTdengineRule() bool {
	return ar.Cate == TDENGINE
}

func (ar *AlertRule) GetRuleType() string {
	if ar.Prod == METRIC || ar.Prod == ERR_LOG {
		return ar.Cate
	}
	// TODO 直接返回 Prod 这是个什么 JB 逻辑
	return ar.Prod
}

func (ar *AlertRule) GenerateNewEvent(ctx *ctx.Context) *AlertCurEvent {
	event := &AlertCurEvent{}
	ar.UpdateEvent(event)
	return event
}

func (ar *AlertRule) UpdateEvent(event *AlertCurEvent) {
	if event == nil {
		return
	}

	event.GroupId = ar.GroupId
	event.Cate = ar.Cate
	event.RuleId = ar.Id
	event.RuleName = ar.Name
	event.RuleNote = ar.Note
	event.RuleProd = ar.Prod
	event.RuleAlgo = ar.Algorithm
	event.PromForDuration = ar.PromForDuration
	event.RuleConfig = ar.RuleConfig
	event.RuleConfigJson = ar.RuleConfigJson
	event.PromEvalInterval = ar.PromEvalInterval
	event.Callbacks = ar.Callbacks
	event.CallbacksJSON = ar.CallbacksJSON
	event.RunbookUrl = ar.RunbookUrl
	event.NotifyRecovered = ar.NotifyRecovered
	event.NotifyChannels = ar.NotifyChannels
	event.NotifyChannelsJSON = ar.NotifyChannelsJSON
	event.NotifyGroups = ar.NotifyGroups
	event.NotifyGroupsJSON = ar.NotifyGroupsJSON
	event.NotifyUsers = ar.NotifyUsers
	event.NotifyUsersJson = ar.NotifyUsersJson
	event.EnableDispatchStrategy = ar.EnableDispatchStrategy
	event.NotifyTemplateId = ar.NotifyTemplateId
	event.NotifyTransformRule = ar.NotifyTransformRule
}

func (ar *AlertRule) checkRuleTarget() error {
	if ar.TargetId == "" {
		return nil
	}

	targetLabelKey := "service_name"

	// 仅允许模版和指标组类型，sql类型的不允许
	if ar.RuleType == PROMQL_CUSTOM {
		return errors.New("自定义QL告警规则不支持绑定Target")
	}
	if ar.RuleType == PROMQL_METRIC_GROUP {
		if ar.MetricAlertRuleBuilder == nil || len(ar.MetricAlertRuleBuilder.LabelFilters) == 0 {
			return errors.New("纬度筛选条件为空")
		}
		countServiceName := 0
		for _, filter := range ar.MetricAlertRuleBuilder.LabelFilters {
			if filter.LabelKey != targetLabelKey {
				continue
			}
			countServiceName++
			if len(filter.Values) != 1 {
				return errors.New("Target告警规则仅允许存在唯一纬度值")
			}
			if filter.Values[0] != ar.TargetId {
				return errors.New("应用告警规则服务纬度值须为当前应用")
			}
		}
		if countServiceName != 1 {
			return errors.New("Target告警规则仅允许存在唯一Target纬度过滤")
		}
		return nil
	}
	if ar.RuleType == PROMQL_TEMPLATE {
		if ar.PromQLBuilderJson == nil || len(ar.PromQLBuilderJson.LabelFilters) == 0 {
			return errors.New("纬度筛选条件为空")
		}
		countServiceName := 0
		for _, filter := range ar.PromQLBuilderJson.LabelFilters {
			if filter.Key != TARGET_LABEL_KEY {
				continue
			}
			countServiceName++
			values := ChangeLabelFilterValue(filter.Value)
			if len(values) != 1 {
				return errors.New("Target告警规则仅允许存在唯一纬度值")
			}
			if values[0] != ar.TargetId {
				return errors.New("应用告警规则服务纬度值须为当前应用")
			}
		}
		if countServiceName != 1 {
			return errors.New("Target告警规则仅允许存在唯一Target纬度过滤")
		}
	}
	return nil
}

func (ar *AlertRule) FetchUpdateLabelFilterTargetId(ctx *ctx.Context) {
	ignoreTargetId := map[string]any{}

	if ar.RuleType == "" || ar.RuleType == PROMQL_CUSTOM {
		return
	}
	targetId := ""
	countServiceName := 0
	if ar.RuleType == PROMQL_TEMPLATE {
		if ar.PromQLBuilderJson == nil || len(ar.PromQLBuilderJson.LabelFilters) == 0 {
			return
		}
		for _, filter := range ar.PromQLBuilderJson.LabelFilters {
			if filter.Key != TARGET_LABEL_KEY {
				continue
			}
			values := ChangeLabelFilterValue(filter.Value)
			if len(values) != 1 {
				return
			}
			if _, exist := ignoreTargetId[values[0]]; exist {
				continue
			}
			countServiceName++
			if targetId == "" {
				targetId = values[0]
			}
		}
		if countServiceName == 1 && targetId != "" {
			ar.TargetId = targetId
		}
	} else if ar.RuleType == PROMQL_METRIC_GROUP {
		if ar.MetricAlertRuleBuilder == nil || len(ar.MetricAlertRuleBuilder.LabelFilters) == 0 {
			return
		}
		for _, filter := range ar.MetricAlertRuleBuilder.LabelFilters {
			if filter.LabelKey != TARGET_LABEL_KEY {
				continue
			}
			if len(filter.Values) != 1 {
				return
			}
			if _, exist := ignoreTargetId[filter.Values[0]]; exist {
				continue
			}
			countServiceName++
			if targetId == "" {
				targetId = filter.Values[0]
			}
		}
		if countServiceName == 1 && targetId != "" {
			ar.TargetId = targetId
		}
	}

	if ar.TargetId == "" {
		return
	}
	target, err := ObTargetGetByTargetId(ctx, ar.TargetId)
	if err != nil {
		logger.Error(err.Error())
		return
	}
	if target == nil {
		return
	}
	err = doUpdateColumn(ctx, ar, "target_id", ar.TargetId)
	if err != nil {
		logger.Error(err.Error())
		return
	}
}

func AlertRuleUpgradeToV6(ctx *ctx.Context, dsm map[string]Datasource) error {
	var lst []*AlertRule
	err := DB(ctx).Find(&lst).Error
	if err != nil {
		return err
	}

	for i := 0; i < len(lst); i++ {
		var ids []int64
		if lst[i].Cluster == "$all" {
			ids = append(ids, 0)
		} else {
			clusters := strings.Fields(lst[i].Cluster)
			for j := 0; j < len(clusters); j++ {
				if ds, exists := dsm[clusters[j]]; exists {
					ids = append(ids, ds.Id)
				}
			}
		}

		b, err := json.Marshal(ids)
		if err != nil {
			continue
		}
		lst[i].DatasourceIds = string(b)

		if lst[i].PromQl == "" {
			continue
		}

		ruleConfig := PromRuleConfig{
			Queries: []PromQuery{
				{
					PromQl:   lst[i].PromQl,
					Severity: lst[i].Severity,
				},
			},
		}
		b, _ = json.Marshal(ruleConfig)
		lst[i].RuleConfig = string(b)

		m := make(map[string]string)
		if lst[i].RunbookUrl != "" {
			m["runbook_url"] = lst[i].RunbookUrl

			b, err = json.Marshal(m)
			if err != nil {
				continue
			}

			lst[i].Annotations = string(b)
		}

		if lst[i].Prod == "" {
			lst[i].Prod = METRIC
		}

		if lst[i].Cate == "" {
			lst[i].Cate = PROMETHEUS
		}

		err = lst[i].UpdateFieldsMap(ctx, map[string]interface{}{
			"datasource_ids": lst[i].DatasourceIds,
			"annotations":    lst[i].Annotations,
			"rule_config":    lst[i].RuleConfig,
			"prod":           lst[i].Prod,
			"cate":           lst[i].Cate,
		})
		if err != nil {
			logger.Errorf("update alert rule:%d datasource ids failed, %v", lst[i].Id, err)
		}

	}
	return nil
}

func GetPromForTriggerTimes(duration int, interval int) int {
	if duration == 0 {
		return 1
	}

	times := duration / interval
	if times == 0 {
		return 1
	}

	return times
}
func GetPromForDurationFromTriggerTimes(triggerTimes int, interval int) int {
	return triggerTimes * interval
}

// 更新数据到ES
func UpdateToES(ctx *ctx.Context, id int64) error {
	if id <= 0 {
		return nil
	}
	ar, err := AlertRuleGetById(ctx, id)
	if err != nil {
		logger.Errorf("AlertRuleGetById failed, err: %v", err)
		return err
	}
	// 删除索引
	if ar == nil {
		ctx.EsClient.Index().
			Index(ctx.ApolloProperties.AlertRuleEsIndex).
			Id(strconv.FormatInt(id, 10)).
			Add()
		return nil
	}
	err = ar.DB2FE()
	if err != nil {
		logger.Errorf("AlertRule DB 2 FE failed, err: %v", err)
		return err
	}
	cache := make(map[int64]*UserGroup)
	ar.FillNotifyGroups(ctx, cache)
	ar.FillNotifyUsers(ctx)
	ar.FillSeverities()
	ar.FillPromQLBuilder(ctx)
	ar.FillMetricAlertRuleBuilder()
	b, err := json.Marshal(ar)
	if err != nil {
		logger.Errorf("json.Marshal failed, err: %v", err)
		return err
	}
	logger.Infof("sync to es rule: %v", string(b))
	ctx.EsClient.Index().
		Index(ctx.ApolloProperties.AlertRuleEsIndex).
		Id(strconv.FormatInt(id, 10)).
		BodyJson(string(b)).
		Add()
	return nil
}

// 填充PromQLBuilder
func (ar *AlertRule) FillPromQLBuilder(ctx *ctx.Context) error {
	builderJson := ar.PromQLBuilderJson
	if builderJson == nil || len(builderJson.MetricSelects) == 0 {
		return nil
	}
	lst, err := ListMetricAlias(ctx, builderJson.Category)
	if err != nil {
		return err
	}
	if len(lst) == 0 {
		return nil
	}
	// lst 转成map
	metricAliasMap := make(map[int64]*AlertMetricAlias)
	for _, metricAlias := range lst {
		metricAliasMap[metricAlias.Id] = metricAlias
	}
	for _, metricSelect := range builderJson.MetricSelects {
		alias := metricAliasMap[metricSelect.MetricAliasId]
		if alias == nil {
			continue
		}
		//timeInfo := ""
		//if alias.ShowTimeRange {
		//	timeUnit := ""
		//	timeUnitEnum, success := rule.GetTimeUnit(metricSelect.TimeRangeUnit)
		//	if success {
		//		timeUnit = timeUnitEnum.Name
		//	}
		//	// 格式如下  1 分钟 内
		//	timeInfo = fmt.Sprintf("%s%s内", metricSelect.TimeRange, timeUnit)
		//}
		// 格式如下， 成功率 时间范围(1 分钟 内) 等于 90 %
		//metricSelect.Desc = fmt.Sprintf("%s %s %s %s %s ", alias.Name, timeInfo, string(metricSelect.Operator), metricSelect.Value, alias.Unit)
		metricSelect.Desc = metricSelect.GentDescribe(alias.Name, alias.Unit, false)
	}
	return nil
}

func (ar *AlertRule) FillMetricAlertRuleBuilder() {
	if ar.MetricAlertRuleBuilder != nil && len(ar.MetricAlertRuleBuilder.MetricAlertRuleConditions) > 0 {
		for _, condition := range ar.MetricAlertRuleBuilder.MetricAlertRuleConditions {
			condition.Desc = condition.GetConditionDesc()
		}
	}
}

func (ar *AlertRule) MetricGroupBuilder2DB(ctx *ctx.Context) error {
	if len(ar.MetricAlertRuleBuilder.MetricAlertRuleConditions) == 0 {
		return errors.New("指标触发条件不能为空")
	}

	// promql_metric_group 类型构造promql
	ql, err := ar.MetricAlertRuleBuilder.GenPromQlInfo(ctx)
	if err != nil {
		return err
	}
	query := PromQuery{
		PromQl:   ql,
		Severity: ar.MetricAlertRuleBuilder.Severity,
	}
	ar.RuleConfigJson = PromRuleConfig{
		Queries: []PromQuery{query},
	}
	builderJson, err := json.Marshal(ar.MetricAlertRuleBuilder)
	if err != nil {
		return err
	}
	ar.MetricAlertRuleBuilderJson = string(builderJson)
	return nil
}

func (ar *AlertRule) GetRelateMetricIds() []int64 {
	if ar.IsMetricGroupCorrectRule() {
		ids := make([]int64, 0)
		for _, condition := range ar.MetricAlertRuleBuilder.MetricAlertRuleConditions {
			ids = append(ids, condition.MetricRegistryId)
		}
		return ids
	}
	return nil
}

func (ar *AlertRule) IsMetricGroupCorrectRule() bool {
	return ar.RuleType == PROMQL_METRIC_GROUP && ar.MetricAlertRuleBuilder != nil && len(ar.MetricAlertRuleBuilder.MetricAlertRuleConditions) > 0
}

// metricGroupQLSnapshot 缓存单个指标组类告警规则最近一次成功生成的 promql 相关字段。
type metricGroupQLSnapshot struct {
	RuleUpdateAt               int64       // 规则本身的 update_at (unix 秒)
	RelatedMetricMaxUpdateAt   int64       // 该规则依赖的所有指标 max(update_at) (unix 秒)
	RuleConfig                 string      // 序列化后的 rule_config
	RuleConfigJson             interface{} // rule_config 反序列化对象
	MetricAlertRuleBuilderJson string      // metric_alert_rule_builder 序列化结果
}

// metricGroupQLSnapshotStore 进程内缓存 (ruleId -> *metricGroupQLSnapshot)
var metricGroupQLSnapshotStore sync.Map

func getMetricGroupQLSnapshot(ruleID int64) *metricGroupQLSnapshot {
	v, ok := metricGroupQLSnapshotStore.Load(ruleID)
	if !ok {
		return nil
	}
	snap, _ := v.(*metricGroupQLSnapshot)
	return snap
}

func setMetricGroupQLSnapshot(ruleID int64, snap *metricGroupQLSnapshot) {
	metricGroupQLSnapshotStore.Store(ruleID, snap)
}

// cleanupMetricGroupQLSnapshots 移除已经不在活跃规则集合中的 snapshot
// (规则被删除、禁用或类型变更时释放内存)
func cleanupMetricGroupQLSnapshots(activeRuleIDs map[int64]struct{}) {
	metricGroupQLSnapshotStore.Range(func(key, _ interface{}) bool {
		id, ok := key.(int64)
		if !ok {
			metricGroupQLSnapshotStore.Delete(key)
			return true
		}
		if _, alive := activeRuleIDs[id]; !alive {
			metricGroupQLSnapshotStore.Delete(id)
		}
		return true
	})
}

func processMetricGroupRule(ctx *ctx.Context, ar *AlertRule, metricUpdateAtMap map[int64]int64, reusedCount,
	trustedDBCount, rebuiltCount, degradedCount, failedCount *int64) {
	if metricUpdateAtMap == nil {
		if err := rebuildMetricGroupQL(ctx, ar); err != nil {
			logger.Errorf("rebuild metric group ql failed (degraded path), alert rule id: %d, err: %v", ar.Id, err)
			atomic.AddInt64(failedCount, 1)
			return
		}
		atomic.AddInt64(degradedCount, 1)
		return
	}

	// 计算当前规则依赖的所有指标模板中，最新的 update_at 时间戳
	var relatedMetricMaxUpdateAt int64
	for _, metricID := range ar.GetRelateMetricIds() {
		if updateAt, ok := metricUpdateAtMap[metricID]; ok {
			if updateAt > relatedMetricMaxUpdateAt {
				relatedMetricMaxUpdateAt = updateAt
			}
		}
	}

	// 规则没变化，不更新
	snap := getMetricGroupQLSnapshot(ar.Id)
	if snap != nil && snap.RuleUpdateAt == ar.UpdateAt && snap.RelatedMetricMaxUpdateAt == relatedMetricMaxUpdateAt {
		ar.RuleConfig = snap.RuleConfig
		ar.RuleConfigJson = snap.RuleConfigJson
		ar.MetricAlertRuleBuilderJson = snap.MetricAlertRuleBuilderJson
		atomic.AddInt64(reusedCount, 1)
		return
	}

	// 规则和指标都没变化，更新缓存，因为可能
	metricNotChanged := snap == nil || snap.RelatedMetricMaxUpdateAt == relatedMetricMaxUpdateAt
	if metricNotChanged && ar.RuleConfig != "" {
		if snap == nil {
			saveMetricGroupQLSnapshot(ar, relatedMetricMaxUpdateAt)
		}
		atomic.AddInt64(trustedDBCount, 1)
		return
	}

	// 指标有更新，重新计算ql并更新db
	if err := rebuildMetricGroupQL(ctx, ar); err != nil {
		logger.Errorf("rebuild metric group ql failed (rebuild path), alert rule id: %d, err: %v", ar.Id, err)
		atomic.AddInt64(failedCount, 1)
		return
	}
	saveMetricGroupQLSnapshot(ar, relatedMetricMaxUpdateAt)
	atomic.AddInt64(rebuiltCount, 1)
}

func rebuildMetricGroupQL(ctx *ctx.Context, ar *AlertRule) error {
	if err := ar.MetricGroupBuilder2DB(ctx); err != nil {
		logger.Errorf("metricGroupBuilder2DB err:%v, alert rule id : %d", err, ar.Id)
		return err
	}

	if ar.RuleConfigJson == nil {
		return nil
	}

	buf, err := json.Marshal(ar.RuleConfigJson)
	if err != nil {
		logger.Errorf("json marshal err:%v, alert rule id : %d", err, ar.Id)
		return err
	}
	ar.RuleConfig = string(buf)
	return nil
}

// saveMetricGroupQLSnapshot 把当前 ar 的 promql 相关字段写入进程内 snapshot 缓存。
func saveMetricGroupQLSnapshot(ar *AlertRule, relatedMetricMaxUpdateAt int64) {
	setMetricGroupQLSnapshot(ar.Id, &metricGroupQLSnapshot{
		RuleUpdateAt:               ar.UpdateAt,
		RelatedMetricMaxUpdateAt:   relatedMetricMaxUpdateAt,
		RuleConfig:                 ar.RuleConfig,
		RuleConfigJson:             ar.RuleConfigJson,
		MetricAlertRuleBuilderJson: ar.MetricAlertRuleBuilderJson,
	})
}

// 更新列
func doUpdateColumn(ctx *ctx.Context, ar *AlertRule, column string, value interface{}) error {
	err := DB(ctx).Model(ar).UpdateColumn(column, value).Error
	if err != nil {
		logger.Errorf("update column failed, rule_id: %d, err: %v", ar.Id, err)
		return err
	}
	err = UpdateToES(ctx, ar.Id)
	if err != nil {
		logger.Errorf("update to es failed, rule_id: %d, err: %v", ar.Id, err)
		return err
	}
	return err
}

func GetUseMetricAlertRuleNames(ctx *ctx.Context, metricId int64) ([]string, error) {
	queryLike := fmt.Sprintf("metric_alert_rule_builder like '%%\"metric_registry_id\":%d%%'", metricId)
	var rules []*AlertRule

	err := DB(ctx).Where(queryLike).Find(&rules).Error
	if err != nil {
		return nil, err
	}
	ruleNames := make([]string, 0)
	for _, rule := range rules {
		ruleNames = append(ruleNames, rule.Name)
	}
	return ruleNames, nil
}
func GetUseMetricGroupAlertRuleNames(ctx *ctx.Context, groupId int64) ([]string, error) {
	queryLike := fmt.Sprintf("metric_alert_rule_builder like '%%\"metric_group_id\":%d%%'", groupId)
	var rules []*AlertRule

	err := DB(ctx).Where(queryLike).Find(&rules).Error
	if err != nil {
		return nil, err
	}
	ruleNames := make([]string, 0)
	for _, rule := range rules {
		ruleNames = append(ruleNames, rule.Name)
	}
	return ruleNames, nil
}
func GetUseMetricLabelAlertRuleNames(ctx *ctx.Context, labelKey string) ([]string, error) {
	queryLike := fmt.Sprintf("metric_alert_rule_builder like '%%\"label_key\":\"%s\"%%'", labelKey)
	var rules []*AlertRule

	err := DB(ctx).Where(queryLike).Find(&rules).Error
	if err != nil {
		return nil, err
	}
	ruleNames := make([]string, 0)
	for _, rule := range rules {
		ruleNames = append(ruleNames, rule.Name)
	}
	return ruleNames, nil
}
