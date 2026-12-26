package rummetricsconnector

import (
	"context"
	"fmt"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	"go.opentelemetry.io/collector/component"
	"go.opentelemetry.io/collector/consumer"
	"go.opentelemetry.io/collector/pdata/pcommon"
	"go.opentelemetry.io/collector/pdata/plog"
	"go.opentelemetry.io/collector/pdata/pmetric"
	"go.uber.org/zap"
)

var (
	defaultMsBounds = []float64{50, 100, 200, 500, 1000, 1800, 2500, 3000, 5000, 10000}
	clsBounds       = []float64{0.05, 0.1, 0.25, 0.5, 1.0}
)

var navPhaseAttrMap = map[string]string{
	"browser.navigation.dns_ms":               "fe_page_performance_dnsLookup",
	"browser.navigation.tcp_ms":               "fe_page_performance_tcp",
	"browser.navigation.ssl_ms":               "fe_page_performance_ssl",
	"browser.navigation.ttfb_ms":              "fe_page_performance_ttfb",
	"browser.navigation.content_download_ms":  "fe_page_performance_contentDownload",
	"browser.navigation.dom_parse_ms":         "fe_page_performance_domParse",
	"browser.navigation.resource_download_ms": "fe_page_performance_resourceDownload",
	"browser.navigation.first_screen_ms":      "fe_page_performance_firstScreenTiming",
}

var errorKindMetricMap = map[string]string{
	"js":           "fe_normal_js_err_cnt",
	"promise":      "fe_normal_promise_err_cnt",
	"js_load":      "fe_normal_js_load_err_cnt",
	"css_load":     "fe_normal_css_load_err_cnt",
	"pic_load":     "fe_normal_pic_load_err_cnt",
	"blank_screen": "fe_normal_blank_screen_cnt",
}

type counterSeries struct {
	name  string
	attrs map[string]string
	total float64
}

type histSeries struct {
	name    string
	attrs   map[string]string
	bounds  []float64
	count   uint64
	sum     float64
	buckets []uint64
}

type serviceBucket struct {
	serviceName string
	namespace   string
	counters    map[string]*counterSeries
	histograms  map[string]*histSeries
}

type rumMetricsConnector struct {
	logger        *zap.Logger
	flushInterval time.Duration
	nextConsumer  consumer.Metrics
	startTime     pcommon.Timestamp

	mu       sync.Mutex
	services map[string]*serviceBucket
	stopCh   chan struct{}
	wg       sync.WaitGroup
}

func newRumMetricsConnector(logger *zap.Logger, cfg *Config, next consumer.Metrics) *rumMetricsConnector {
	interval := cfg.FlushInterval
	if interval <= 0 {
		interval = 5 * time.Second
	}
	return &rumMetricsConnector{
		logger:        logger,
		flushInterval: interval,
		nextConsumer:  next,
		startTime:     pcommon.NewTimestampFromTime(time.Now()),
		services:      make(map[string]*serviceBucket),
		stopCh:        make(chan struct{}),
	}
}

func (c *rumMetricsConnector) Capabilities() consumer.Capabilities {
	return consumer.Capabilities{MutatesData: false}
}

func (c *rumMetricsConnector) Start(_ context.Context, _ component.Host) error {
	c.wg.Add(1)
	go c.flushLoop()
	return nil
}

func (c *rumMetricsConnector) Shutdown(ctx context.Context) error {
	close(c.stopCh)
	c.wg.Wait()
	return c.flush(ctx)
}

func (c *rumMetricsConnector) flushLoop() {
	defer c.wg.Done()
	ticker := time.NewTicker(c.flushInterval)
	defer ticker.Stop()
	for {
		select {
		case <-ticker.C:
			if err := c.flush(context.Background()); err != nil {
				c.logger.Warn("rummetrics flush failed", zap.Error(err))
			}
		case <-c.stopCh:
			return
		}
	}
}

func (c *rumMetricsConnector) ConsumeLogs(_ context.Context, ld plog.Logs) error {
	c.mu.Lock()
	defer c.mu.Unlock()

	for i := 0; i < ld.ResourceLogs().Len(); i++ {
		rl := ld.ResourceLogs().At(i)
		resAttrs := rl.Resource().Attributes()
		svc := attrStr(resAttrs, "service.name")
		ns := attrStr(resAttrs, "service.namespace")
		if svc == "" {
			continue
		}
		if ns == "" {
			ns = "demo"
		}
		bucket := c.getOrCreateService(svc, ns)
		for j := 0; j < rl.ScopeLogs().Len(); j++ {
			recs := rl.ScopeLogs().At(j).LogRecords()
			for k := 0; k < recs.Len(); k++ {
				c.processRecord(bucket, recs.At(k))
			}
		}
	}
	return nil
}

func (c *rumMetricsConnector) getOrCreateService(svc, ns string) *serviceBucket {
	key := svc + "|" + ns
	b, ok := c.services[key]
	if !ok {
		b = &serviceBucket{
			serviceName: svc,
			namespace:   ns,
			counters:    make(map[string]*counterSeries),
			histograms:  make(map[string]*histSeries),
		}
		c.services[key] = b
	}
	return b
}

func (c *rumMetricsConnector) processRecord(b *serviceBucket, lr plog.LogRecord) {
	attrs := lr.Attributes()
	eventName := lr.EventName()
	if eventName == "" {
		eventName = attrStr(attrs, "event.name")
	}
	if eventName == "" {
		return
	}
	base := extractDeviceLabels(attrs)

	switch eventName {
	case "browser.page_view":
		c.handlePageView(b, attrs, base)
	case "browser.navigation":
		c.handleNavigation(b, attrs, base)
	case "browser.web_vital":
		c.handleWebVital(b, attrs, base)
	case "browser.http":
		c.handleHTTP(b, attrs, base)
	case "browser.resource":
		c.handleResource(b, attrs, base)
	case "exception":
		c.handleException(b, attrs, base)
	}
}

func (c *rumMetricsConnector) handlePageView(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	path := attrStr(attrs, "url.path")
	if path == "" {
		path = "/"
	}
	labels := mergeLabels(base, map[string]string{"url": path, "from": path})
	b.incCounter("fe_pv_log_cnt", 1, labels)
	b.incCounter("fe_normal_log_cnt", 1, labels)
}

func (c *rumMetricsConnector) handleNavigation(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	path := attrStr(attrs, "url.path")
	labels := mergeLabels(base, map[string]string{"url": path})
	b.incCounter("fe_page_performance_log_cnt", 1, labels)
	for attrKey, metricName := range navPhaseAttrMap {
		if v, ok := attrFloat(attrs, attrKey); ok && v >= 0 {
			b.observeHistogram(metricName, v, labels, defaultMsBounds)
		}
	}
}

func (c *rumMetricsConnector) handleWebVital(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	vitalName := strings.ToUpper(strings.TrimSpace(attrStr(attrs, "browser.web_vital.name")))
	val, ok := attrFloat(attrs, "browser.web_vital.value")
	if vitalName == "" || !ok || val < 0 {
		return
	}
	bounds := defaultMsBounds
	if vitalName == "CLS" {
		bounds = clsBounds
	}
	labels := mergeLabels(base, map[string]string{"url": attrStr(attrs, "url.path")})
	b.observeHistogram("fe_web_vitals_"+vitalName, val, labels, bounds)
}

func (c *rumMetricsConnector) handleHTTP(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	path := attrStr(attrs, "url.path")
	method := strings.ToUpper(attrStr(attrs, "http.request.method"))
	if method == "" {
		method = "GET"
	}
	status := int(attrFloatOr(attrs, "http.response.status_code", 0))
	statusStr := strconv.Itoa(status)
	isErr := status == 0 || status >= 400
	ret := attrStr(attrs, "http.response.retcode")
	if ret == "" {
		if isErr {
			ret = statusStr
		} else {
			ret = "0"
		}
	}
	labels := mergeLabels(base, map[string]string{
		"url":    path,
		"status": statusStr,
		"ret":    ret,
		"method": method,
	})
	b.incCounter("fe_api_log_cnt", 1, labels)
	if isErr {
		b.incCounter("fe_api_status_err_cnt", 1, labels)
	}
	if ret != "0" && ret != "200" {
		b.incCounter("fe_api_retcode_err_cnt", 1, labels)
	}
	if dur, ok := attrFloat(attrs, "duration_ms"); ok && dur >= 0 {
		b.observeHistogram("fe_api_duration", dur, labels, defaultMsBounds)
	}
}

func (c *rumMetricsConnector) handleResource(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	labels := mergeLabels(base, map[string]string{
		"url":  attrStr(attrs, "url.path"),
		"type": attrStr(attrs, "resource.type"),
	})
	b.incCounter("fe_assets_speed_log_cnt", 1, labels)
	if strings.ToLower(attrStr(attrs, "resource.success")) != "false" {
		b.incCounter("fe_assets_speed_status_succ_cnt", 1, labels)
	}
	if dur, ok := attrFloat(attrs, "duration_ms"); ok && dur >= 0 {
		b.observeHistogram("fe_assets_speed_duration", dur, labels, defaultMsBounds)
	}
}

func (c *rumMetricsConnector) handleException(b *serviceBucket, attrs pcommon.Map, base map[string]string) {
	labels := mergeLabels(base, map[string]string{"url": attrStr(attrs, "url.path")})
	b.incCounter("fe_normal_log_cnt", 1, labels)
	kind := strings.ToLower(attrStr(attrs, "error.kind"))
	metricName, ok := errorKindMetricMap[kind]
	if !ok {
		metricName = "fe_normal_js_err_cnt"
	}
	b.incCounter(metricName, 1, labels)
}

func (b *serviceBucket) incCounter(name string, delta float64, attrs map[string]string) {
	key := seriesKey(name, attrs)
	cs, ok := b.counters[key]
	if !ok {
		cs = &counterSeries{name: name, attrs: attrs}
		b.counters[key] = cs
	}
	cs.total += delta
}

func (b *serviceBucket) observeHistogram(name string, val float64, attrs map[string]string, bounds []float64) {
	key := seriesKey(name, attrs)
	hs, ok := b.histograms[key]
	if !ok {
		hs = &histSeries{
			name:    name,
			attrs:   attrs,
			bounds:  bounds,
			buckets: make([]uint64, len(bounds)+1),
		}
		b.histograms[key] = hs
	}
	hs.count++
	hs.sum += val
	idx := len(bounds)
	for i, bound := range bounds {
		if val <= bound {
			idx = i
			break
		}
	}
	hs.buckets[idx]++
}

func (c *rumMetricsConnector) flush(ctx context.Context) error {
	c.mu.Lock()
	if len(c.services) == 0 {
		c.mu.Unlock()
		return nil
	}
	md := c.buildMetricsSnapshot()
	c.mu.Unlock()
	return c.nextConsumer.ConsumeMetrics(ctx, md)
}

func (c *rumMetricsConnector) buildMetricsSnapshot() pmetric.Metrics {
	md := pmetric.NewMetrics()
	now := pcommon.NewTimestampFromTime(time.Now())

	for _, b := range c.services {
		rm := md.ResourceMetrics().AppendEmpty()
		ra := rm.Resource().Attributes()
		ra.PutStr("service.name", b.serviceName)
		ra.PutStr("service.namespace", b.namespace)
		ra.PutStr("deployment.environment", b.namespace)
		ra.PutStr("service.type", "frontend")

		sm := rm.ScopeMetrics().AppendEmpty()
		sm.Scope().SetName("omnitracing-rummetrics-connector")
		appendCounters(sm, b.counters, c.startTime, now)
		appendHistograms(sm, b.histograms, c.startTime, now)
	}
	return md
}

func appendCounters(sm pmetric.ScopeMetrics, counters map[string]*counterSeries, start, now pcommon.Timestamp) {
	byName := make(map[string][]*counterSeries)
	for _, cs := range counters {
		byName[cs.name] = append(byName[cs.name], cs)
	}
	for name, series := range byName {
		m := sm.Metrics().AppendEmpty()
		m.SetName(name)
		sum := m.SetEmptySum()
		sum.SetAggregationTemporality(pmetric.AggregationTemporalityCumulative)
		sum.SetIsMonotonic(true)
		for _, cs := range series {
			dp := sum.DataPoints().AppendEmpty()
			dp.SetStartTimestamp(start)
			dp.SetTimestamp(now)
			dp.SetDoubleValue(cs.total)
			putAttrs(dp.Attributes(), cs.attrs)
		}
	}
}

func appendHistograms(sm pmetric.ScopeMetrics, histograms map[string]*histSeries, start, now pcommon.Timestamp) {
	byName := make(map[string][]*histSeries)
	for _, hs := range histograms {
		byName[hs.name] = append(byName[hs.name], hs)
	}
	for name, series := range byName {
		m := sm.Metrics().AppendEmpty()
		m.SetName(name)
		hist := m.SetEmptyHistogram()
		hist.SetAggregationTemporality(pmetric.AggregationTemporalityCumulative)
		for _, hs := range series {
			dp := hist.DataPoints().AppendEmpty()
			dp.SetStartTimestamp(start)
			dp.SetTimestamp(now)
			dp.SetCount(hs.count)
			dp.SetSum(hs.sum)
			dp.ExplicitBounds().FromRaw(hs.bounds)
			dp.BucketCounts().FromRaw(hs.buckets)
			putAttrs(dp.Attributes(), hs.attrs)
		}
	}
}

func extractDeviceLabels(attrs pcommon.Map) map[string]string {
	platform := firstNonEmpty(attrStr(attrs, "os.type"), attrStr(attrs, "browser.platform"), "Unknown")
	browser := firstNonEmpty(attrStr(attrs, "browser.name"), "Other")
	brand := firstNonEmpty(attrStr(attrs, "device.brand"), "Desktop")
	device := firstNonEmpty(attrStr(attrs, "device.type"), "PC")
	return map[string]string{
		"platform": platform,
		"os":       platform,
		"browser":  browser,
		"brand":    brand,
		"device":   device,
	}
}

func firstNonEmpty(vals ...string) string {
	for _, v := range vals {
		if v != "" {
			return v
		}
	}
	return ""
}

func mergeLabels(base, extra map[string]string) map[string]string {
	out := make(map[string]string, len(base)+len(extra))
	for k, v := range base {
		out[k] = v
	}
	for k, v := range extra {
		out[k] = v
	}
	return out
}

func putAttrs(dst pcommon.Map, attrs map[string]string) {
	for k, v := range attrs {
		if v != "" {
			dst.PutStr(k, v)
		}
	}
}

func seriesKey(name string, attrs map[string]string) string {
	keys := make([]string, 0, len(attrs))
	for k := range attrs {
		keys = append(keys, k)
	}
	sort.Strings(keys)
	var sb strings.Builder
	sb.WriteString(name)
	for _, k := range keys {
		sb.WriteByte('|')
		sb.WriteString(k)
		sb.WriteByte('=')
		sb.WriteString(attrs[k])
	}
	return sb.String()
}

func attrStr(attrs pcommon.Map, key string) string {
	v, ok := attrs.Get(key)
	if !ok {
		return ""
	}
	return v.AsString()
}

func attrFloat(attrs pcommon.Map, key string) (float64, bool) {
	v, ok := attrs.Get(key)
	if !ok {
		return 0, false
	}
	switch v.Type() {
	case pcommon.ValueTypeDouble:
		return v.Double(), true
	case pcommon.ValueTypeInt:
		return float64(v.Int()), true
	default:
		f, err := strconv.ParseFloat(fmt.Sprintf("%v", v.AsString()), 64)
		return f, err == nil
	}
}

func attrFloatOr(attrs pcommon.Map, key string, fallback float64) float64 {
	if v, ok := attrFloat(attrs, key); ok {
		return v
	}
	return fallback
}
