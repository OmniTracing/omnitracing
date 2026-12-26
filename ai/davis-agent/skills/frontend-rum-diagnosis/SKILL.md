---
name: frontend-rum-diagnosis
description: 前端真实用户体验（RUM / Frontend APM）排障技能。当排查 Web/H5 页面白屏、JS/Promise 报错、前端视角 API 失败率升高、CDN 静态资源加载慢或单个用户会话（Session）投诉时加载此技能。
---

# 前端 RUM 与用户会话排障技能 (`frontend-rum-diagnosis`)

当排障目标为前端站点或 Web/H5 应用时，优先使用专用的前端 MCP 工具链（而非仅查后端日志），区分故障属于**前端代码/静态资源问题**、**网关/网络跨域问题**还是**后端微服务接口问题**：

## 1. 站点全局健康体检（`query_frontend_overview`）

- 调用 `query_frontend_overview(serviceName, namespace, duration)` 获取 PV、JS 错误率、API 失败率、静态资源成功率与首屏渲染 P95 全景指标。
- 快速分流问题域：
  - **JS / Promise / 白屏错误突增且 API 正常** → 前端发版脚本异常或浏览器兼容性问题；
  - **静态资源成功率下跌 / 耗时飙升** → CDN 节点故障或静态资源发布缺失；
  - **前端 API 失败率 / 耗时飙升** → 进入第 2 步定位具体接口分组并联动后端 Trace。

## 2. 错误拆解与接口分组下钻

- **JS / 资源 / 白屏异常拆解**：调用 `query_frontend_error_breakdown` 查看 Top 报错页面 URL、错误类型、浏览器与操作系统分布（判断是否集中于特定机型/浏览器版本或新上线路由）。
- **异常 API 接口定位**：调用 `query_api_group_stats` 找出失败率最高或 P95 最慢的具体 API URL、HTTP 状态码与业务返回码（`retcode`），随后可结合 `trace-log-correlation` 技能深入对应后端微服务链路。

## 3. 单用户投诉与现场还原（Session 级诊断）

- 若给定了用户会话 ID（`sessionId`）或需复现白屏/报错前后的用户点击与请求时间线：
  1. 先调 `summarize_frontend_session` 获取该会话的高密度行为与异常时间线摘要；
  2. 需要核查单条埋点明细（如具体失败请求的响应码、资源 URL 或前后端贯通 `trace_id`）时，再调 `query_frontend_session_detail`。
