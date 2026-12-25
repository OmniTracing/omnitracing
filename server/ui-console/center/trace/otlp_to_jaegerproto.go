package trace

import (
	"encoding/binary"
	"github.com/jaegertracing/jaeger/model"
	conventions "go.opentelemetry.io/collector/semconv/v1.9.0"
	common "go.opentelemetry.io/proto/otlp/common/v1"
	resource "go.opentelemetry.io/proto/otlp/resource/v1"
	trace "go.opentelemetry.io/proto/otlp/trace/v1"
	v1 "go.opentelemetry.io/proto/otlp/trace/v1"
	"sort"
	"time"
)

const (
	TagSpanKind = "span.kind"

	TagError         = "error"
	TagHTTPStatusMsg = "http.status_message"

	TagW3CTraceState = "w3c.tracestate"
)

const (
	ResourceNoServiceName = "OTLPResourceNoServiceName"
)

type OpenTracingSpanKind string

const (
	OpenTracingSpanKindUnspecified OpenTracingSpanKind = ""
	OpenTracingSpanKindClient      OpenTracingSpanKind = "client"
	OpenTracingSpanKindServer      OpenTracingSpanKind = "server"
	OpenTracingSpanKindConsumer    OpenTracingSpanKind = "consumer"
	OpenTracingSpanKindProducer    OpenTracingSpanKind = "producer"
	OpenTracingSpanKindInternal    OpenTracingSpanKind = "internal"
)

func Otlp2Traces(td *v1.TracesData) ([]*model.Trace, error) {
	jaegerBatches, err := protoFromTraces(td)
	if err != nil {
		return nil, err
	}

	var traces []*model.Trace
	traceMap := make(map[model.TraceID]*model.Trace)
	for _, batch := range jaegerBatches {
		for _, span := range batch.Spans {
			if span.Process == nil {
				span.Process = batch.Process
			}
			t, ok := traceMap[span.TraceID]
			if !ok {
				newtrace := model.Trace{
					Spans: []*model.Span{span},
				}
				traceMap[span.TraceID] = &newtrace
				traces = append(traces, &newtrace)
			} else {
				t.Spans = append(t.Spans, span)
			}
		}
	}
	// Sort spans in each trace by StartTime in ascending order
	for _, traceItem := range traces {
		sort.Slice(traceItem.Spans, func(i, j int) bool {
			return traceItem.Spans[i].StartTime.Before(traceItem.Spans[j].StartTime)
		})
	}
	return traces, nil
}

func protoFromTraces(td *trace.TracesData) ([]*model.Batch, error) {
	resourceSpans := td.GetResourceSpans()

	if len(resourceSpans) == 0 {
		return nil, nil
	}

	batches := make([]*model.Batch, 0, len(resourceSpans))
	for i := 0; i < len(resourceSpans); i++ {
		rs := resourceSpans[i]

		batch := resourceSpansToJaegerProto(rs)
		if batch != nil {
			batches = append(batches, batch)
		}
	}

	return batches, nil
}

func resourceSpansToJaegerProto(rs *trace.ResourceSpans) *model.Batch {

	res := rs.GetResource()
	spans := rs.GetScopeSpans()

	if len(res.GetAttributes()) == 0 && len(spans) == 0 {
		return nil
	}

	batch := &model.Batch{
		Process: resourceToJaegerProtoProcess(res),
	}

	if len(spans) == 0 {
		return batch
	}

	// Approximate the number of the spans as the number of the spans in the first
	// instrumentation library info.
	jSpans := make([]*model.Span, 0, len(spans[0].GetSpans()))

	for i := 0; i < len(spans); i++ {
		ils := spans[i]
		spans := ils.GetSpans()
		for j := 0; j < len(spans); j++ {
			span := spans[j]
			jSpan := spanToJaegerProto(span, ils.GetScope())
			if jSpan != nil {
				jSpans = append(jSpans, jSpan)
			}
		}
	}

	batch.Spans = jSpans

	return batch
}

func resourceToJaegerProtoProcess(res *resource.Resource) *model.Process {
	process := &model.Process{}

	attrs := res.GetAttributes()
	if len(attrs) == 0 {
		process.ServiceName = ResourceNoServiceName
		return process
	}
	attrsCount := len(attrs)
	if serviceName, ok := getServiceName(attrs); ok {
		process.ServiceName = serviceName.GetStringValue()
		attrsCount--
	}
	if attrsCount == 0 {
		return process
	}

	tags := make([]model.KeyValue, 0, attrsCount)
	process.Tags = appendTagsFromResourceAttributes(tags, attrs)
	return process

}

func getServiceName(attrs []*common.KeyValue) (*common.AnyValue, bool) {
	for i := range attrs {
		if attrs[i].GetKey() == conventions.AttributeServiceName {
			return attrs[i].GetValue(), true
		}
	}
	return nil, false
}

func appendTagsFromResourceAttributes(dest []model.KeyValue, attrs []*common.KeyValue) []model.KeyValue {
	if len(attrs) == 0 {
		return dest
	}

	for i := range attrs {
		if attrs[i].GetKey() != conventions.AttributeServiceName {
			dest = append(dest, attributeToJaegerProtoTag(attrs[i].GetKey(), attrs[i].GetValue()))
		}
	}
	return dest
}

func appendTagsFromAttributes(dest []model.KeyValue, attrs []*common.KeyValue) []model.KeyValue {
	if len(attrs) == 0 {
		return dest
	}
	for i := range attrs {
		dest = append(dest, attributeToJaegerProtoTag(attrs[i].GetKey(), attrs[i].GetValue()))
	}
	return dest
}

func attributeToJaegerProtoTag(key string, attr *common.AnyValue) model.KeyValue {
	tag := model.KeyValue{Key: key}
	switch attr.Value.(type) {
	case *common.AnyValue_StringValue:
		tag.VType = model.ValueType_STRING
		tag.VStr = attr.GetStringValue()
	case *common.AnyValue_IntValue:
		tag.VType = model.ValueType_INT64
		tag.VInt64 = attr.GetIntValue()
	case *common.AnyValue_BoolValue:
		tag.VType = model.ValueType_BOOL
		tag.VBool = attr.GetBoolValue()
	case *common.AnyValue_DoubleValue:
		tag.VType = model.ValueType_FLOAT64
		tag.VFloat64 = attr.GetDoubleValue()
	case *common.AnyValue_BytesValue:
		tag.VType = model.ValueType_BINARY
		tag.VBinary = copyByteSlice(nil, attr.GetBytesValue())
	case *common.AnyValue_KvlistValue, *common.AnyValue_ArrayValue:
		tag.VType = model.ValueType_STRING
		tag.VStr = attr.String()
	}
	return tag
}

func copyByteSlice(dst, src []byte) []byte {
	dst = dst[:0]
	return append(dst, src...)
}

func spanToJaegerProto(span *trace.Span, libraryTags *common.InstrumentationScope) *model.Span {
	traceID := traceIDToJaegerProto(span.GetTraceId())

	jReferences := makeJaegerProtoReferences(span.GetLinks(), spanIDToJaegerProto(span.GetParentSpanId()), traceID)

	startTime := nanoTime(span.GetStartTimeUnixNano())

	return &model.Span{
		TraceID:       traceID,
		SpanID:        spanIDToJaegerProto(span.GetSpanId()),
		OperationName: span.GetName(),
		References:    jReferences,
		StartTime:     startTime,
		Duration:      nanoTime(span.GetEndTimeUnixNano()).Sub(startTime),
		Tags:          getJaegerProtoSpanTags(span, libraryTags),
		Logs:          spanEventsToJaegerProtoLogs(span.GetEvents()),
	}
}

func nanoTime(ts uint64) time.Time {
	return time.Unix(0, int64(ts)).UTC()
}

func getJaegerProtoSpanTags(span *trace.Span, scope *common.InstrumentationScope) []model.KeyValue {
	var spanKindTag, statusCodeTag, errorTag, statusMsgTag model.KeyValue
	var spanKindTagFound, statusCodeTagFound, errorTagFound, statusMsgTagFound bool

	libraryTags, libraryTagsFound := getTagsFromInstrumentationLibrary(scope)

	tagsCount := len(span.GetAttributes()) + len(libraryTags)

	spanKindTag, spanKindTagFound = getTagFromSpanKind(span.GetKind())
	if spanKindTagFound {
		tagsCount++
	}

	status := span.GetStatus()
	statusCodeTag, statusCodeTagFound = getTagFromStatusCode(status.GetCode())
	if statusCodeTagFound {
		tagsCount++
	}

	errorTag, errorTagFound = getErrorTagFromStatusCode(status.GetCode())
	if errorTagFound {
		tagsCount++
	}

	statusMsgTag, statusMsgTagFound = getTagFromStatusMsg(status.GetMessage())
	if statusMsgTagFound {
		tagsCount++
	}

	traceStateTags, traceStateTagsFound := getTagsFromTraceState(span.GetTraceState())
	if traceStateTagsFound {
		tagsCount += len(traceStateTags)
	}

	if tagsCount == 0 {
		return nil
	}

	tags := make([]model.KeyValue, 0, tagsCount)
	if libraryTagsFound {
		tags = append(tags, libraryTags...)
	}
	tags = appendTagsFromAttributes(tags, span.GetAttributes())
	if spanKindTagFound {
		tags = append(tags, spanKindTag)
	}
	if statusCodeTagFound {
		tags = append(tags, statusCodeTag)
	}
	if errorTagFound {
		tags = append(tags, errorTag)
	}
	if statusMsgTagFound {
		tags = append(tags, statusMsgTag)
	}
	if traceStateTagsFound {
		tags = append(tags, traceStateTags...)
	}
	return tags
}

func traceIDToJaegerProto(traceID []byte) model.TraceID {
	traceIDHigh, traceIDLow := traceIDToUInt64Pair(traceID)
	return model.TraceID{
		Low:  traceIDLow,
		High: traceIDHigh,
	}
}

func traceIDToUInt64Pair(traceID []byte) (uint64, uint64) {
	return binary.BigEndian.Uint64(traceID[:8]), binary.BigEndian.Uint64(traceID[8:])
}

func spanIDToJaegerProto(spanID []byte) model.SpanID {
	return model.SpanID(binary.BigEndian.Uint64(spanID[:]))
}

func makeJaegerProtoReferences(links []*trace.Span_Link, parentSpanID model.SpanID, traceID model.TraceID) []model.SpanRef {
	refsCount := len(links)
	if parentSpanID != 0 {
		refsCount++
	}

	if refsCount == 0 {
		return nil
	}

	refs := make([]model.SpanRef, 0, refsCount)

	if parentSpanID != 0 {
		refs = append(refs, model.SpanRef{
			TraceID: traceID,
			SpanID:  parentSpanID,
			RefType: model.SpanRefType_CHILD_OF,
		})
	}

	for i := 0; i < len(links); i++ {

		link := links[i]
		linkTraceID := traceIDToJaegerProto(link.GetTraceId())
		linkSpanID := spanIDToJaegerProto(link.GetSpanId())
		linkRefType := refTypeFromLink(link)
		if parentSpanID != 0 && linkTraceID == traceID && linkSpanID == parentSpanID {
			refs[0].RefType = linkRefType
			continue
		}
		refs = append(refs, model.SpanRef{
			TraceID: traceIDToJaegerProto(link.GetTraceId()),
			SpanID:  spanIDToJaegerProto(link.GetSpanId()),
			RefType: refTypeFromLink(link),
		})
	}

	return refs
}

const eventNameAttr = "event"

const (
	statusError = "ERROR"
	statusOk    = "OK"
)

func spanEventsToJaegerProtoLogs(events []*trace.Span_Event) []model.Log {
	if len(events) == 0 {
		return nil
	}

	logs := make([]model.Log, 0, len(events))
	for i := 0; i < len(events); i++ {
		event := events[i]
		fields := make([]model.KeyValue, 0, len(event.GetAttributes())+1)
		_, eventAttrFound := getEventName(event.GetAttributes())
		if event.GetName() != "" && !eventAttrFound {
			fields = append(fields, model.KeyValue{
				Key:   eventNameAttr,
				VType: model.ValueType_STRING,
				VStr:  event.GetName(),
			})
		}
		fields = appendTagsFromAttributes(fields, event.GetAttributes())
		logs = append(logs, model.Log{
			Timestamp: nanoTime(event.GetTimeUnixNano()),
			Fields:    fields,
		})
	}

	return logs
}

func getEventName(attrs []*common.KeyValue) (*common.AnyValue, bool) {
	for i := range attrs {
		if attrs[i].GetKey() == eventNameAttr {
			return attrs[i].GetValue(), true
		}
	}
	return nil, false
}

func getTagFromSpanKind(spanKind trace.Span_SpanKind) (model.KeyValue, bool) {
	var tagStr string
	switch spanKind {
	case trace.Span_SPAN_KIND_CLIENT:
		tagStr = string(OpenTracingSpanKindClient)
	case trace.Span_SPAN_KIND_SERVER:
		tagStr = string(OpenTracingSpanKindServer)
	case trace.Span_SPAN_KIND_PRODUCER:
		tagStr = string(OpenTracingSpanKindProducer)
	case trace.Span_SPAN_KIND_CONSUMER:
		tagStr = string(OpenTracingSpanKindConsumer)
	case trace.Span_SPAN_KIND_INTERNAL:
		tagStr = string(OpenTracingSpanKindInternal)
	default:
		return model.KeyValue{}, false
	}

	return model.KeyValue{
		Key:   TagSpanKind,
		VType: model.ValueType_STRING,
		VStr:  tagStr,
	}, true
}

func getTagFromStatusCode(statusCode trace.Status_StatusCode) (model.KeyValue, bool) {
	switch statusCode {
	case trace.Status_STATUS_CODE_ERROR:
		return model.KeyValue{
			Key:   conventions.OtelStatusCode,
			VType: model.ValueType_STRING,
			VStr:  statusError,
		}, true
	case trace.Status_STATUS_CODE_OK:
		return model.KeyValue{
			Key:   conventions.OtelStatusCode,
			VType: model.ValueType_STRING,
			VStr:  statusOk,
		}, true
	}
	return model.KeyValue{}, false
}

func getErrorTagFromStatusCode(statusCode trace.Status_StatusCode) (model.KeyValue, bool) {
	if statusCode == trace.Status_STATUS_CODE_ERROR {
		return model.KeyValue{
			Key:   TagError,
			VBool: true,
			VType: model.ValueType_BOOL,
		}, true
	}
	return model.KeyValue{}, false
}

func getTagFromStatusMsg(statusMsg string) (model.KeyValue, bool) {
	if statusMsg == "" {
		return model.KeyValue{}, false
	}
	return model.KeyValue{
		Key:   conventions.OtelStatusDescription,
		VStr:  statusMsg,
		VType: model.ValueType_STRING,
	}, true
}

func getTagsFromTraceState(traceState string) ([]model.KeyValue, bool) {
	var keyValues []model.KeyValue
	exists := traceState != ""
	if exists {
		kv := model.KeyValue{
			Key:   TagW3CTraceState,
			VStr:  traceState,
			VType: model.ValueType_STRING,
		}
		keyValues = append(keyValues, kv)
	}
	return keyValues, exists
}

func getTagsFromInstrumentationLibrary(il *common.InstrumentationScope) ([]model.KeyValue, bool) {
	var keyValues []model.KeyValue
	if ilName := il.GetName(); ilName != "" {
		kv := model.KeyValue{
			Key:   conventions.OtelLibraryName,
			VStr:  ilName,
			VType: model.ValueType_STRING,
		}
		keyValues = append(keyValues, kv)
	}
	if ilVersion := il.GetVersion(); ilVersion != "" {
		kv := model.KeyValue{
			Key:   conventions.OtelLibraryVersion,
			VStr:  ilVersion,
			VType: model.ValueType_STRING,
		}
		keyValues = append(keyValues, kv)
	}

	return keyValues, true
}

func refTypeFromLink(link *trace.Span_Link) model.SpanRefType {
	refTypeAttr, ok := getRefType(link.GetAttributes())
	if !ok {
		return model.SpanRefType_FOLLOWS_FROM
	}
	return strToJRefType(refTypeAttr.String())
}

func getRefType(attrs []*common.KeyValue) (*common.AnyValue, bool) {
	for i := range attrs {
		if attrs[i].GetKey() == conventions.AttributeOpentracingRefType {
			return attrs[i].GetValue(), true
		}
	}
	return nil, false
}

func strToJRefType(attr string) model.SpanRefType {
	if attr == conventions.AttributeOpentracingRefTypeChildOf {
		return model.ChildOf
	}
	return model.FollowsFrom
}
