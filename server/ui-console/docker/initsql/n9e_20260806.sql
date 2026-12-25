
ALTER TABLE `ob_targets` ADD COLUMN `git_url` varchar(512) NOT NULL DEFAULT '' COMMENT 'Git仓库地址' AFTER `probe_type`;
