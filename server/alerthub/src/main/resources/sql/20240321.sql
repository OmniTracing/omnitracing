
alter table hub_group_integration ADD COLUMN `status` varchar(20) default 'enabled' comment 'enabled:启用，disabled停用';
