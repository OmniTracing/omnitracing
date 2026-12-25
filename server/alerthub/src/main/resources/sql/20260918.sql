-- 告警策略表新增策略类型与告警规则id字段，用于区分全局告警分配策略和针对单个告警规则ID的策略
ALTER TABLE `hub_alert_strategy_config` ADD COLUMN `type` int NOT NULL DEFAULT 1 COMMENT '策略类型（1全局策略，2指定告警规则策略）' AFTER `status`;

