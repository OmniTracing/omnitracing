package observe

import (
	"context"
	"net/http"
)

type traceHeaderCtxKey struct{}

// TraceHeaders carries W3C Trace Context headers from an inbound browser/API request.
type TraceHeaders struct {
	TraceParent string
	TraceState  string
}

// WithTraceHeaders attaches W3C traceparent/tracestate headers to a context.
func WithTraceHeaders(ctx context.Context, traceParent, traceState string) context.Context {
	if traceParent == "" && traceState == "" {
		return ctx
	}
	return context.WithValue(ctx, traceHeaderCtxKey{}, TraceHeaders{
		TraceParent: traceParent,
		TraceState:  traceState,
	})
}

// InjectTraceHeaders forwards W3C traceparent/tracestate headers onto an outbound HTTP request.
func InjectTraceHeaders(req *http.Request, ctx context.Context, fallback *http.Request) {
	if req == nil {
		return
	}
	var tp, ts string
	if ctx != nil {
		if th, ok := ctx.Value(traceHeaderCtxKey{}).(TraceHeaders); ok {
			tp, ts = th.TraceParent, th.TraceState
		}
	}
	if tp == "" && fallback != nil {
		tp = fallback.Header.Get("traceparent")
		ts = fallback.Header.Get("tracestate")
	}
	if tp != "" {
		req.Header.Set("traceparent", tp)
	}
	if ts != "" {
		req.Header.Set("tracestate", ts)
	}
}
