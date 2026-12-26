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


def _build_http_metrics(now_ns: str, start_ns: str, spec: tuple, batch: int, ns: str) -> list:
    svc, rps, p95, err_rate, jvm_cpu, sys_cpu, mem_util, threads = spec
    inst = f"{svc}-pod-1"
    base = [_kv("service_name", svc), _kv("service_namespace", ns), _kv("service_instance_id", inst)]
    http = base + [_kv("http_route", "/api/v1/orders"), _kv("http_method", "POST"),
                   _kv("biz_result_code", "0"), _kv("abnormal", "false")]
    err = [_kv("service", svc), _kv("service_namespace", ns)]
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


def _build_paas_metrics(now_ns: str, ns: str) -> list:
    specs = [
        ("CDB", "cpu_use_rate", "mysql-demo-01", 24.6),
        ("CDB", "memory_use_rate", "mysql-demo-01", 58.2),
        ("CDB", "mysql_connections", "mysql-demo-01", 32.0),
        ("CDB", "mysql_qps", "mysql-demo-01", 185.4),
        ("CDB", "slow_queries", "mysql-demo-01", 2.0),
        ("REDIS", "redis_used_memory", "redis-demo-01", 67108864.0),
        ("REDIS", "redis_qps", "redis-demo-01", 420.5),
        ("ES", "es_cluster_status", "es-demo-01", 1.0),
        ("CKAFKA", "kafka_consumer_lag", "kafka-demo-01", 12.0),
    ]
    return [
        {
            "name": f"paas_metric_gauge_{ptype}_{mname}",
            "gauge": {
                "dataPoints": [{
                    "timeUnixNano": now_ns,
                    "asDouble": val,
                    "attributes": [_kv("instance_id", iid), _kv("service_namespace", ns)],
                }]
            },
        }
        for ptype, mname, iid, val in specs
    ]


def seed_otlp_metrics(base: str, batch: int = 1, start_ns: str | None = None, ns: str = "demo"):
    now_ns = str(int(time.time() * 1e9))
    start_ns = start_ns or str(int((time.time() - 60) * 1e9))
    services = [
        ("frontend", 168, 42.3, 0.009, 0.28, 0.39, 0.54, 42),
        ("product-catalog", 112, 24.5, 0.004, 0.19, 0.31, 0.44, 28),
        ("recommendation", 88, 53.8, 0.011, 0.31, 0.42, 0.52, 34),
        ("ad", 74, 38.6, 0.007, 0.26, 0.36, 0.49, 32),
        ("currency", 136, 12.1, 0.002, 0.14, 0.22, 0.31, 18),
        ("payment", 64, 126.7, 0.048, 0.58, 0.63, 0.74, 72),
        ("ai-assistant-service", 24, 210.4, 0.015, 0.35, 0.48, 0.62, 40),
    ]
    rms = [{
        "resource": {"attributes": [
            _kv("service.name", s[0]), _kv("service.namespace", ns),
            _kv("service.instance.id", f"{s[0]}-pod-1"), _kv("deployment.environment", ns),
        ]},
        "scopeMetrics": [{"scope": {"name": "omnitracing-demo"},
                          "metrics": _build_http_metrics(now_ns, start_ns, s, batch, ns)}],
    } for s in services]
    host_attrs = [_kv("ident", "lima-rancher-desktop"), _kv("service_namespace", ns)]
    rms.append({
        "resource": {"attributes": [_kv("service.name", "host-agent"), _kv("service.namespace", ns)]},
        "scopeMetrics": [{"scope": {"name": "omnitracing-host"}, "metrics": [
            {"name": "cpu_usage_active", "unit": "%", "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": 18.5, "attributes": host_attrs}]}},
            {"name": "cpu_usage_idle", "unit": "%", "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": 81.5, "attributes": host_attrs}]}},
            {"name": "mem_used_percent", "unit": "%", "gauge": {"dataPoints": [{"timeUnixNano": now_ns, "asDouble": 64.2, "attributes": host_attrs}]}},
        ]}],
    })
    rms.append({
        "resource": {"attributes": [_kv("service.name", "paas-exporter"), _kv("service.namespace", ns)]},
        "scopeMetrics": [{"scope": {"name": "omnitracing-paas"}, "metrics": _build_paas_metrics(now_ns, ns)}],
    })
    status, _ = post_json(f"{base}/v1/metrics", {"resourceMetrics": rms})
    print(f"[metrics] batch={batch} ns={ns} POST /v1/metrics -> {status}")


def seed_otlp_logs(base: str, ns: str = "demo"):
    now_ns = str(int(time.time() * 1e9))
    entries = [
        ("frontend", "INFO", "Served GET /api/products in 18ms (200 OK)"),
        ("frontend", "INFO", "Dispatched checkout request to payment service"),
        ("product-catalog", "INFO", "Fetched product OLJCESPC7Z from catalog cache"),
        ("recommendation", "INFO", "Generated 4 recommendations for session demo"),
        ("ad", "INFO", "Targeted ad request received for binoculars"),
        ("payment", "WARN", "Payment gateway latency elevated: 126ms"),
        ("payment", "ERROR", "Payment retry exhausted for order ord-demo-002 (timeout)"),
    ]
    rls = [{
        "resource": {"attributes": [_kv("service.name", svc), _kv("service.namespace", ns)]},
        "scopeLogs": [{"logRecords": [{
            "timeUnixNano": now_ns, "severityText": sev, "body": {"stringValue": msg},
            "attributes": [_kv("trace_id", DEMO_TRACE_ID), _kv("service_name", svc)],
        }]}],
    } for svc, sev, msg in entries]
    status, _ = post_json(f"{base}/v1/logs", {"resourceLogs": rls})
    print(f"[logs] ns={ns} POST /v1/logs -> {status}")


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


def seed_otlp_traces(base: str, ns: str = "demo"):
    now_ns = int(time.time() * 1e9)
    specs = [
        ("frontend", "1111111111111111", "", "GET /api/products", 0, 180_000_000, 1),
        ("recommendation", "2222222222222222", "1111111111111111", "Recommendation.list", 10_000_000, 160_000_000, 1),
        ("product-catalog", "3333333333333333", "2222222222222222", "ProductCatalog.get", 25_000_000, 45_000_000, 1),
        ("payment", "4444444444444444", "1111111111111111", "Payment.charge", 75_000_000, 85_000_000, 2),
    ]
    rss = []
    for svc, sid, pid, name, off_ns, dur_ns, code in specs:
        s_ns, e_ns = now_ns + off_ns, now_ns + off_ns + dur_ns
        attrs = [_kv("http.route", "/api/products"), _kv("http.status_code", "500" if code == 2 else "200", "intValue")]
        span = {"traceId": DEMO_TRACE_ID, "spanId": sid, "name": name, "kind": 2,
                "startTimeUnixNano": str(s_ns), "endTimeUnixNano": str(e_ns), "attributes": attrs,
                "status": {"code": code, "message": "upstream timeout" if code == 2 else ""}}
        if pid:
            span["parentSpanId"] = pid
        rss.append({"resource": {"attributes": [_kv("service.name", svc), _kv("service.namespace", ns)]},
                    "scopeSpans": [{"spans": [span]}]})
    for llm_svc in ("frontend", "ai-assistant-service"):
        rss.append({"resource": {"attributes": [_kv("service.name", llm_svc), _kv("service.namespace", ns)]},
                    "scopeSpans": [{"spans": _build_llm_spans(now_ns)}]})
    status, _ = post_json(f"{base}/v1/traces", {"resourceSpans": rss})
    print(f"[traces] ns={ns} POST /v1/traces -> {status}")


if __name__ == "__main__":
    otlp_http = os.environ.get("OTLP_HTTP_URL", "http://127.0.0.1:4318")
    ns = os.environ.get("DEMO_NAMESPACE", "demo")
    batches = int(os.environ.get("DEMO_BATCHES", "1"))
    interval_s = int(os.environ.get("DEMO_INTERVAL_S", "0"))
    start_ns = str(int((time.time() - 60) * 1e9))
    try:
        for b in range(1, batches + 1):
            seed_otlp_metrics(otlp_http, batch=b, start_ns=start_ns, ns=ns)
            seed_otlp_logs(otlp_http, ns=ns)
            seed_otlp_traces(otlp_http, ns=ns)
            if b < batches and interval_s > 0:
                time.sleep(interval_s)
    except urllib.error.HTTPError as e:
        print(f"HTTP error {e.code}: {e.read().decode('utf-8', errors='replace')}", file=sys.stderr)
        sys.exit(1)
