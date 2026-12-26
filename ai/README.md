# AI Agents

本目录放置 OmniTracing 的智能体（Agent）模块与编排实现：

- [`ai/davis-agent`](./davis-agent)：基于 **Google ADK Go (`google.golang.org/adk/v2`)** 构建的可观测 SRE 智能体微服务与本地 CLI，挂载 `data-api-server` Streamable HTTP MCP（15 个可观测工具）、渐进式披露 SRE Skills（`skills/`）与双层语义指标元数据目录，支持 DeepSeek (`deepseek-chat`) 及标准 OpenAI Chat Completions 兼容大模型。

原位于 `ai/observation-ai` 的会话与告警诊断调度控制面服务位于 [`server/observation-ai`](../server/observation-ai)。
