-- OmniTracing built-in SYSTEM metric metadata initialization
-- Covers 14 standard metric groups across 4 categories: APM, HOST, PASS, FRONT.
-- Idempotent: uses explicit deterministic IDs with INSERT IGNORE.
-- All metric_alias and label_alias values satisfy ^[\p{L}A-Za-z][\p{L}A-Za-z0-9_]*$.

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1. Metric Groups (IDs 1001 - 1014)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO `metric_group`
  (`id`, `metric_group_key`, `metric_group_alias`, `target_id`, `metric_group_source`, `metric_group_category`, `deleted`, `create_by`, `update_by`)
VALUES
  (1001, 'apm_http_server',    'HTTP服务端监控',     '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1002, 'apm_http_client',    'HTTP客户端监控',     '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1003, 'apm_dubbo_provider', 'Dubbo服务端监控',    '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1004, 'apm_dubbo_consumer', 'Dubbo客户端监控',    '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1005, 'apm_jvm',            'JVM运行时监控',      '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1006, 'apm_db_sql',         '数据库与SQL监控',    '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1007, 'apm_kafka',          'Kafka客户端监控',    '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1008, 'apm_llm',            'LLM与AI调用监控',    '', 'SYSTEM', 'APM',   0, 'system', 'system'),
  (1009, 'system_host',        '主机与容器资源监控', '', 'SYSTEM', 'HOST',  0, 'system', 'system'),
  (1010, 'paas_middleware',    'PaaS中间件监控',     '', 'SYSTEM', 'PASS',  0, 'system', 'system'),
  (1011, 'fe_error',           '前端错误与PV监控',   '', 'SYSTEM', 'FRONT', 0, 'system', 'system'),
  (1012, 'fe_api',             '前端接口监控',       '', 'SYSTEM', 'FRONT', 0, 'system', 'system'),
  (1013, 'fe_assets_speed',    '前端静态资源监控',   '', 'SYSTEM', 'FRONT', 0, 'system', 'system'),
  (1014, 'fe_performance',     '前端页面性能监控',   '', 'SYSTEM', 'FRONT', 0, 'system', 'system');

-- ---------------------------------------------------------------------------
-- 2. Metric Definitions (IDs 10001+)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO `metric_registry`
  (`id`, `metric_group_id`, `metric_key`, `metric_type`, `metric_alias`, `unit`, `data_type`, `compute_type`, `quantile_value`, `group_type`, `namespace`, `sub_query_metrics`, `composite_metric_expression`, `metric_registry_source`, `display`, `deleted`, `create_by`, `update_by`)
VALUES
  -- 1001: apm_http_server
  (10001, '1001', 'http_server_duration_count',  'SIMPLE',  'HTTP请求QPS',        'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10002, '1001', 'http_server_duration_sum',    'SIMPLE',  'HTTP请求总耗时',     'ms',      'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 0, 0, 'system', 'system'),
  (10003, '1001', 'http_server_duration_bucket', 'SIMPLE',  'HTTP响应耗时P95',    'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10004, '1001', 'http_server_duration_bucket', 'SIMPLE',  'HTTP响应耗时P99',    'ms',      'HISTOGRAM', 'QUANTILE', 99,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10005, '1001', '',                            'COMPLEX', 'HTTP平均耗时',       'ms',      '',          '',         NULL, NULL,   '', NULL, '$m10002 / $m10001', 'SYSTEM', 1, 0, 'system', 'system'),
  (10006, '1001', '',                            'COMPLEX', 'HTTP错误率',         'percent', '',          '',         NULL, NULL,   '', '[{"metric_alias":"HTTP请求QPS","metric_id":10001,"label_filters":[{"label_key":"http_status_code","op":"=~","values":["5.."]}]}]', '$0 / $m10001 * 100', 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1002: apm_http_client
  (10011, '1002', 'http_client_duration_count',  'SIMPLE',  'HTTP主调QPS',        'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10012, '1002', 'http_client_duration_sum',    'SIMPLE',  'HTTP主调总耗时',     'ms',      'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 0, 0, 'system', 'system'),
  (10013, '1002', 'http_client_duration_bucket', 'SIMPLE',  'HTTP主调耗时P95',    'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10014, '1002', 'http_client_duration_bucket', 'SIMPLE',  'HTTP主调耗时P99',    'ms',      'HISTOGRAM', 'QUANTILE', 99,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10015, '1002', '',                            'COMPLEX', 'HTTP主调平均耗时',   'ms',      '',          '',         NULL, NULL,   '', NULL, '$m10012 / $m10011', 'SYSTEM', 1, 0, 'system', 'system'),
  (10016, '1002', '',                            'COMPLEX', 'HTTP主调错误率',     'percent', '',          '',         NULL, NULL,   '', '[{"metric_alias":"HTTP主调QPS","metric_id":10011,"label_filters":[{"label_key":"http_status_code","op":"=~","values":["5.."]}]}]', '$0 / $m10011 * 100', 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1003: apm_dubbo_provider
  (10021, '1003', 'dubbo_provider_requests_total',                'SIMPLE',  'Dubbo被调QPS',          'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10022, '1003', 'dubbo_provider_requests_failed_total',         'SIMPLE',  'Dubbo被调失败QPS',      'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10023, '1003', 'dubbo_provider_requests_timeout_total',        'SIMPLE',  'Dubbo被调超时QPS',      'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10024, '1003', 'dubbo_provider_rt_milliseconds_histogram_bucket', 'SIMPLE', 'Dubbo被调耗时P95',    'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10025, '1003', 'dubbo_provider_rt_milliseconds_histogram_bucket', 'SIMPLE', 'Dubbo被调耗时P99',    'ms',      'HISTOGRAM', 'QUANTILE', 99,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10026, '1003', '',                                             'COMPLEX', 'Dubbo被调错误率',       'percent', '',          '',         NULL, NULL,   '', NULL, '$m10022 / $m10021 * 100', 'SYSTEM', 1, 0, 'system', 'system'),
  (10027, '1003', 'dubbo_thread_pool_active_size',                'SIMPLE',  'Dubbo活跃线程数',       'short',   'GAUGE',     'ORIGIN',   NULL, 'MAX',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10028, '1003', 'dubbo_thread_pool_queue_size',                 'SIMPLE',  'Dubbo线程池队列长度',   'short',   'GAUGE',     'ORIGIN',   NULL, 'MAX',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1004: apm_dubbo_consumer
  (10031, '1004', 'dubbo_consumer_requests_total',                'SIMPLE',  'Dubbo主调QPS',          'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10032, '1004', 'dubbo_consumer_requests_failed_total',         'SIMPLE',  'Dubbo主调失败QPS',      'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10033, '1004', 'dubbo_consumer_requests_timeout_total',        'SIMPLE',  'Dubbo主调超时QPS',      'qps',     'COUNTER',   'RATE',     NULL, 'SUM',  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10034, '1004', 'dubbo_consumer_rt_milliseconds_histogram_bucket', 'SIMPLE', 'Dubbo主调耗时P95',    'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10035, '1004', 'dubbo_consumer_rt_milliseconds_histogram_bucket', 'SIMPLE', 'Dubbo主调耗时P99',    'ms',      'HISTOGRAM', 'QUANTILE', 99,   NULL,   '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10036, '1004', '',                                             'COMPLEX', 'Dubbo主调错误率',       'percent', '',          '',         NULL, NULL,   '', NULL, '$m10032 / $m10031 * 100', 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1005: apm_jvm
  (10041, '1005', 'process_runtime_jvm_cpu_utilization',        'SIMPLE',  'JVM_CPU利用率',       'percentunit', 'GAUGE',     'ORIGIN',   NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10042, '1005', 'process_runtime_jvm_memory_usage',           'SIMPLE',  'JVM内存使用量',       'bytes',       'GAUGE',     'ORIGIN',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10043, '1005', 'process_runtime_jvm_memory_limit',           'SIMPLE',  'JVM内存上限',         'bytes',       'GAUGE',     'ORIGIN',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10044, '1005', '',                                           'COMPLEX', 'JVM内存使用率',       'percent',     '',          '',         NULL, NULL,  '', NULL, '$m10042 / $m10043 * 100', 'SYSTEM', 1, 0, 'system', 'system'),
  (10045, '1005', 'process_runtime_jvm_threads_count',          'SIMPLE',  'JVM线程数',           'short',       'GAUGE',     'ORIGIN',   NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10046, '1005', 'process_runtime_jvm_classes_current_loaded', 'SIMPLE',  'JVM已加载类数',       'short',       'GAUGE',     'ORIGIN',   NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10047, '1005', 'process_runtime_jvm_gc_duration_count',      'SIMPLE',  'JVM_GC次数增量',      'times',       'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10048, '1005', 'process_runtime_jvm_gc_duration_bucket',     'SIMPLE',  'JVM_GC耗时P99',       'ms',          'HISTOGRAM', 'QUANTILE', 99,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1006: apm_db_sql
  (10051, '1006', 'sql_execute_histogram_count',           'SIMPLE',  'SQL执行QPS',           'qps',   'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10052, '1006', 'sql_execute_histogram_sum',             'SIMPLE',  'SQL执行总耗时',        'ms',    'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 0, 0, 'system', 'system'),
  (10053, '1006', 'sql_execute_histogram_bucket',          'SIMPLE',  'SQL执行耗时P95',       'ms',    'HISTOGRAM', 'QUANTILE', 95,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10054, '1006', 'sql_execute_histogram_bucket',          'SIMPLE',  'SQL执行耗时P99',       'ms',    'HISTOGRAM', 'QUANTILE', 99,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10055, '1006', '',                                      'COMPLEX', 'SQL平均耗时',          'ms',    '',          '',         NULL, NULL,  '', NULL, '$m10052 / $m10051', 'SYSTEM', 1, 0, 'system', 'system'),
  (10056, '1006', 'sql_error_counter',                     'SIMPLE',  'SQL错误速率',          'qps',   'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10057, '1006', 'db_client_connections_usage',           'SIMPLE',  '数据库连接池使用量',   'short', 'GAUGE',     'ORIGIN',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10058, '1006', 'db_client_connections_pending_requests','SIMPLE',  '数据库等待连接请求数', 'short', 'GAUGE',     'ORIGIN',   NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1007: apm_kafka
  (10061, '1007', 'kafka_producer_record_error_total',  'SIMPLE', 'Kafka发送错误速率',   'qps',             'COUNTER', 'RATE',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10062, '1007', 'kafka_producer_record_retry_total',  'SIMPLE', 'Kafka发送重试速率',   'qps',             'COUNTER', 'RATE',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10063, '1007', 'kafka_consumer_records_lag',         'SIMPLE', 'Kafka消费堆积量',     'short',           'GAUGE',   'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10064, '1007', 'kafka_consumer_records_consumed_rate','SIMPLE','Kafka消费速率',       'records_per_sec', 'GAUGE',   'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10065, '1007', 'kafka_consumer_fetch_latency_max',   'SIMPLE', 'Kafka拉取最大延迟',   'ms',              'GAUGE',   'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1008: apm_llm
  (10071, '1008', 'gen_ai_client_operation_duration_count',  'SIMPLE', 'LLM调用QPS',          'qps',   'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10072, '1008', 'gen_ai_client_operation_duration_bucket', 'SIMPLE', 'LLM调用耗时P95',      'ms',    'HISTOGRAM', 'QUANTILE', 95,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10073, '1008', 'gen_ai_client_operation_duration_bucket', 'SIMPLE', 'LLM调用耗时P99',      'ms',    'HISTOGRAM', 'QUANTILE', 99,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10074, '1008', 'gen_ai_usage_input_tokens_sum',           'SIMPLE', 'LLM输入Token速率',    'qps',   'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10075, '1008', 'gen_ai_usage_output_tokens_sum',          'SIMPLE', 'LLM输出Token速率',    'qps',   'COUNTER',   'RATE',     NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10076, '1008', 'gen_ai_server_time_to_first_token_sum',   'SIMPLE', 'LLM首字延迟增量',     'ms',    'COUNTER',   'INCREASE', NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10077, '1008', 'executor_active',                         'SIMPLE', '线程池活跃任务数',    'short', 'GAUGE',     'ORIGIN',   NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10078, '1008', 'executor_queued',                         'SIMPLE', '线程池排队任务数',    'short', 'GAUGE',     'ORIGIN',   NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1009: system_host
  (10081, '1009', 'system_cpu_utilization',     'SIMPLE', 'CPU利用率',        'percentunit', 'GAUGE',   'ORIGIN', NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10082, '1009', 'system_cpu_load_average_1m', 'SIMPLE', '1分钟系统负载',    'count',       'GAUGE',   'ORIGIN', NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10083, '1009', 'system_cpu_load_average_5m', 'SIMPLE', '5分钟系统负载',    'count',       'GAUGE',   'ORIGIN', NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10084, '1009', 'system_memory_utilization',  'SIMPLE', '内存利用率',       'percentunit', 'GAUGE',   'ORIGIN', NULL, 'AVG', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10085, '1009', 'system_memory_usage',        'SIMPLE', '内存使用量',       'bytes',       'GAUGE',   'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10086, '1009', 'system_filesystem_usage',    'SIMPLE', '文件系统使用量',   'bytes',       'GAUGE',   'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10087, '1009', 'system_network_io',          'SIMPLE', '网络IO吞吐',       'Bps',         'COUNTER', 'RATE',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10088, '1009', 'system_network_errors',      'SIMPLE', '网络错误速率',     'qps',         'COUNTER', 'RATE',   NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10089, '1009', 'system_network_connections', 'SIMPLE', '网络连接数',       'short',       'GAUGE',   'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1010: paas_middleware
  (10091, '1010', 'paas_cdb_cpu_use_rate',    'SIMPLE', 'CDB_CPU利用率',      'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10092, '1010', 'paas_cdb_memory_use_rate', 'SIMPLE', 'CDB内存利用率',      'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10093, '1010', 'paas_cdb_qps',             'SIMPLE', 'CDB每秒查询数',      'qps',     'GAUGE', 'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10094, '1010', 'paas_cdb_slow_queries',    'SIMPLE', 'CDB慢查询数',        'times',   'GAUGE', 'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10095, '1010', 'paas_redis_cpu_util',      'SIMPLE', 'Redis_CPU利用率',    'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10096, '1010', 'paas_redis_mem_util',      'SIMPLE', 'Redis内存利用率',    'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10097, '1010', 'paas_redis_qps',           'SIMPLE', 'Redis每秒请求数',    'qps',     'GAUGE', 'ORIGIN', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10098, '1010', 'paas_es_cpu_util',         'SIMPLE', 'ES_CPU利用率',       'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10099, '1010', 'paas_es_jvm_mem_util',     'SIMPLE', 'ES_JVM内存利用率',   'percent', 'GAUGE', 'ORIGIN', NULL, 'MAX', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1011: fe_error (aligned with FrontendMetricRegistry)
  (10101, '1011', 'fe_pv_log_cnt',              'SIMPLE', '前端页面访问量PV',   'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10102, '1011', 'fe_normal_js_err_cnt',       'SIMPLE', 'JS执行错误数',       'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10103, '1011', 'fe_normal_promise_err_cnt',  'SIMPLE', 'Promise异常数',      'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10104, '1011', 'fe_normal_ajax_err_cnt',     'SIMPLE', 'Ajax请求异常数',     'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10105, '1011', 'fe_normal_js_load_err_cnt',  'SIMPLE', 'JS加载错误数',       'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10106, '1011', 'fe_normal_css_load_err_cnt', 'SIMPLE', 'CSS加载错误数',      'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10107, '1011', 'fe_normal_pic_load_err_cnt', 'SIMPLE', '图片加载异常数',     'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10108, '1011', 'fe_normal_blank_screen_cnt', 'SIMPLE', '白屏错误数',         'times', 'COUNTER', 'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1012: fe_api (aligned with FrontendMetricRegistry)
  (10111, '1012', 'fe_api_log_cnt',          'SIMPLE',  '前端API总请求数',     'times',   'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10112, '1012', 'fe_api_status_err_cnt',   'SIMPLE',  'HTTP状态码失败数',    'times',   'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10113, '1012', 'fe_api_retcode_err_cnt',  'SIMPLE',  '返回码失败数',        'times',   'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10114, '1012', 'fe_api_duration_bucket',  'SIMPLE',  '前端API耗时P95',      'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10115, '1012', '',                        'COMPLEX', '前端API失败率',       'percent', '',          '',         NULL, NULL,  '', NULL, '($m10112 + $m10113) / $m10111 * 100', 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1013: fe_assets_speed (aligned with FrontendMetricRegistry)
  (10121, '1013', 'fe_assets_speed_log_cnt',         'SIMPLE',  '静态资源请求总数',   'times',   'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10122, '1013', 'fe_assets_speed_status_succ_cnt', 'SIMPLE',  '静态资源请求成功数', 'times',   'COUNTER',   'INCREASE', NULL, 'SUM', '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10123, '1013', 'fe_assets_speed_duration_bucket', 'SIMPLE',  '静态资源耗时P95',    'ms',      'HISTOGRAM', 'QUANTILE', 95,   NULL,  '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system'),
  (10124, '1013', '',                                'COMPLEX', '静态资源加载成功率', 'percent', '',          '',         NULL, NULL,  '', NULL, '$m10122 / $m10121 * 100', 'SYSTEM', 1, 0, 'system', 'system'),

  -- 1014: fe_performance (aligned with FrontendMetricRegistry)
  (10131, '1014', 'fe_page_performance_firstScreenTiming_bucket', 'SIMPLE', '首屏渲染耗时P95', 'ms', 'HISTOGRAM', 'QUANTILE', 95, NULL, '', NULL, NULL, 'SYSTEM', 1, 0, 'system', 'system');

-- ---------------------------------------------------------------------------
-- 3. Metric Labels (IDs 20001+)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO `metric_label`
  (`id`, `metric_group_id`, `label_key`, `metric_label_source`, `label_alias`, `deleted`, `create_by`, `update_by`)
VALUES
  -- 1001: apm_http_server
  (20001, '1001', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20002, '1001', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20003, '1001', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20004, '1001', 'http_route',          'SYSTEM', '接口路由',     0, 'system', 'system'),
  (20005, '1001', 'http_method',         'SYSTEM', '请求方法',     0, 'system', 'system'),
  (20006, '1001', 'http_status_code',    'SYSTEM', 'HTTP状态码',   0, 'system', 'system'),

  -- 1002: apm_http_client
  (20011, '1002', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20012, '1002', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20013, '1002', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20014, '1002', 'net_peer_name',       'SYSTEM', '目标地址',     0, 'system', 'system'),
  (20015, '1002', 'http_method',         'SYSTEM', '请求方法',     0, 'system', 'system'),
  (20016, '1002', 'http_status_code',    'SYSTEM', 'HTTP状态码',   0, 'system', 'system'),

  -- 1003: apm_dubbo_provider
  (20021, '1003', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20022, '1003', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20023, '1003', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20024, '1003', 'interface',           'SYSTEM', '接口名',       0, 'system', 'system'),
  (20025, '1003', 'method',              'SYSTEM', '方法名',       0, 'system', 'system'),

  -- 1004: apm_dubbo_consumer
  (20031, '1004', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20032, '1004', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20033, '1004', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20034, '1004', 'interface',           'SYSTEM', '接口名',       0, 'system', 'system'),
  (20035, '1004', 'method',              'SYSTEM', '方法名',       0, 'system', 'system'),

  -- 1005: apm_jvm
  (20041, '1005', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20042, '1005', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20043, '1005', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20044, '1005', 'type',                'SYSTEM', '内存类型',     0, 'system', 'system'),
  (20045, '1005', 'pool',                'SYSTEM', '内存池',       0, 'system', 'system'),
  (20046, '1005', 'gc',                  'SYSTEM', 'GC名称',       0, 'system', 'system'),

  -- 1006: apm_db_sql
  (20051, '1006', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20052, '1006', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20053, '1006', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20054, '1006', 'statement_id',        'SYSTEM', 'SQL标识',      0, 'system', 'system'),
  (20055, '1006', 'pool_name',           'SYSTEM', '连接池名',     0, 'system', 'system'),
  (20056, '1006', 'state',               'SYSTEM', '连接状态',     0, 'system', 'system'),

  -- 1007: apm_kafka
  (20061, '1007', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20062, '1007', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20063, '1007', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20064, '1007', 'topic',               'SYSTEM', '主题名',       0, 'system', 'system'),
  (20065, '1007', 'partition',           'SYSTEM', '分区',         0, 'system', 'system'),
  (20066, '1007', 'client_id',           'SYSTEM', '客户端ID',     0, 'system', 'system'),

  -- 1008: apm_llm
  (20071, '1008', 'service_name',         'SYSTEM', '服务名',      0, 'system', 'system'),
  (20072, '1008', 'service_namespace',    'SYSTEM', '环境',        0, 'system', 'system'),
  (20073, '1008', 'service_instance_id',  'SYSTEM', '实例',        0, 'system', 'system'),
  (20074, '1008', 'gen_ai_request_model', 'SYSTEM', '模型名称',    0, 'system', 'system'),
  (20075, '1008', 'gen_ai_operation_name','SYSTEM', '操作名称',    0, 'system', 'system'),
  (20076, '1008', 'gen_ai_system',        'SYSTEM', '模型平台',    0, 'system', 'system'),

  -- 1009: system_host
  (20081, '1009', 'service_name',        'SYSTEM', '服务名',       0, 'system', 'system'),
  (20082, '1009', 'service_namespace',   'SYSTEM', '环境',         0, 'system', 'system'),
  (20083, '1009', 'service_instance_id', 'SYSTEM', '实例',         0, 'system', 'system'),
  (20084, '1009', 'state',               'SYSTEM', '状态',         0, 'system', 'system'),
  (20085, '1009', 'device',              'SYSTEM', '设备名',       0, 'system', 'system'),
  (20086, '1009', 'direction',           'SYSTEM', '方向',         0, 'system', 'system'),
  (20087, '1009', 'mountpoint',          'SYSTEM', '挂载点',       0, 'system', 'system'),

  -- 1010: paas_middleware
  (20091, '1010', 'service_name',      'SYSTEM', '服务名',         0, 'system', 'system'),
  (20092, '1010', 'service_namespace', 'SYSTEM', '环境',           0, 'system', 'system'),
  (20093, '1010', 'paas_type',         'SYSTEM', '中间件类型',     0, 'system', 'system'),
  (20094, '1010', 'instance_id',       'SYSTEM', '实例ID',         0, 'system', 'system'),
  (20095, '1010', 'region',            'SYSTEM', '地域',           0, 'system', 'system'),

  -- 1011: fe_error
  (20101, '1011', 'service_name',      'SYSTEM', '应用名',         0, 'system', 'system'),
  (20102, '1011', 'service_namespace', 'SYSTEM', '环境',           0, 'system', 'system'),
  (20103, '1011', 'page_url',          'SYSTEM', '页面地址',       0, 'system', 'system'),
  (20104, '1011', 'browser',           'SYSTEM', '浏览器',         0, 'system', 'system'),
  (20105, '1011', 'os',                'SYSTEM', '操作系统',       0, 'system', 'system'),

  -- 1012: fe_api
  (20111, '1012', 'service_name',      'SYSTEM', '应用名',         0, 'system', 'system'),
  (20112, '1012', 'service_namespace', 'SYSTEM', '环境',           0, 'system', 'system'),
  (20113, '1012', 'url',               'SYSTEM', '接口地址',       0, 'system', 'system'),
  (20114, '1012', 'status',            'SYSTEM', 'HTTP状态码',     0, 'system', 'system'),
  (20115, '1012', 'retcode',           'SYSTEM', '业务返回码',     0, 'system', 'system'),

  -- 1013: fe_assets_speed
  (20121, '1013', 'service_name',      'SYSTEM', '应用名',         0, 'system', 'system'),
  (20122, '1013', 'service_namespace', 'SYSTEM', '环境',           0, 'system', 'system'),
  (20123, '1013', 'resource_type',     'SYSTEM', '资源类型',       0, 'system', 'system'),
  (20124, '1013', 'url',               'SYSTEM', '资源地址',       0, 'system', 'system'),

  -- 1014: fe_performance
  (20131, '1014', 'service_name',      'SYSTEM', '应用名',         0, 'system', 'system'),
  (20132, '1014', 'service_namespace', 'SYSTEM', '环境',           0, 'system', 'system'),
  (20133, '1014', 'page_url',          'SYSTEM', '页面地址',       0, 'system', 'system'),
  (20134, '1014', 'browser',           'SYSTEM', '浏览器',         0, 'system', 'system');
