CREATE TABLE hub_default_alert_rule
(
    id            bigint unsigned not null AUTO_INCREMENT comment 'id',
    service_name          varchar(50)       not  null comment '服务名',
    template_rule_id       int(11)           default  null comment '模板规则ID',
    rule_id       int(11)           default  null comment '规则ID',
    rule_name     varchar(512)      default  null comment '规则名称，冗余字段，方便查看',
    create_at     timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    update_at     timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    deleted       char(1)           not null default 'n' comment '删除标志,n、y',
    UNIQUE KEY `uk` (`service_name`, `template_rule_id`, `deleted`) COMMENT '唯一索引',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 COMMENT='默认告警生成记录表';
