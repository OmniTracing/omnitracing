package rummetricsconnector

import (
	"context"
	"testing"
	"time"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
	"go.opentelemetry.io/collector/consumer/consumertest"
	"go.opentelemetry.io/collector/pdata/plog"
	"go.opentelemetry.io/collector/pdata/pmetric"
	"go.uber.org/zap"
)

func TestRumMetricsConnectorDerivesAllFrontendMetrics(t *testing.T) {
	sink := new(consumertest.MetricsSink)
	conn := newRumMetricsConnector(zap.NewNop(), &Config{FlushInterval: time.Hour}, sink)

	logs := plog.NewLogs()
	rl := logs.ResourceLogs().AppendEmpty()
	rl.Resource().Attributes().PutStr("service.name", "omnitracing-web")
	rl.Resource().Attributes().PutStr("service.namespace", "demo")
	recs := rl.ScopeLogs().AppendEmpty().LogRecords()

	// 1. Page view
	pv := recs.AppendEmpty()
	pv.SetEventName("browser.page_view")
	pv.Attributes().PutStr("url.path", "/appList")
	pv.Attributes().PutStr("os.type", "macOS")
	pv.Attributes().PutStr("browser.name", "Chrome")

	// 2. Navigation timing
	nav := recs.AppendEmpty()
	nav.SetEventName("browser.navigation")
	nav.Attributes().PutStr("url.path", "/appList")
	nav.Attributes().PutDouble("browser.navigation.ttfb_ms", 12.5)
	nav.Attributes().PutDouble("browser.navigation.first_screen_ms", 420)

	// 3. Web vital
	wv := recs.AppendEmpty()
	wv.SetEventName("browser.web_vital")
	wv.Attributes().PutStr("browser.web_vital.name", "lcp")
	wv.Attributes().PutDouble("browser.web_vital.value", 850)

	// 4. HTTP API (1 ok + 1 error)
	apiOk := recs.AppendEmpty()
	apiOk.SetEventName("browser.http")
	apiOk.Attributes().PutStr("url.path", "/api/n9e/log/query")
	apiOk.Attributes().PutStr("http.request.method", "POST")
	apiOk.Attributes().PutInt("http.response.status_code", 200)
	apiOk.Attributes().PutDouble("duration_ms", 35)

	apiErr := recs.AppendEmpty()
	apiErr.SetEventName("browser.http")
	apiErr.Attributes().PutStr("url.path", "/api/n9e/log/query")
	apiErr.Attributes().PutStr("http.request.method", "POST")
	apiErr.Attributes().PutInt("http.response.status_code", 500)
	apiErr.Attributes().PutDouble("duration_ms", 120)

	// 5. Resource
	res := recs.AppendEmpty()
	res.SetEventName("browser.resource")
	res.Attributes().PutStr("url.path", "/assets/index.js")
	res.Attributes().PutStr("resource.type", "script")
	res.Attributes().PutDouble("duration_ms", 18)

	// 6. Exception
	ex := recs.AppendEmpty()
	ex.SetEventName("exception")
	ex.Attributes().PutStr("error.kind", "js")
	ex.Attributes().PutStr("url.path", "/appList")

	require.NoError(t, conn.ConsumeLogs(context.Background(), logs))
	require.NoError(t, conn.flush(context.Background()))

	require.Len(t, sink.AllMetrics(), 1)
	got := collectMetricNames(sink.AllMetrics()[0])

	for _, expected := range []string{
		"fe_pv_log_cnt",
		"fe_normal_log_cnt",
		"fe_page_performance_log_cnt",
		"fe_page_performance_ttfb",
		"fe_page_performance_firstScreenTiming",
		"fe_web_vitals_LCP",
		"fe_api_log_cnt",
		"fe_api_status_err_cnt",
		"fe_api_duration",
		"fe_assets_speed_log_cnt",
		"fe_assets_speed_status_succ_cnt",
		"fe_assets_speed_duration",
		"fe_normal_js_err_cnt",
	} {
		assert.Contains(t, got, expected)
	}
}

func collectMetricNames(md pmetric.Metrics) map[string]bool {
	names := make(map[string]bool)
	for i := 0; i < md.ResourceMetrics().Len(); i++ {
		sms := md.ResourceMetrics().At(i).ScopeMetrics()
		for j := 0; j < sms.Len(); j++ {
			ms := sms.At(j).Metrics()
			for k := 0; k < ms.Len(); k++ {
				names[ms.At(k).Name()] = true
			}
		}
	}
	return names
}
