-- Built-in preset alert rule templates for "新建告警规则" (template_top & template_more).
-- Mapped to OmniTracing built-in metric_group (1001..1006) & metric_registry (10001..10058) IDs,
-- using local SVG icons under web/console/public/image/tpl-*.svg.
INSERT IGNORE INTO `alert_rule_template`
  (`id`, `template_name`, `template_description`, `icon`, `template_type`, `rule_type`, `template`, `deleted`, `create_by`, `update_by`)
VALUES
  (
    1,
    '自定义指标监控',
    '服务自定义上报指标告警配置',
    '/image/tpl-custom-metric.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1001,"metric_group_category":"APM","metric_ids":[10001,10006],"relate_dashboard":null,"target_ids":["observe-data-server"],"metric_alert_rule_conditions":[{"metric_registry_id":10001,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"HTTP请求QPS","desc":""},{"metric_registry_id":10006,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"5","unit":"percent","metric_name":"HTTP错误率","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","http_route"],"severity":2},"notify_template_id":3}',
    0, 'system', 'system'
  ),
  (
    2,
    '慢SQL监控告警',
    '慢SQL监控告警',
    '/image/tpl-slow-sql.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1006,"metric_group_category":"APM","metric_ids":[10055],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10055,"main_metric":1,"rule_operator":">=","time_range":"1","time_range_unit":"m","trigger_value":"100","unit":"ms","metric_name":"SQL平均耗时","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]},{"label_key":"sql_command_type","op":"=~","values":["SELECT","INSERT"]}],"label_groups":["service_name","service_instance_id","sql_body_template"],"severity":2},"notify_template_id":6}',
    0, 'system', 'system'
  ),
  (
    3,
    'HTTP被调成功率',
    '针对HTTP被调成功率',
    '/image/tpl-http-rate.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1001,"metric_group_category":"APM","metric_ids":[10006,10001],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10006,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"1","unit":"percent","base_metric_ql":"","operator_express_ql":"","metric_name":"HTTP错误率","desc":""},{"metric_registry_id":10001,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","base_metric_ql":"","operator_express_ql":"","metric_name":"HTTP请求QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","http_route"],"severity":2},"notify_template_id":5}',
    0, 'system', 'system'
  ),
  (
    4,
    'HTTP 被调平均耗时',
    '针对http被调平均耗时',
    '/image/tpl-http-rt.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1001,"metric_group_category":"APM","metric_ids":[10005,10001],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10005,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"1000","unit":"ms","desc":""},{"metric_registry_id":10001,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"HTTP请求QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]},{"label_key":"http_method","op":"=~","values":["GET"]}],"label_groups":["service_name","http_method","http_route"],"severity":2},"notify_template_id":5}',
    0, 'system', 'system'
  ),
  (
    5,
    'Dubbo主调成功率',
    '针对Dubbo主调成功率',
    '/image/tpl-dubbo-rate.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1004,"metric_group_category":"APM","metric_ids":[10036,10031],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10036,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"1","unit":"percent","metric_name":"Dubbo主调错误率","desc":""},{"metric_registry_id":10031,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"Dubbo主调QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","method","interface"],"severity":2},"notify_template_id":4}',
    0, 'system', 'system'
  ),
  (
    6,
    'Dubbo主调耗时',
    'Dubbo主调耗时',
    '/image/tpl-dubbo-rt.svg',
    'template_top',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1004,"metric_group_category":"APM","metric_ids":[10035,10031],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10035,"main_metric":1,"rule_operator":">","time_range":"","time_range_unit":"","trigger_value":"1000","unit":"ms","metric_name":"Dubbo主调耗时P99","desc":""},{"metric_registry_id":10031,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"Dubbo主调QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"interface","op":"=~","values":["io.omnitracing.*"]}],"label_groups":["interface","method","service_name"],"severity":2},"notify_template_id":4}',
    0, 'system', 'system'
  ),
  (
    7,
    'Dubbo被调成功率',
    '针对Dubbo被调成功率',
    '',
    'template_more',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1003,"metric_group_category":"APM","metric_ids":[10021,10026],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10021,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"Dubbo被调QPS","desc":""},{"metric_registry_id":10026,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"1","unit":"percent","metric_name":"Dubbo被调错误率","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","method","interface"],"severity":2},"notify_template_id":4}',
    0, 'system', 'system'
  ),
  (
    8,
    'Dubbo被调耗时',
    'dubbo 被调平均耗时',
    '',
    'template_more',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1003,"metric_group_category":"APM","metric_ids":[10025,10021],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10025,"main_metric":1,"rule_operator":">=","time_range":"1","time_range_unit":"m","trigger_value":"100","unit":"ms","metric_name":"Dubbo被调耗时P99","desc":""},{"metric_registry_id":10021,"main_metric":0,"rule_operator":">=","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","metric_name":"Dubbo被调QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"interface","op":"=~","values":["io.omnitracing.*"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","interface","method"],"severity":2},"notify_template_id":4}',
    0, 'system', 'system'
  ),
  (
    9,
    'HTTP主调成功率',
    'HTTP主调成功率',
    '',
    'template_more',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1002,"metric_group_category":"APM","metric_ids":[10016,10011],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10016,"main_metric":1,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"1","unit":"percent","base_metric_ql":"","operator_express_ql":"","metric_name":"HTTP主调错误率","desc":""},{"metric_registry_id":10011,"main_metric":0,"rule_operator":">","time_range":"1","time_range_unit":"m","trigger_value":"10","unit":"qps","base_metric_ql":"","operator_express_ql":"","metric_name":"HTTP主调QPS","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["data-api-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]}],"label_groups":["service_name","http_url_path"],"severity":2},"notify_template_id":5}',
    0, 'system', 'system'
  ),
  (
    10,
    'JVM线程状态环比上升监控(Blocked)',
    'JVM线程状态环比上升监控',
    '',
    'template_more',
    'promql_metric_group',
    '{"metric_alert_rule":{"metric_group_id":1005,"metric_group_category":"APM","metric_ids":[10045],"relate_dashboard":null,"target_ids":null,"metric_alert_rule_conditions":[{"metric_registry_id":10045,"main_metric":1,"rule_operator":"MomUp","time_range":"","time_range_unit":"","trigger_value":"200","unit":"percent","base_metric_ql":"","operator_express_ql":"","metric_name":"JVM线程数","desc":""},{"metric_registry_id":10045,"main_metric":0,"rule_operator":">=","time_range":"","time_range_unit":"","trigger_value":"5","unit":"short","metric_name":"JVM线程数","desc":""}],"label_filters":[{"label_key":"service_name","op":"=~","values":["observe-data-server"]},{"label_key":"service_namespace","op":"=~","values":["demo"]},{"label_key":"state","op":"=~","values":["blocked"]}],"label_groups":["service_name","service_instance_id"],"severity":2},"notify_template_id":8}',
    0, 'system', 'system'
  ),
  (
    11,
    '日志告警',
    '符合条件日志数超过阈值告警',
    '/image/tpl-log-alert.svg',
    'template_top',
    'vlogs',
    '{"prod":"error_log","cate":"vlogs","notify_template_id":66,"severity":2,"log_alert_rule":{"conditions":[{"field":"service.name","op":"==","values":[]},{"field":"service.namespace","op":"==","values":[]},{"field":"severity","op":"==","values":["ERROR"]}],"group_by":["service.name"],"window_minutes":1,"comparator":">","threshold":1,"sample_log":true,"freq":1}}',
    0, 'system', 'system'
  );
