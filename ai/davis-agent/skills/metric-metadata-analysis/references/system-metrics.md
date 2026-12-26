# OmniTracing 内置 SYSTEM 指标元数据完整目录

本目录与 `ui-console` 数据库 `metric_group` / `metric_registry` / `metric_label` 完全同步。调用 `query_metric_series` 时请使用下表中的 **`metric_group_key`** 与 **`metric_alias`**（推荐优先传 `metric_alias`，尤其是 `COMPLEX` 复合指标与分位数指标）。

## 1. `apm_http_server`（HTTP服务端监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `http_route`, `http_method`, `http_status_code`
- **指标清单**：
  - `HTTP请求QPS` (`http_server_duration_count`, unit: `qps`, SIMPLE/RATE)
  - `HTTP响应耗时P95` (`http_server_duration_bucket`, unit: `ms`, SIMPLE/QUANTILE 95)
  - `HTTP响应耗时P99` (`http_server_duration_bucket`, unit: `ms`, SIMPLE/QUANTILE 99)
  - `HTTP平均耗时` (COMPLEX: 总耗时 / QPS, unit: `ms`)
  - `HTTP错误率` (COMPLEX: 5xx QPS / 总 QPS * 100, unit: `percent`)

## 2. `apm_http_client`（HTTP客户端监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `net_peer_name`, `http_method`, `http_status_code`
- **指标清单**：
  - `HTTP主调QPS` (`http_client_duration_count`, unit: `qps`)
  - `HTTP主调耗时P95` (`http_client_duration_bucket`, unit: `ms`)
  - `HTTP主调耗时P99` (`http_client_duration_bucket`, unit: `ms`)
  - `HTTP主调平均耗时` (COMPLEX, unit: `ms`)
  - `HTTP主调错误率` (COMPLEX: 5xx 主调错误率, unit: `percent`)

## 3. `apm_dubbo_provider`（Dubbo服务端监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `interface`, `method`
- **指标清单**：
  - `Dubbo被调QPS` (`dubbo_provider_requests_total`, unit: `qps`)
  - `Dubbo被调失败QPS` (`dubbo_provider_requests_failed_total`, unit: `qps`)
  - `Dubbo被调超时QPS` (`dubbo_provider_requests_timeout_total`, unit: `qps`)
  - `Dubbo被调耗时P95` / `Dubbo被调耗时P99` (`dubbo_provider_rt_milliseconds_histogram_bucket`, unit: `ms`)
  - `Dubbo被调错误率` (COMPLEX, unit: `percent`)
  - `Dubbo活跃线程数` (`dubbo_thread_pool_active_size`, unit: `short`)
  - `Dubbo线程池队列长度` (`dubbo_thread_pool_queue_size`, unit: `short`)

## 4. `apm_dubbo_consumer`（Dubbo客户端监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `interface`, `method`
- **指标清单**：
  - `Dubbo主调QPS` (`dubbo_consumer_requests_total`, unit: `qps`)
  - `Dubbo主调失败QPS` (`dubbo_consumer_requests_failed_total`, unit: `qps`)
  - `Dubbo主调超时QPS` (`dubbo_consumer_requests_timeout_total`, unit: `qps`)
  - `Dubbo主调耗时P95` / `Dubbo主调耗时P99` (`dubbo_consumer_rt_milliseconds_histogram_bucket`, unit: `ms`)
  - `Dubbo主调错误率` (COMPLEX, unit: `percent`)

## 5. `apm_jvm`（JVM运行时监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `type`, `pool`, `gc`
- **指标清单**：
  - `JVM_CPU利用率` (`process_runtime_jvm_cpu_utilization`, unit: `percentunit`)
  - `JVM内存使用量` (`process_runtime_jvm_memory_usage`, unit: `bytes`)
  - `JVM内存上限` (`process_runtime_jvm_memory_limit`, unit: `bytes`)
  - `JVM内存使用率` (COMPLEX, unit: `percent`)
  - `JVM线程数` (`process_runtime_jvm_threads_count`, unit: `short`)
  - `JVM已加载类数` (`process_runtime_jvm_classes_current_loaded`, unit: `short`)
  - `JVM_GC次数增量` (`process_runtime_jvm_gc_duration_count`, unit: `times`)
  - `JVM_GC耗时P99` (`process_runtime_jvm_gc_duration_bucket`, unit: `ms`)

## 6. `apm_db_sql`（数据库与SQL监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `statement_id`, `pool_name`, `state`
- **指标清单**：
  - `SQL执行QPS` (`sql_execute_histogram_count`, unit: `qps`)
  - `SQL执行耗时P95` / `SQL执行耗时P99` (`sql_execute_histogram_bucket`, unit: `ms`)
  - `SQL平均耗时` (COMPLEX, unit: `ms`)
  - `SQL错误速率` (`sql_error_counter`, unit: `qps`)
  - `数据库连接池使用量` (`db_client_connections_usage`, unit: `short`)
  - `数据库等待连接请求数` (`db_client_connections_pending_requests`, unit: `short`)

## 7. `apm_kafka`（Kafka客户端监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `topic`, `partition`, `client_id`
- **指标清单**：
  - `Kafka发送错误速率` (`kafka_producer_record_error_total`, unit: `qps`)
  - `Kafka发送重试速率` (`kafka_producer_record_retry_total`, unit: `qps`)
  - `Kafka消费堆积量` (`kafka_consumer_records_lag`, unit: `short`)
  - `Kafka消费速率` (`kafka_consumer_records_consumed_rate`, unit: `records_per_sec`)
  - `Kafka拉取最大延迟` (`kafka_consumer_fetch_latency_max`, unit: `ms`)

## 8. `apm_llm`（LLM与AI调用监控，`APM`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `gen_ai_request_model`, `gen_ai_operation_name`, `gen_ai_system`
- **指标清单**：
  - `LLM调用QPS` (`gen_ai_client_operation_duration_count`, unit: `qps`)
  - `LLM调用耗时P95` / `LLM调用耗时P99` (`gen_ai_client_operation_duration_bucket`, unit: `ms`)
  - `LLM输入Token速率` / `LLM输出Token速率` (unit: `qps`)
  - `LLM首字延迟增量` (`gen_ai_server_time_to_first_token_sum`, unit: `ms`)
  - `线程池活跃任务数` (`executor_active`, unit: `short`)
  - `线程池排队任务数` (`executor_queued`, unit: `short`)

## 9. `system_host`（主机与容器资源监控，`HOST`）
- **维度标签**：`service_name`, `service_namespace`, `service_instance_id`, `state`, `device`, `direction`, `mountpoint`
- **指标清单**：
  - `CPU利用率` (`system_cpu_utilization`, unit: `percentunit`)
  - `1分钟系统负载` / `5分钟系统负载` (`system_cpu_load_average_1m` / `5m`, unit: `count`)
  - `内存利用率` (`system_memory_utilization`, unit: `percentunit`)
  - `内存使用量` (`system_memory_usage`, unit: `bytes`)
  - `文件系统使用量` (`system_filesystem_usage`, unit: `bytes`)
  - `网络IO吞吐` (`system_network_io`, unit: `Bps`)
  - `网络错误速率` (`system_network_errors`, unit: `qps`)
  - `网络连接数` (`system_network_connections`, unit: `short`)

## 10. `paas_middleware`（PaaS中间件监控，`PASS`）
- **维度标签**：`service_name`, `service_namespace`, `paas_type`, `instance_id`, `region`
- **指标清单**：
  - `CDB_CPU利用率`, `CDB内存利用率`, `CDB每秒查询数`, `CDB慢查询数`
  - `Redis_CPU利用率`, `Redis内存利用率`, `Redis每秒请求数`
  - `ES_CPU利用率`, `ES_JVM内存利用率`

## 11~14. 前端指标组（`FRONT`）
- **`fe_error`**：`前端页面访问量PV`, `JS执行错误数`, `Promise异常数`, `Ajax请求异常数`, `JS加载错误数`, `CSS加载错误数`, `图片加载异常数`, `白屏错误数`
- **`fe_api`**：`前端API总请求数`, `HTTP状态码失败数`, `返回码失败数`, `前端API耗时P95`, `前端API失败率` (COMPLEX)
- **`fe_assets_speed`**：`静态资源请求总数`, `静态资源请求成功数`, `静态资源耗时P95`, `静态资源加载成功率` (COMPLEX)
- **`fe_performance`**：`首屏渲染耗时P95`
