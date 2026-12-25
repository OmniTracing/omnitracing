-- 新增extra_dimensions字段，用于配置指标的额外维度信息
ALTER TABLE t_paas_metric ADD COLUMN extra_dimensions varchar(512) DEFAULT NULL COMMENT '额外维度配置，JSON格式，例：[{"name":"pod_name","valueTemplate":"${instanceId}-etcd-0"}]';

ALTER table `t_paas_instance` ADD COLUMN `extra_data` json DEFAULT NULL comment '额外数据，JSON格式';
