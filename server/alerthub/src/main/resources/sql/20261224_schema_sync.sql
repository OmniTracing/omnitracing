-- Schema synchronization for alerthub entities (missing tables and columns discovered by full PO/DB audit).

CREATE TABLE IF NOT EXISTS `hub_alert_notify_record` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT,
    `incident_id` varchar(64) DEFAULT '',
    `alert_channels` varchar(255) DEFAULT '',
    `group_notify_set` text,
    `retry_times` int DEFAULT 0,
    `notify_type` varchar(64) DEFAULT '',
    `single_notify_set` text,
    `template_id` bigint DEFAULT NULL,
    `notify_result` text,
    `batch_id` bigint DEFAULT NULL,
    `create_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
    `create_by` varchar(64) NOT NULL DEFAULT '',
    `update_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `update_by` varchar(64) NOT NULL DEFAULT '',
    `deleted` char(1) NOT NULL DEFAULT 'n',
    PRIMARY KEY (`id`),
    KEY `idx_incident_id` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `alert_record` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT,
    `incident_id` varchar(64) DEFAULT '',
    `strategy_id` bigint DEFAULT NULL,
    `alert_content` text,
    `group_id` bigint DEFAULT NULL,
    `level` int DEFAULT 0,
    `handle_status` int DEFAULT 0,
    `upgrade_type` int DEFAULT 0,
    `alert_channel` int DEFAULT 0,
    `handle_user_id` bigint DEFAULT NULL,
    `next_notify_time` datetime DEFAULT NULL,
    `create_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
    `create_by` varchar(64) NOT NULL DEFAULT '',
    `update_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `update_by` varchar(64) NOT NULL DEFAULT '',
    PRIMARY KEY (`id`),
    KEY `idx_incident_id` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `hub_his_data_sync_record` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT,
    `task_name` varchar(128) NOT NULL DEFAULT '',
    `sync_time` varchar(64) DEFAULT '',
    `last_sync_offset` bigint DEFAULT 0,
    `create_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
    `create_by` varchar(64) NOT NULL DEFAULT '',
    `update_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `update_by` varchar(64) NOT NULL DEFAULT '',
    `deleted` char(1) NOT NULL DEFAULT 'n',
    PRIMARY KEY (`id`),
    KEY `idx_task_name` (`task_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE `hub_his_alert_events` ADD COLUMN `deleted` char(1) NOT NULL DEFAULT 'n';

ALTER TABLE `alert_rule` ADD COLUMN `biz_ext_json` text DEFAULT NULL;
ALTER TABLE `alert_rule` ADD COLUMN `notify_users` varchar(1024) DEFAULT '';
ALTER TABLE `alert_rule` ADD COLUMN `rule_type` varchar(64) DEFAULT '';
ALTER TABLE `alert_rule` ADD COLUMN `target_id` varchar(128) DEFAULT '';
ALTER TABLE `alert_rule` ADD COLUMN `dispatch_strategy_id` bigint DEFAULT NULL;

ALTER TABLE `hub_alert_template` ADD COLUMN `edit_type` int DEFAULT 0;
ALTER TABLE `hub_alert_template` ADD COLUMN `project_ids` varchar(1024) DEFAULT '';
