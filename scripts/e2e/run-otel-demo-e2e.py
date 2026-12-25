#!/usr/bin/env python3
"""Automated E2E verification suite for OmniTracing using official OpenTelemetry Demo v2.0.2."""

from __future__ import annotations

import argparse
import contextlib
import json
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Callable, Dict, Iterator, List, Optional, Tuple

JsonDict = Dict[str, object]

DEMO_SERVICES = ("frontend", "product-catalog", "recommendation", "currency", "ad", "payment")
REQUIRED_MCP_TOOLS = (
    "list_available_metrics",
    "query_metric_series",
    "query_logs",
    "query_trace_list",
    "get_trace_detail_summary",
    "inspect_service_overview",
    "query_service_topology",
    "get_incident_detail",
    "investigate_incident",
)
PORT_FORWARD_SPECS = (
    ("frontend", "otel-demo", "svc/frontend", 8080),
    ("vm", "omnitracing", "svc/victoria-metrics", 8428),
    ("vl", "omnitracing", "svc/victoria-logs", 9428),
    ("jaeger", "omnitracing", "svc/jaeger-query", 16686),
    ("observe", "omnitracing", "svc/observe-data-server", 8080),
    ("data_api", "omnitracing", "svc/data-api-server", 8080),
    ("coordinator", "omnitracing", "svc/coordinator", 8000),
    ("obs_ai", "omnitracing", "svc/observation-ai", 8080),
    ("collector", "omnitracing", "svc/data-collector", 8080),
)


@dataclass
class SuiteResult:
    name: str
    passed: bool
    elapsed_ms: int
    summary: str


@dataclass
class E2EContext:
    console_url: str
    username: str
    password: str
    ports: Dict[str, int]
    auth_token: str = ""
    sample_trace_id: str = ""


def as_dict(value: object) -> JsonDict:
    return value if isinstance(value, dict) else {}


def as_list(value: object) -> List[object]:
    return value if isinstance(value, list) else []


def is_ok_envelope(payload: JsonDict) -> bool:
    return bool(payload.get("success")) or payload.get("code") in (0, "0")


def free_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(("127.0.0.1", 0))
        return int(sock.getsockname()[1])


def wait_port(port: int, timeout_s: float = 15.0) -> None:
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=1.0):
                return
        except OSError:
            time.sleep(0.2)
    raise RuntimeError(f"port-forward did not open 127.0.0.1:{port} in {timeout_s}s")


@contextlib.contextmanager
def port_forwards() -> Iterator[Dict[str, int]]:
    procs: List[subprocess.Popen[bytes]] = []
    ports: Dict[str, int] = {}
    try:
        for key, ns, target, remote_port in PORT_FORWARD_SPECS:
            local_port = free_port()
            proc = subprocess.Popen(
                ["kubectl", "-n", ns, "port-forward", target, f"{local_port}:{remote_port}"],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
            procs.append(proc)
            ports[key] = local_port
        for port in ports.values():
            wait_port(port)
        yield ports
    finally:
        for proc in procs:
            proc.terminate()
        for proc in procs:
            with contextlib.suppress(subprocess.TimeoutExpired):
                proc.wait(timeout=3)


_NO_PROXY_OPENER = urllib.request.build_opener(urllib.request.ProxyHandler({}))


def http_request(
    url: str,
    method: str = "GET",
    body: Optional[object] = None,
    headers: Optional[Dict[str, str]] = None,
    timeout: float = 20.0,
) -> Tuple[int, Dict[str, str], str]:
    req_headers = dict(headers or {})
    data: Optional[bytes] = None
    if body is not None:
        raw = body if isinstance(body, str) else json.dumps(body)
        data = raw.encode("utf-8")
        req_headers.setdefault("Content-Type", "application/json")
    req = urllib.request.Request(url, data=data, headers=req_headers, method=method)
    try:
        with _NO_PROXY_OPENER.open(req, timeout=timeout) as resp:
            resp_headers = {k.lower(): v for k, v in resp.headers.items()}
            return resp.status, resp_headers, resp.read().decode("utf-8", errors="replace")
    except urllib.error.HTTPError as err:
        err_headers = {k.lower(): v for k, v in err.headers.items()}
        return err.code, err_headers, err.read().decode("utf-8", errors="replace")


def parse_json_or_sse(text: str) -> JsonDict:
    stripped = text.strip()
    if not stripped:
        return {}
    if stripped.startswith("{"):
        return as_dict(json.loads(stripped))
    for line in stripped.splitlines():
        if line.startswith("data:"):
            payload = line[5:].strip()
            if payload.startswith("{"):
                return as_dict(json.loads(payload))
    raise ValueError(f"unexpected response body: {stripped[:200]}")


def parse_ndjson(text: str) -> List[JsonDict]:
    items: List[JsonDict] = []
    for line in text.splitlines():
        s = line.strip()
        if s.startswith("{"):
            items.append(as_dict(json.loads(s)))
    return items


def poll_until(fn: Callable[[], str], timeout_s: float = 45.0, interval_s: float = 3.0) -> str:
    deadline = time.time() + timeout_s
    last_err = "condition not met"
    while time.time() < deadline:
        try:
            return fn()
        except Exception as exc:
            last_err = str(exc)
        time.sleep(interval_s)
    raise AssertionError(f"timed out after {timeout_s}s: {last_err}")


def auth_headers(ctx: E2EContext) -> Dict[str, str]:
    if not ctx.auth_token:
        return {}
    return {"Authorization": f"Bearer {ctx.auth_token}"}


def login_console(ctx: E2EContext) -> None:
    url = f"{ctx.console_url}/api/n9e/auth/login"
    status, _, text = http_request(url, "POST", {"username": ctx.username, "password": ctx.password})
    if status != 200:
        raise AssertionError(f"login HTTP {status}: {text[:200]}")
    dat = as_dict(as_dict(json.loads(text)).get("dat"))
    token = str(dat.get("access_token") or "")
    if not token:
        raise AssertionError(f"missing access_token in login response: {text[:200]}")
    ctx.auth_token = token


def list_unready_deployments(namespace: str) -> Tuple[int, List[str]]:
    out = subprocess.check_output(["kubectl", "-n", namespace, "get", "deploy", "-o", "json"], text=True)
    items = as_list(as_dict(json.loads(out)).get("items"))
    unready: List[str] = []
    for raw_item in items:
        item = as_dict(raw_item)
        name = str(as_dict(item.get("metadata")).get("name"))
        spec_r = int(str(as_dict(item.get("spec")).get("replicas") or 1))
        ready_r = int(str(as_dict(item.get("status")).get("readyReplicas") or 0))
        if spec_r < 1 or ready_r != spec_r:
            unready.append(f"{namespace}/{name}({ready_r}/{spec_r})")
    return len(items), unready


def check_cluster_readiness(_: E2EContext) -> str:
    omni_n, omni_bad = list_unready_deployments("omnitracing")
    demo_n, demo_bad = list_unready_deployments("otel-demo")
    if demo_n < len(DEMO_SERVICES):
        raise AssertionError(f"expected >= {len(DEMO_SERVICES)} otel-demo deployments, got {demo_n}")
    bad = omni_bad + demo_bad
    if bad:
        raise AssertionError(f"unready deployments: {', '.join(bad)}")
    return f"omnitracing={omni_n}/{omni_n} ready, otel-demo={demo_n}/{demo_n} ready"


def hit_frontend_endpoints(base: str) -> None:
    checks: Tuple[Tuple[str, Callable[[str], bool]], ...] = (
        ("/", lambda b: "html" in b.lower() or len(b) > 100),
        ("/api/products", lambda b: isinstance(json.loads(b), list) and len(as_list(json.loads(b))) > 0),
        ("/api/products/OLJCESPC7Z", lambda b: as_dict(json.loads(b)).get("id") == "OLJCESPC7Z"),
        ("/api/recommendations?productIds=OLJCESPC7Z", lambda b: isinstance(json.loads(b), list)),
        ("/api/currency", lambda b: isinstance(json.loads(b), list) and len(as_list(json.loads(b))) > 0),
        ("/api/data?contextKeys=binoculars", lambda b: isinstance(json.loads(b), list)),
    )
    for path, validator in checks:
        status, _, body = http_request(f"{base}{path}", timeout=20.0)
        if status != 200 or not validator(body):
            raise AssertionError(f"{path} failed: HTTP {status} body={body[:160]}")


def check_otel_demo_traffic(ctx: E2EContext) -> str:
    base = f"http://127.0.0.1:{ctx.ports['frontend']}"
    rounds = 5
    for _ in range(rounds):
        hit_frontend_endpoints(base)
        time.sleep(0.3)
    return f"{rounds} rounds x 6 endpoints passed (HTTP 200)"


def find_multihop_trace(traces: List[object]) -> Tuple[str, int, int]:
    best_id = ""
    best_services = 0
    best_spans = 0
    for raw_tr in traces:
        tr = as_dict(raw_tr)
        procs = as_dict(tr.get("processes"))
        svc_names = {str(as_dict(p).get("serviceName")) for p in procs.values() if as_dict(p).get("serviceName")}
        spans = as_list(tr.get("spans"))
        if len(svc_names) >= best_services and len(spans) > best_spans:
            best_id = str(tr.get("traceID") or "")
            best_services = len(svc_names)
            best_spans = len(spans)
    return best_id, best_services, best_spans


def check_jaeger_traces(ctx: E2EContext) -> str:
    jbase = f"http://127.0.0.1:{ctx.ports['jaeger']}"
    status, _, svc_text = http_request(f"{jbase}/jaeger/api/services")
    if status != 200:
        raise AssertionError(f"jaeger services HTTP {status}")
    services = {str(s) for s in as_list(as_dict(json.loads(svc_text)).get("data"))}
    matched = [s for s in ("frontend", "product-catalog", "recommendation", "ad", "currency") if s in services]
    if len(matched) < 3:
        raise AssertionError(f"jaeger missing demo services, seen={sorted(services)}")
    tr_status, _, tr_text = http_request(f"{jbase}/jaeger/api/traces?service=frontend&limit=20&lookback=15m")
    if tr_status != 200:
        raise AssertionError(f"jaeger traces HTTP {tr_status}")
    trace_id, svc_cnt, span_cnt = find_multihop_trace(as_list(as_dict(json.loads(tr_text)).get("data")))
    if not trace_id or svc_cnt < 2:
        raise AssertionError(f"no multi-hop trace found yet (services={svc_cnt}, spans={span_cnt})")
    ctx.sample_trace_id = trace_id
    return f"jaeger services={matched}, trace={trace_id} ({svc_cnt} svcs, {span_cnt} spans)"


def verify_trace_control_apis(ctx: E2EContext) -> str:
    login_console(ctx)
    hdrs = auth_headers(ctx)
    s1, _, b1 = http_request(f"{ctx.console_url}/api/n9e/trace/getServices", headers=hdrs)
    if s1 != 200 or "frontend" not in b1:
        raise AssertionError(f"ui-console getServices missing frontend: HTTP {s1} {b1[:180]}")
    s2, _, b2 = http_request(
        f"{ctx.console_url}/api/n9e/trace/getTraceData?traceId={ctx.sample_trace_id}", headers=hdrs
    )
    if s2 != 200 or ctx.sample_trace_id not in b2:
        raise AssertionError(f"ui-console getTraceData failed: HTTP {s2} {b2[:180]}")
    now_ms = int(time.time() * 1000)
    obs_url = f"http://127.0.0.1:{ctx.ports['observe']}/v1/api_server/trace/query_trace_list"
    payload = {"namespace": "demo", "service_name": "frontend", "start_time": now_ms - 900000, "end_time": now_ms, "limit": 10}
    s3, _, b3 = http_request(obs_url, "POST", payload)
    if s3 != 200 or not is_ok_envelope(as_dict(json.loads(b3))):
        raise AssertionError(f"observe query_trace_list failed: HTTP {s3} {b3[:200]}")
    return "ui-console + observe-data-server trace APIs OK"


def check_traces_e2e(ctx: E2EContext) -> str:
    detail = poll_until(lambda: check_jaeger_traces(ctx), timeout_s=45.0, interval_s=3.0)
    api_ok = verify_trace_control_apis(ctx)
    return f"{detail}; {api_ok}"


def vm_query_value(vm_port: int, promql: str) -> float:
    q = urllib.parse.urlencode({"query": promql})
    status, _, text = http_request(f"http://127.0.0.1:{vm_port}/api/v1/query?{q}")
    if status != 200:
        raise AssertionError(f"VM query HTTP {status}: {text[:160]}")
    results = as_list(as_dict(as_dict(json.loads(text)).get("data")).get("result"))
    if not results:
        return 0.0
    value_pair = as_list(as_dict(results[0]).get("value"))
    return float(str(value_pair[1])) if len(value_pair) > 1 else 0.0


def metrics_headers(ctx: E2EContext) -> Dict[str, str]:
    headers = auth_headers(ctx)
    headers["X-Project-Id"] = "1"
    return headers


def fetch_metric_groups_count(ctx: E2EContext) -> int:
    url = f"{ctx.console_url}/api/n9e/metric-group/list?source=SYSTEM&pageNo=1&pageSize=50"
    s1, _, b1 = http_request(url, headers=metrics_headers(ctx))
    if s1 != 200:
        raise AssertionError(f"metric-group/list HTTP {s1}")
    dat_obj = as_dict(json.loads(b1)).get("dat")
    groups = dat_obj if isinstance(dat_obj, list) else as_list(as_dict(dat_obj).get("list"))
    if len(groups) < 14:
        raise AssertionError(f"expected >= 14 metric groups, got {len(groups)}: {b1[:180]}")
    return len(groups)


def verify_promql_and_metric_query(ctx: E2EContext) -> None:
    s2, _, b2 = http_request(
        f"{ctx.console_url}/api/n9e/metric-group/metric-prom-ql?metric_group_id=1001&metric_id=10003&namespace=demo",
        headers=metrics_headers(ctx),
    )
    if s2 != 200 or not as_dict(json.loads(b2)).get("dat"):
        raise AssertionError(f"metric-prom-ql compile failed: HTTP {s2} {b2[:200]}")
    now_s = int(time.time())
    obs_url = f"http://127.0.0.1:{ctx.ports['observe']}/v1/api_server/query_metric_data"
    body = {"metric_group_id": 1001, "metric_id": 10003, "namespace": "demo", "start_time": now_s - 900, "end_time": now_s, "step": 60}
    s3, _, b3 = http_request(obs_url, "POST", body)
    parsed = as_dict(json.loads(b3)) if s3 == 200 else {}
    if s3 != 200 or not is_ok_envelope(parsed):
        raise AssertionError(f"query_metric_data failed: HTTP {s3} {b3[:200]}")


def check_metrics_metadata(ctx: E2EContext) -> str:
    if not ctx.auth_token:
        login_console(ctx)
    count = fetch_metric_groups_count(ctx)
    verify_promql_and_metric_query(ctx)
    return f"groups={count}, promql+query_metric_data OK"


def check_vm_demo_metrics(vm_port: int) -> str:
    s, _, text = http_request(f"http://127.0.0.1:{vm_port}/api/v1/label/service_name/values")
    if s != 200:
        raise AssertionError(f"VM label values HTTP {s}")
    vals = {str(v) for v in as_list(as_dict(json.loads(text)).get("data"))}
    matched = [n for n in DEMO_SERVICES if n in vals]
    jvm_cnt = vm_query_value(vm_port, 'count({service_name="ad", __name__=~"jvm_.*|process_runtime_jvm_.*"})')
    if "ad" not in matched or len(matched) < 3 or jvm_cnt <= 0:
        raise AssertionError(f"VM demo services={matched}, ad_jvm_series={jvm_cnt}")
    return f"vm demo_services={matched}, ad_jvm_series={int(jvm_cnt)}"


def check_metrics_e2e(ctx: E2EContext) -> str:
    vm_ok = poll_until(lambda: check_vm_demo_metrics(ctx.ports["vm"]), timeout_s=45.0, interval_s=3.0)
    meta_ok = check_metrics_metadata(ctx)
    return f"{vm_ok}; {meta_ok}"


def check_vl_demo_logs(vl_port: int) -> str:
    q = urllib.parse.urlencode({"query": 'service_namespace:"demo" OR "service.namespace":"demo"', "limit": "20"})
    s, _, text = http_request(f"http://127.0.0.1:{vl_port}/select/logsql/query?{q}")
    if s != 200:
        raise AssertionError(f"VL query HTTP {s}: {text[:160]}")
    rows = parse_ndjson(text)
    if not rows:
        raise AssertionError("no otel-demo logs found in VictoriaLogs yet")
    svcs = sorted({str(r.get("service_name") or r.get("service.name") or "unknown") for r in rows})
    return f"vl_logs={len(rows)} svcs={svcs}"


def check_logs_e2e(ctx: E2EContext) -> str:
    vl_ok = poll_until(lambda: check_vl_demo_logs(ctx.ports["vl"]), timeout_s=45.0, interval_s=3.0)
    now_ms = int(time.time() * 1000)
    obs_url = f"http://127.0.0.1:{ctx.ports['observe']}/v2/api_server/log/queryLogs"
    body = {"namespace": "demo", "serviceName": "ad", "start": now_ms - 900000, "end": now_ms, "limit": 10}
    s2, _, b2 = http_request(obs_url, "POST", body)
    if s2 != 200:
        raise AssertionError(f"observe queryLogs HTTP {s2}: {b2[:180]}")
    obs_rows = parse_ndjson(b2)
    if not obs_rows:
        raise AssertionError(f"observe v2 queryLogs returned 0 rows for ad/demo")
    return f"{vl_ok}; observe_v2_logs={len(obs_rows)}"


def mcp_call(url: str, payload: JsonDict, session_id: str = "") -> Tuple[JsonDict, str]:
    headers = {"Accept": "application/json, text/event-stream", "Content-Type": "application/json"}
    if session_id:
        headers["Mcp-Session-Id"] = session_id
    status, resp_headers, text = http_request(url, "POST", payload, headers=headers, timeout=30.0)
    if status not in (200, 202):
        raise AssertionError(f"MCP HTTP {status}: {text[:220]}")
    new_sid = resp_headers.get("mcp-session-id", session_id)
    if not text.strip():
        return {}, new_sid
    return parse_json_or_sse(text), new_sid


def call_mcp_tool(url: str, sid: str, req_id: int, tool: str, args: JsonDict) -> str:
    resp, _ = mcp_call(
        url,
        {"jsonrpc": "2.0", "id": req_id, "method": "tools/call", "params": {"name": tool, "arguments": args}},
        sid,
    )
    if "error" in resp:
        raise AssertionError(f"MCP tool {tool} error: {resp['error']}")
    result = as_dict(resp.get("result"))
    if result.get("isError"):
        raise AssertionError(f"MCP tool {tool} returned isError: {result}")
    content = as_list(result.get("content"))
    return "\n".join(str(as_dict(c).get("text", "")) for c in content)


def check_mcp_data_api_e2e(ctx: E2EContext) -> str:
    url = f"http://127.0.0.1:{ctx.ports['data_api']}/mcp"
    init_req: JsonDict = {
        "jsonrpc": "2.0",
        "id": 1,
        "method": "initialize",
        "params": {"protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "omnitracing-e2e", "version": "1.0.0"}},
    }
    _, sid = mcp_call(url, init_req)
    mcp_call(url, {"jsonrpc": "2.0", "method": "notifications/initialized"}, sid)
    tools_resp, _ = mcp_call(url, {"jsonrpc": "2.0", "id": 2, "method": "tools/list", "params": {}}, sid)
    tools = {str(as_dict(t).get("name")) for t in as_list(as_dict(tools_resp.get("result")).get("tools"))}
    missing = [name for name in REQUIRED_MCP_TOOLS if name not in tools]
    if len(tools) < 15 or missing:
        raise AssertionError(f"MCP tools count={len(tools)}, missing={missing}")
    m_txt = call_mcp_tool(url, sid, 3, "list_available_metrics", {})
    t_txt = call_mcp_tool(url, sid, 4, "query_trace_list", {"serviceName": "frontend", "namespace": "demo", "onlyErrors": False, "duration": "30m"})
    l_txt = call_mcp_tool(url, sid, 5, "query_logs", {"serviceName": "recommendation", "namespace": "demo", "duration": "30m"})
    o_txt = call_mcp_tool(url, sid, 6, "inspect_service_overview", {"serviceName": "frontend", "namespace": "demo", "duration": "30m"})
    if len(m_txt) < 20 or len(t_txt) < 10 or len(l_txt) < 10 or len(o_txt) < 20:
        raise AssertionError("one or more MCP tool calls returned unexpectedly empty text")
    return f"tools={len(tools)}, 4 live tool calls OK"


def get_alerthub_integration_key(console_url: str) -> str:
    url = f"{console_url}/api/alerthub/alert/integration/config/page?pageNo=1&pageSize=10"
    status, _, text = http_request(url)
    if status == 200:
        items = as_list(as_dict(as_dict(json.loads(text)).get("data")).get("items"))
        if items and as_dict(items[0]).get("integrationKey"):
            return str(as_dict(items[0]).get("integrationKey"))
    return "1"


def assert_success_json(url: str, method: str = "GET", body: Optional[object] = None) -> JsonDict:
    status, _, text = http_request(url, method, body)
    parsed = as_dict(json.loads(text)) if status == 200 else {}
    if status != 200 or not parsed.get("success"):
        raise AssertionError(f"{method} {url} HTTP {status}: {text[:200]}")
    return parsed


def check_alerthub_e2e(ctx: E2EContext) -> str:
    ik = get_alerthub_integration_key(ctx.console_url)
    payload = {
        "rule_name": "[E2E] otel-demo frontend latency check",
        "rule_id": 999901,
        "severity": 2,
        "trigger_time": int(time.time()),
        "tags": ["service_name=frontend", "service_namespace=demo", "source=otel-demo-e2e"],
        "is_recovered": False,
        "trigger_value": "250",
    }
    wh_url = f"{ctx.console_url}/api/alerthub/event/push/alert/webhook?ik={urllib.parse.quote(ik)}&source=n9e"
    assert_success_json(wh_url, "POST", payload)
    list_resp = assert_success_json(f"{ctx.console_url}/api/alerthub/incident/list", "POST", {"pageNo": 1, "pageSize": 10})
    records = as_list(as_dict(list_resp.get("data")).get("items"))
    if not records:
        raise AssertionError("alerthub incident/list returned 0 items")
    first = as_dict(records[0])
    inc_id = str(first.get("incidentId") or first.get("id"))
    assert_success_json(f"{ctx.console_url}/api/alerthub/incident/info/{inc_id}")
    assert_success_json(f"{ctx.console_url}/api/alerthub/incident/alert/list?incidentid={inc_id}&pageNo=1&pageSize=10")
    return f"webhook OK (ik={ik}), incident info+alerts OK (id={inc_id})"


def check_control_plane_health(ctx: E2EContext) -> str:
    if not ctx.auth_token:
        login_console(ctx)
    targets = (
        ("web-console", f"{ctx.console_url}/", {}),
        ("ui-console", f"{ctx.console_url}/api/n9e/self/profile", auth_headers(ctx)),
        ("observe-data-server", f"http://127.0.0.1:{ctx.ports['observe']}/v1/api_server/health", {}),
        ("data-api-server", f"http://127.0.0.1:{ctx.ports['data_api']}/actuator/health", {}),
        ("coordinator", f"http://127.0.0.1:{ctx.ports['coordinator']}/", {}),
        ("observation-ai", f"http://127.0.0.1:{ctx.ports['obs_ai']}/actuator/health", {}),
        ("data-collector", f"http://127.0.0.1:{ctx.ports['collector']}/actuator/health", {}),
    )
    statuses: List[str] = []
    for name, url, hdrs in targets:
        code, _, _ = http_request(url, headers=hdrs, timeout=10.0)
        allowed = (200, 404) if name == "coordinator" else (200,)
        if code not in allowed:
            raise AssertionError(f"{name} health check failed: HTTP {code} ({url})")
        statuses.append(f"{name}={code}")
    return ", ".join(statuses)


def run_suite(name: str, fn: Callable[[E2EContext], str], ctx: E2EContext) -> SuiteResult:
    start = time.time()
    try:
        summary = fn(ctx)
        return SuiteResult(name, True, int((time.time() - start) * 1000), summary)
    except Exception as exc:
        return SuiteResult(name, False, int((time.time() - start) * 1000), str(exc))


def print_report(results: List[SuiteResult]) -> None:
    print("\n=== OmniTracing Official OpenTelemetry Demo E2E Report ===")
    for r in results:
        tag = "PASS" if r.passed else "FAIL"
        print(f"[{tag}] {r.name:<24} {r.elapsed_ms:>6} ms | {r.summary}")
    passed = sum(1 for r in results if r.passed)
    print(f"Summary: {passed}/{len(results)} suites passed\n")


def main() -> int:
    parser = argparse.ArgumentParser(description="OmniTracing E2E verification via OpenTelemetry Demo v2.0.2")
    parser.add_argument("--console-url", default="http://localhost", help="Web console base URL")
    parser.add_argument("--username", default="root", help="UI console username")
    parser.add_argument("--password", default="root.2020", help="UI console password")
    args = parser.parse_args()

    suites = (
        ("cluster_readiness", check_cluster_readiness),
        ("otel_demo_traffic", check_otel_demo_traffic),
        ("traces_e2e", check_traces_e2e),
        ("metrics_e2e", check_metrics_e2e),
        ("logs_e2e", check_logs_e2e),
        ("mcp_data_api_e2e", check_mcp_data_api_e2e),
        ("alerthub_e2e", check_alerthub_e2e),
        ("control_plane_health", check_control_plane_health),
    )

    with port_forwards() as ports:
        ctx = E2EContext(args.console_url.rstrip("/"), args.username, args.password, ports)
        results = [run_suite(name, fn, ctx) for name, fn in suites]

    print_report(results)
    return 0 if all(r.passed for r in results) else 1


if __name__ == "__main__":
    sys.exit(main())
