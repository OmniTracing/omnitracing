package router

import (
	"encoding/json"
	"fmt"
	netUrl "net/url"
	"strconv"
	"strings"

	"github.com/prometheus/common/model"
)

func firstRawString(raw map[string]interface{}, keys ...string) string {
	for _, k := range keys {
		if v, ok := raw[k]; ok && v != nil {
			s := fmt.Sprintf("%v", v)
			if s != "" {
				return s
			}
		}
	}
	return ""
}

// UnmarshalJSON parses both standard OTel Event top-level attributes and legacy tags.* fields.
func (item *FrontendLogItem) UnmarshalJSON(data []byte) error {
	item.rawJSON = string(data)

	var raw map[string]interface{}
	if err := json.Unmarshal(data, &raw); err != nil {
		return err
	}

	item.SpanId = firstRawString(raw, "span_id")
	item.Time = firstRawString(raw, "_time")
	item.Msg = firstRawString(raw, "_msg")
	item.ScopeName = firstRawString(raw, "scope.name")
	item.ServiceName = firstRawString(raw, "service.name")
	item.Severity = firstRawString(raw, "severity", "severity_text")
	item.EventName = firstRawString(raw, "event.name")

	item.Tags = make(map[string]interface{}, len(raw))
	for k, v := range raw {
		if !strings.HasPrefix(k, "tags.") {
			item.Tags[k] = v
		}
	}
	for k, v := range raw {
		if strings.HasPrefix(k, "tags.") {
			tagKey := strings.TrimPrefix(k, "tags.")
			if _, exists := item.Tags[tagKey]; !exists {
				item.Tags[tagKey] = v
			}
		}
	}
	return nil
}

func (rt *Router) fetchFrontendFieldValues(query, field string, limit int, startMs, endMs int64) ([]string, error) {
	formParams := netUrl.Values{}
	formParams.Add("query", query)
	formParams.Add("field", field)
	formParams.Add("limit", fmt.Sprintf("%d", limit))
	formParams.Add("start", fmt.Sprintf("%d", startMs))
	formParams.Add("end", fmt.Sprintf("%d", endMs))
	data, err := rt.ObservDataServerClient.GetLogFieldValues("/v1/api_server/log/field_values", formParams)
	if err != nil {
		return nil, err
	}
	out := make([]string, 0, len(data.Values))
	for _, v := range data.Values {
		if v.Value != "" {
			out = append(out, v.Value)
		}
	}
	return out, nil
}

func appendUniqueStrings(dst []string, seen map[string]struct{}, src []string) []string {
	for _, v := range src {
		if _, ok := seen[v]; !ok {
			seen[v] = struct{}{}
			dst = append(dst, v)
		}
	}
	return dst
}

func (rt *Router) fetchFrontendFieldValuesMerged(query string, fields []string, limit int, startMs, endMs int64) ([]string, error) {
	seen := make(map[string]struct{})
	merged := make([]string, 0)
	var firstErr error
	for _, f := range fields {
		vals, err := rt.fetchFrontendFieldValues(query, f, limit, startMs, endMs)
		if err != nil {
			if firstErr == nil {
				firstErr = err
			}
			continue
		}
		merged = appendUniqueStrings(merged, seen, vals)
	}
	if len(merged) == 0 && firstErr != nil {
		return nil, firstErr
	}
	return merged, nil
}

func (item *FrontendLogItem) tagString(key string) string {
	if v, ok := item.Tags[key]; ok && v != nil {
		return fmt.Sprintf("%v", v)
	}
	return ""
}

func (item *FrontendLogItem) firstTagString(keys ...string) string {
	for _, k := range keys {
		if s := item.tagString(k); s != "" {
			return s
		}
	}
	return ""
}

func (item *FrontendLogItem) tagInt64(key string) int64 {
	raw := item.tagString(key)
	if raw == "" {
		return 0
	}
	if n, err := strconv.ParseInt(raw, 10, 64); err == nil {
		return n
	}
	if f, err := strconv.ParseFloat(raw, 64); err == nil {
		return int64(f)
	}
	return 0
}

func (item *FrontendLogItem) parseTagJSON(tagKey string) map[string]interface{} {
	raw := item.tagString(tagKey)
	if raw == "" {
		return nil
	}
	var result map[string]interface{}
	if err := json.Unmarshal([]byte(raw), &result); err != nil {
		return nil
	}
	return result
}

func (item *FrontendLogItem) getSessionId() string {
	return item.tagString("session.id")
}

func (item *FrontendLogItem) getUid() string {
	return item.firstTagString("user.id", "uid")
}

func (item *FrontendLogItem) getDurationMs() int64 {
	if d := item.tagInt64("duration_ms"); d > 0 {
		return d
	}
	return item.tagInt64("duration")
}

func (item *FrontendLogItem) getViewField(flatKey, jsonKey string) string {
	if v := item.tagString(flatKey); v != "" {
		return v
	}
	if view := item.parseTagJSON("view"); view != nil {
		if v, ok := view[jsonKey]; ok && v != nil {
			return fmt.Sprintf("%v", v)
		}
	}
	return ""
}

func (item *FrontendLogItem) getViewId() string {
	return item.getViewField("view.id", "id")
}

func (item *FrontendLogItem) getViewUrl() string {
	return item.getViewField("url.path", "view_url")
}

func (item *FrontendLogItem) getViewName() string {
	if name := item.getViewField("view.name", "view_name"); name != "" {
		return name
	}
	return item.getViewUrl()
}

func (item *FrontendLogItem) getActionField(flatKey, jsonKey string) string {
	if v := item.tagString(flatKey); v != "" {
		return v
	}
	if action := item.parseTagJSON("action"); action != nil {
		if v, ok := action[jsonKey]; ok && v != nil {
			return fmt.Sprintf("%v", v)
		}
	}
	return ""
}

func (item *FrontendLogItem) getActionId() string {
	return item.getActionField("action.id", "id")
}

func (item *FrontendLogItem) getActionName() string {
	return item.getActionField("action.name", "action_name")
}

func (item *FrontendLogItem) getActionType() string {
	return item.getActionField("action.type", "action_type")
}

func (item *FrontendLogItem) getActionTargetName() string {
	return item.getActionField("action.target", "action_target_name")
}

func (item *FrontendLogItem) classifyFrontendEvent() string {
	switch item.EventName {
	case "session.start":
		return "session"
	case "browser.page_view":
		return "view"
	case "browser.user_interaction":
		return "action"
	}
	if item.ScopeName == "session" {
		switch item.tagString("session_type") {
		case "session", "view", "action":
			return item.tagString("session_type")
		}
	}
	return "other"
}

func (item *FrontendLogItem) isErrorEvent() bool {
	if item.EventName == "exception" || strings.EqualFold(item.Severity, "ERROR") {
		return true
	}
	return strings.Contains(strings.ToLower(item.tagString("level")), "error")
}

func (item *FrontendLogItem) isResourceOrApiEvent() bool {
	return item.EventName == "browser.http" || item.EventName == "browser.resource" || item.ScopeName == "api"
}

func (item *FrontendLogItem) spanOperationName() string {
	prefixMap := map[string]string{
		"browser.http":       "api",
		"browser.resource":   "resource",
		"browser.navigation": "navigation",
		"browser.web_vital":  "web_vital",
		"exception":          "error",
	}
	if prefix, ok := prefixMap[item.EventName]; ok {
		return fmt.Sprintf("%s: %s", prefix, item.Msg)
	}
	if item.EventName != "" {
		return fmt.Sprintf("%s: %s", item.EventName, item.Msg)
	}
	return fmt.Sprintf("%s: %s", item.ScopeName, item.Msg)
}

func buildSessionTypeFilter(sessionType string) string {
	switch sessionType {
	case "view":
		return `(event.name:="browser.page_view" or tags.session_type:="view")`
	case "action":
		return `(event.name:="browser.user_interaction" or tags.session_type:="action")`
	case "session":
		return `(event.name:="session.start" or tags.session_type:="session")`
	default:
		return fmt.Sprintf(`(event.name:="%s" or tags.session_type:="%s")`, sessionType, sessionType)
	}
}

func applySessionStatsVector(sessions map[string]*FrontendSessionIndex, fieldName string, vector model.Vector, labelKey string) {
	for _, sample := range vector {
		sessionId := string(sample.Metric[model.LabelName(labelKey)])
		if sessionId == "" {
			continue
		}
		idx, exists := sessions[sessionId]
		if !exists {
			continue
		}
		count := int(sample.Value)
		switch fieldName {
		case "count_view":
			idx.CountView += count
		case "count_action":
			idx.CountAction += count
		case "count_resource":
			idx.CountResource += count
		case "count_error":
			idx.CountError += count
		}
	}
}
