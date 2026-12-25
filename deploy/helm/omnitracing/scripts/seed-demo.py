#!/usr/bin/env python3
"""Seed realistic demo telemetry (metrics, logs, traces, LLM GenAI spans) into OmniTracing."""
import json
import os
import sys
import time
import urllib.error
import urllib.request

DEMO_TRACE_ID = "0123456789abcdef0123456789abcdef"
DEMO_LLM_TRACE_ID = "abcdef0123456789abcdef0123456789"


def _kv(key: str, val, kind: str = "stringValue") -> dict:
    return {"key": key, "value": {kind: val}}


def post_json(url: str, payload, headers=None, timeout: int = 10):
    data = json.dumps(payload).encode("utf-8")
    hdrs = {"Content-Type": "application/json", **(headers or {})}
    req = urllib.request.Request(url, data=data, headers=hdrs, method="POST")
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.status, resp.read().decode("utf-8", errors="replace")


def _build_http_metrics(now_ns: str, start_ns: str, spec: tuple, batch: int) -> list:
    svc, rps, p95, err_rate, jvm_cpu, sys_cpu, mem_util, threads = spec
    inst = f"{svc}-pod-1"
    base = [_kv("service_name", svc), _kv("service_namespace", "default"), _kv("service_instance_id", inst)]
    http = base + [_kv("http_route", "/api/v1/orders"), _kv("http_method", "POST"),
                   _kv("biz_result_code", "0"), _kv("abnormal", "false")]
    err = [_kv("service", svc), _kv("service_namespace", "default")]
    cnt = int(rps * 15 * batch)
    dur_sum = float(cnt * p95 * 0.6)
    errs = int((2 if svc == "payment-service" else 0) * batch)
    b0, b1, b2, b3 = int(cnt * 0.2), int(cnt * 0.5), int(cnt * 0.2), int(cnt * 0.08)
    buckets = [str(b0), str(b1), str(b2), str(b3), str(cnt - b0 - b1 - b2 - b3)]
    return [
        {"name": "http_server_requests_per_second", "unit": "1/s",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": float(rps), "attributes": base}]}},
        {"name": "http_server_duration_p95_ms", "unit": "ms",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": p95, "attributes": base}]}},
        {"name": "http_server_error_ratio", "unit": "1",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": err_rate, "attributes": base}]}},
        {"name": "http_server_duration",
         "histogram": {"aggregationTemporality": 2,
                       "dataPoints": [{"startTimeUnixNano": start_ns, "timeUnixNano": now_ns, "count": str(cnt),
                                       "sum": dur_sum, "bucketCounts": buckets,
                                       "explicitBounds": [10.0, 50.0, 100.0, 250.0], "attributes": http}]}},
        {"name": "process_runtime_jvm_cpu_utilization",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": jvm_cpu, "attributes": base}]}},
        {"name": "process_runtime_jvm_system_cpu_utilization",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": sys_cpu, "attributes": base}]}},
        {"name": "system_memory_utilization",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": mem_util, "attributes": base + [_kv("state", "used")]}]}},
        {"name": "process_runtime_jvm_memory_usage",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": float(mem_util * 1024 * 1024 * 1024), "attributes": base + [_kv("type", "heap")]}]}},
        {"name": "process_runtime_jvm_threads_count",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": float(threads), "attributes": base}]}},
        {"name": "alerthub_service_error_counter",
         "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": float(errs), "attributes": err}]}},
    ]


def seed_otlp_metrics(base: str, batch: int = 1, start_ns: str | None = None):
    now_ns = str(int(time.time() * 1e9))
    start_ns = start_ns or str(int((time.time() - 60) * 1e9))
    services = [
        ("api-gateway", 142, 48.5, 0.012, 0.32, 0.45, 0.61, 48),
        ("order-service", 96, 82.3, 0.035, 0.41, 0.52, 0.68, 64),
        ("payment-service", 64, 126.7, 0.048, 0.58, 0.63, 0.74, 72),
        ("inventory-service", 78, 34.2, 0.008, 0.24, 0.35, 0.55, 36),
    ]
    rms = [{
        "resource": {"attributes": [
            _kv("service.name", s[0]), _kv("service.namespace", "default"),
            _kv("service.instance.id", f"{s[0]}-pod-1"), _kv("deployment.environment", "demo"),
        ]},
        "scopeMetrics": [{"scope": {"name": "omnitracing-demo"},
                          "metrics": _build_http_metrics(now_ns, start_ns, s, batch)}],
    } for s in services]
    status, _ = post_json(f"{base}/v1/metrics", {"resourceMetrics": rms})
    print(f"[metrics] batch={batch} POST /v1/metrics -> {status}")


def seed_otlp_logs(base: str):
    now_ns = str(int(time.time() * 1e9))
    entries = [
        ("api-gateway", "INFO", "Routed POST /api/v1/orders to order-service"),
        ("order-service", "INFO", "Created order ord-20261223-001 for user demo"),
        ("payment-service", "WARN", "Payment gateway latency elevated: 126ms"),
        ("payment-service", "ERROR", "Payment retry exhausted for order ord-20261223-002 (timeout)"),
        ("inventory-service", "INFO", "Reserved 2 units of SKU-1042"),
    ]
    rls = [{
        "resource": {"attributes": [_kv("service.name", svc), _kv("service.namespace", "default")]},
        "scopeLogs": [{"logRecords": [{
            "timeUnixNano": now_ns, "severityText": sev, "body": {"stringValue": msg},
            "attributes": [_kv("trace_id", DEMO_TRACE_ID), _kv("service_name", svc)],
        }]}],
    } for svc, sev, msg in entries]
    status, _ = post_json(f"{base}/v1/logs", {"resourceLogs": rls})
    print(f"[logs] POST /v1/logs -> {status}")


def _build_llm_spans(now_ns: int) -> list:
    user_msg = "Why is payment-service returning 5xx?"
    agent_msg = "Downstream timeout detected on Payment.charge (p95 126ms, 4.8% error ratio)."
    root_attrs = [
        _kv("gen_ai.conversation.id", "conv-demo-001"),
        _kv("gen_ai.agent.id", "agent-diagnosis-01"),
        _kv("gen_ai.agent.name", "OmniTracing SRE Copilot"),
        _kv("gen_ai.user.id", "demo-user"),
        _kv("gen_ai.operation.name", "invoke_agent"),
        _kv("gen_ai.request.model", "gpt-4o-mini"),
    ]
    root_events = [
        {"timeUnixNano": str(now_ns + 1_000_000), "name": "gen_ai.invoke_agent.request",
         "attributes": [_kv("message.detail", user_msg)]},
        {"timeUnixNano": str(now_ns + 109_000_000), "name": "gen_ai.invoke_agent.response",
         "attributes": [_kv("message.detail", agent_msg)]},
    ]
    chat_attrs = [
        _kv("gen_ai.conversation.id", "conv-demo-001"),
        _kv("gen_ai.operation.name", "chat"),
        _kv("gen_ai.request.model", "gpt-4o-mini"),
        _kv("gen_ai.usage.input_tokens", "512", "intValue"),
        _kv("gen_ai.usage.output_tokens", "186", "intValue"),
    ]
    chat_events = [
        {"timeUnixNano": str(now_ns + 11_000_000), "name": "gen_ai.user.message",
         "attributes": [_kv("message.detail", user_msg)]},
        {"timeUnixNano": str(now_ns + 99_000_000), "name": "gen_ai.choice.message",
         "attributes": [_kv("message.detail", agent_msg)]},
    ]
    return [
        {"traceId": DEMO_LLM_TRACE_ID, "spanId": "aaaa1111aaaa1111", "name": "invoke_agent", "kind": 2,
         "startTimeUnixNano": str(now_ns), "endTimeUnixNano": str(now_ns + 110_000_000),
         "attributes": root_attrs, "events": root_events, "status": {"code": 1}},
        {"traceId": DEMO_LLM_TRACE_ID, "spanId": "bbbb2222bbbb2222", "parentSpanId": "aaaa1111aaaa1111",
         "name": "chat", "kind": 3,
         "startTimeUnixNano": str(now_ns + 10_000_000), "endTimeUnixNano": str(now_ns + 100_000_000),
         "attributes": chat_attrs, "events": chat_events, "status": {"code": 1}},
    ]


def seed_otlp_traces(base: str):
    now_ns = int(time.time() * 1e9)
    specs = [
        ("api-gateway", "1111111111111111", "", "POST /api/v1/orders", 0, 180_000_000, 1),
        ("order-service", "2222222222222222", "1111111111111111", "OrderController.create", 10_000_000, 160_000_000, 1),
        ("inventory-service", "3333333333333333", "2222222222222222", "Inventory.reserve", 25_000_000, 45_000_000, 1),
        ("payment-service", "4444444444444444", "2222222222222222", "Payment.charge", 75_000_000, 85_000_000, 2),
    ]
    rss = []
    for svc, sid, pid, name, off_ns, dur_ns, code in specs:
        s_ns, e_ns = now_ns + off_ns, now_ns + off_ns + dur_ns
        attrs = [_kv("http.route", "/api/v1/orders"), _kv("http.status_code", "500" if code == 2 else "200", "intValue")]
        span = {"traceId": DEMO_TRACE_ID, "spanId": sid, "name": name, "kind": 2,
                "startTimeUnixNano": str(s_ns), "endTimeUnixNano": str(e_ns), "attributes": attrs,
                "status": {"code": code, "message": "upstream timeout" if code == 2 else ""}}
        if pid:
            span["parentSpanId"] = pid
        rss.append({"resource": {"attributes": [_kv("service.name", svc), _kv("service.namespace", "default")]},
                    "scopeSpans": [{"spans": [span]}]})
    rss.append({"resource": {"attributes": [_kv("service.name", "ai-assistant-service"), _kv("service.namespace", "default")]},
                "scopeSpans": [{"spans": _build_llm_spans(now_ns)}]})
    status, _ = post_json(f"{base}/v1/traces", {"resourceSpans": rss})
    print(f"[traces] POST /v1/traces -> {status}")


if __name__ == "__main__":
    otlp_http = os.environ.get("OTLP_HTTP_URL", "http://127.0.0.1:4318")
    batches = int(os.environ.get("DEMO_BATCHES", "1"))
    interval_s = int(os.environ.get("DEMO_INTERVAL_S", "0"))
    start_ns = str(int((time.time() - 60) * 1e9))
    try:
        for b in range(1, batches + 1):
            seed_otlp_metrics(otlp_http, batch=b, start_ns=start_ns)
            seed_otlp_logs(otlp_http)
            seed_otlp_traces(otlp_http)
            if b < batches and interval_s > 0:
                time.sleep(interval_s)
    except urllib.error.HTTPError as e:
        print(f"HTTP error {e.code}: {e.read().decode('utf-8', errors='replace')}", file=sys.stderr)
        sys.exit(1)
