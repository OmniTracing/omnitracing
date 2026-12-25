package io.omnitracing.observation.ai.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 智能诊断相关配置类（原 Apollo，现由 ConfigMap 挂载的 properties 提供）。
 */
@Configuration
@Getter
public class DiagnosisAppConfig {

    @Value("${diagnosis.enabled:true}")
    private boolean enabled;

    //平台用户对话使用的agentId
    @Value("${diagnosis.user.chat.agent.id:}")
    private String userChatAgentId;

    //系统内部对话使用的agentId
    @Value("${diagnosis.system.chat.agent.id:}")
    private String systemChatAgentId;

    /**
     * Agent 服务端基础地址。
     *
     * <p>该键过去在配置中心与 properties 中都有值，但代码从未读取——客户端把内部地址
     * 写死在 {@code KnotAgentClient} 构造器里，配置被静默忽略。此处补上绑定，
     * 并且不给默认值：缺失即启动失败，避免再次"配了不生效"。</p>
     */
    @Value("${diagnosis.agent.endpoint:}")
    private String agentEndpoint;

    @Value("${diagnosis.agent.token:}")
    private String agentToken;

    @Value("${diagnosis.agent.team-user:}")
    private String agentTeamUser;

    @Value("${diagnosis.agent.default-model:deepseek-v3.1}")
    private String agentDefaultModel;

    @Value("${diagnosis.agent.timeout:300}")
    private Integer agentTimeout;

    @Value("${diagnosis.agent.qpm-limit:10}")
    private Integer agentQpmLimit;

    // ===== Dify 工作流配置(阻塞式,与 Knot Agent SSE 独立) =====

    /** Dify 工作流是否启用。 */
    @Value("${diagnosis.workflow.enabled:false}")
    private boolean workflowEnabled;

    /** Dify 工作流服务基础地址。 */
    @Value("${diagnosis.workflow.endpoint:}")
    private String workflowEndpoint;

    /** Dify 工作流 Bearer token（由 Apollo 安全配置提供）。 */
    @Value("${diagnosis.workflow.token:}")
    private String workflowToken;

    /** Dify 工作流请求中携带的固定团队用户。 */
    @Value("${diagnosis.workflow.team-user:}")
    private String workflowTeamUser;

    /** Dify 工作流请求超时(秒)。 */
    @Value("${diagnosis.workflow.timeout:300}")
    private Integer workflowTimeout;

    @Value("${diagnosis.web.path-prefix:}")
    private String webPathPrefix;

    /**
     * CORS 白名单(M1.6:{@code CorsConfig} 已移除,CORS 由 {@link WebConfig} 统一处理;
     * 当前无消费方)。
     *
     * <p>原为 {@code @ApolloJsonValue}（Apollo 专有，按 JSON 反序列化）。改为 Spring 原生
     * 逗号分隔列表：配置写法由 {@code ["a","b"]} 变为 {@code a,b}。</p>
     */
    @Value("${diagnosis.web.cors-origins:}")
    private List<String> corsOrigins;

    /**
     * 告警来源映射。原 {@code @ApolloJsonValue}，当前无消费方。
     * 改为 Spring 原生 map 绑定：{@code diagnosis.ingest.source-mapping.<key>=<value>}。
     */
    private Map<String, String> sourceMapping = Collections.emptyMap();

    /** 告警级别枚举。原 {@code @ApolloJsonValue}，改为逗号分隔，默认值不变。 */
    @Value("${diagnosis.alert.severity-enum:critical,warning,info}")
    private List<String> severityEnums;

    // ===== 模块 D 限流配置(新增) =====

    /** 限流实现模式:{@code redis}(默认,基于 Redis GCRA)/ {@code local}(JVM 本地 Guava RateLimiter)。 */
    @Value("${diagnosis.limit.mode:redis}")
    private String limitMode;

    /** 限流统计窗口大小(秒),与 {@link #agentQpmLimit} 共同换算 QPM 速率。 */
    @Value("${diagnosis.limit.window-seconds:60}")
    private Integer limitWindowSeconds;

    /** Redis 限流 key 的应用命名空间。 */
    @Value("${diagnosis.limit.namespace.application:observation-ai}")
    private String limitNamespaceApplication;

    /** Redis 限流 key 的环境命名空间。 */
    @Value("${diagnosis.limit.namespace.environment:default}")
    private String limitNamespaceEnvironment;

    /** Redis QPM 限流降级后的恢复探测间隔(ms)。 */
    @Value("${diagnosis.limit.redis-probe-interval-ms:5000}")
    private Long limitRedisProbeIntervalMs;

    /** GCRA 突发容量:允许瞬间并发通过的最大请求数(稳态空闲时生效)。默认 3。 */
    @Value("${diagnosis.limit.gcra-burst:3}")
    private Integer limitGcraBurst;

    /** 规则维度并发上限:同一 hit_rule_id 同时在跑的任务数(M2.1 模块 I)。默认 5。 */
    @Value("${diagnosis.limit.rule-concurrency.max:5}")
    private Integer ruleConcurrencyMax;

    /** 同一个 Agent ID 允许同时运行的最大对话数。 */
    @Value("${diagnosis.limit.agent-concurrency.max:3}")
    private Integer agentConcurrencyMax;

    /** 服务维度并发上限:同一 serviceName 同时在跑的任务数(M2.1 模块 I)。默认 3。 */
    @Value("${diagnosis.limit.service-concurrency.max:3}")
    private Integer serviceConcurrencyMax;

    /** Redisson 单机地址,形如 {@code redis://host:port};为空时 Redis 限流不启用,自动降级到本地。 */
    @Value("${diagnosis.redis.address:}")
    private String redisAddress;

    /** Redisson 连接 + 读写超时(ms),默认 3000。 */
    @Value("${diagnosis.redis.connection-timeout:3000}")
    private Integer redisConnectionTimeout;

    /** Redis database index,默认 0。 */
    @Value("${diagnosis.redis.database:0}")
    private Integer redisDatabase;

    /** Redis 密码,为空时不校验。 */
    @Value("${diagnosis.redis.password:}")
    private String redisPassword;

    // ===== 模块 F 运行时配置(新增) =====

    /** Agent 并发槽位 TTL 基数(秒),Redis 实际过期时间为该值的 5 倍。默认 300。 */
    @Value("${diagnosis.agent.lease-seconds:300}")
    private Integer agentLeaseSeconds;

    /** Agent 任务最大重试次数,启动巡检时 retry_count 超此值置 failed。默认 3。 */
    @Value("${diagnosis.agent.retry.max-attempts:3}")
    private Integer agentRetryMaxAttempts;

    /** Agent 运行线程池核心线程数。默认 4。 */
    @Value("${diagnosis.thread-pool.core:4}")
    private Integer threadPoolCore;

    /** Agent 运行线程池最大线程数。默认 8。 */
    @Value("${diagnosis.thread-pool.max:8}")
    private Integer threadPoolMax;

    /** Agent 运行线程池队列容量。默认 200。 */
    @Value("${diagnosis.thread-pool.queue:200}")
    private Integer threadPoolQueue;

    // ===== AI对话模块线程池配置 =====

    @Value("${ai.async.core-pool-size:20}")
    private Integer aiAsyncCorePoolSize;

    @Value("${ai.async.max-pool-size:36}")
    private Integer aiAsyncMaxPoolSize;

    @Value("${ai.async.queue-capacity:128}")
    private Integer aiAsyncQueueCapacity;

    @Value("${ai.async.shutdown-seconds:60}")
    private Integer aiAsyncShutdownSeconds;


    // ===== 调用第三方工具，精简诊断结论 异步线程池配置 =====

    @Value("${workflow.async.core-pool-size:20}")
    private Integer workflowAsyncCorePoolSize;

    @Value("${workflow.async.max-pool-size:36}")
    private Integer workflowAsyncMaxPoolSize;

    @Value("${workflow.async.queue-capacity:128}")
    private Integer workflowAsyncQueueCapacity;


    // ===== 模块 F 流式 SSE 临时存储配置(新增) =====

    /** SSE 流式 chunk 在 Redis Sorted Set 中的最大保留条数,超过自动淘汰旧数据。默认 5000。 */
    @Value("${diagnosis.stream.maxlen:5000}")
    private Integer streamMaxlen;

    /** SSE 流式 chunk Redis 临时保留时长(分钟),任务结束后该时长内可断线重连续读。默认 30。 */
    @Value("${diagnosis.stream.ttl-minutes:30}")
    private Integer streamTtlMinutes;

    @Value("${ai.conversation.background:上一轮的对话内容是:%s}")
    private String aiConversationBackground;

}