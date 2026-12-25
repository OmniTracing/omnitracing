CREATE TABLE `t_alert_retry_error_record` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT,
  `error_body` text COMMENT '告警请求体',
  `notify_users` varchar(1000) DEFAULT NULL COMMENT '告警通知用户',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8 COMMENT='告警重试异常记录表';