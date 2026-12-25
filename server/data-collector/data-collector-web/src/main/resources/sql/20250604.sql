alter table `t_paas_instance` add secret_status varchar(10) default 'enabled' comment 'enabled:启用，disabled:禁用';
alter table `t_paas_instance` add secret_id varchar(100) default null comment '应用ID';
alter table `t_paas_instance` add secret_key varchar(100) default null comment '密钥';
alter table `t_paas_app_key` add endpoint varchar(30) default null comment '腾讯云地址';

