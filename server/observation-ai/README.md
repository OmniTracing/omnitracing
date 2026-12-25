# Observation-AI

> 可观测 AI 分析服务 —— 基于 AI 能力对线上故障内容进行智能分析与辅助定位的核心工程。

## 📖 项目简介

`observation-ai` 是一个面向**可观测性场景**的 AI 分析服务，主要用于对线上**故障内容**（告警、异常、日志、调用链等可观测数据）进行 AI 智能分析，帮助运维与研发人员快速完成：

- 🔍 **故障根因分析**：基于 AI 模型对故障现场数据进行归纳与推理，辅助定位根因。
- 📊 **故障内容总结**：对告警与异常信息进行语义聚合、摘要生成。
- 🤖 **智能问答与建议**：结合可观测数据上下文，为用户提供处置建议。
- 🔗 **可观测数据打通**：对接监控、日志、Trace 等多种数据源，作为统一的 AI 分析入口。

## 🏗️ 工程结构

本工程采用多模块 Maven 工程组织，整体结构如下：

```
observation-ai
├── observation-ai-facade     # 对外暴露的接口、DTO、枚举、常量定义（供其他服务依赖）
│   └── src/main/java/io/omnitracing/observation/ai/facade
│       ├── constants/        # 通用常量
│       ├── dto/              # 数据传输对象（告警事件、数据源元信息等）
│       ├── enums/            # 枚举定义
│       └── exception/        # 自定义异常定义
│
├── observation-ai-service    # 核心实现模块（Spring Boot 启动工程）
│   └── src/main/java/io/omnitracing/observation/ai
│       ├── Bootstrap.java    # 启动入口
│       ├── annotation/       # 自定义注解（如 HandlerOrder）
│       ├── config/           # Spring 配置类（Async、Redis、MyBatis-Plus、Kafka 等）
│       ├── consumer/         # 消息队列消费者（Kafka 告警消费、AI 分析消费等）
│       ├── controller/       # HTTP 接口层（健康检查、会话管理、告警 Webhook 等）
│       ├── dto/              # 业务 DTO（会话请求、决策策略等）
│       ├── entity/           # 数据库实体 PO 类
│       ├── enums/            # 业务枚举定义
│       ├── handler/          # 分析处理器链（限流、规则过滤、聊天等）
│       ├── mapper/           # MyBatis-Plus Mapper 接口
│       ├── service/          # 业务逻辑层
│       │   └── impl/        # Service 接口实现类
│       └── vo/               # 请求 / 响应视图对象
│
└── pom.xml                   # 父工程依赖与版本管理
```

| 模块 | 说明 |
| --- | --- |
| `observation-ai-facade` | 对外契约层，定义对外的 DTO、枚举、常量、异常等，便于其他服务以 Jar 形式引用。 |
| `observation-ai-service` | AI 分析服务核心实现模块，包含 Web 接口、业务逻辑、数据访问、告警接入、AI Agent 交互等。 |

## 🛠️ 技术栈

- **JDK**：Java 8
- **框架**：Spring Boot 2.6.1
- **配置中心**：Apollo（`apollo-client` 1.4.0）
- **持久层**：MyBatis-Plus 3.4.2 + MySQL
- **工具库**：Lombok、common-base（腾讯内部公共组件）
- **构建工具**：Maven（`flatten-maven-plugin` 管理多模块版本）

## 🚀 快速开始

### 环境要求

- JDK 1.8+
- Maven 3.6+
- MySQL 5.7+
- 可访问的 Apollo 配置中心（开发环境默认指向 `（已移除）`）

### 构建

```bash
# 在工程根目录执行
mvn clean install -DskipTests
```

### 本地启动

```bash
# 启动 observation-ai-service
cd observation-ai-service
mvn spring-boot:run
```

默认监听端口：**8080**，启动后可通过健康检查接口验证：

```bash
curl http://localhost:8080/health
```

### Profile 切换

工程提供以下环境配置：

| Profile | 配置文件 | 说明 |
| --- | --- | --- |
| `local` | `application-local.properties` | 本地开发环境（默认） |
| `uat`   | `application-uat.properties`   | UAT 测试环境 |

切换示例：

```bash
java -jar observation-ai-service.jar --spring.profiles.active=uat
```

## ⚙️ 配置说明

主要配置项位于 `observation-ai-service/src/main/resources/`：

- `application.properties`：通用配置（应用名、端口、Profile 等）
- `application-local.properties`：本地 MySQL、Apollo 等配置
- `application-uat.properties`：UAT 环境配置
- `logback-spring.xml`：日志输出格式与级别

> 数据库连接、AI 模型相关密钥等敏感信息建议通过 **Apollo 配置中心** 下发，避免硬编码到代码仓库。

## 📂 日志

日志默认输出到 `/data/applogs/observation-ai/` 目录，具体规则参见 `logback-spring.xml`。

## 🤝 贡献

1. Fork 本仓库并基于 `master` 创建特性分支。
2. 提交代码前请保证：
   - 通过本地 `mvn clean install`。
   - 遵循项目现有的代码风格与分层规范。
3. 提交 Merge Request 并关联对应需求/缺陷单。

## 📮 联系方式

如有问题或建议，欢迎在内部 OA / 工作群中联系工程 Owner。