-- 添加管理员功能的数据库迁移脚本
-- 执行时间：2025-09-16

USE `coder-test`;

-- 给用户表添加用户角色字段
ALTER TABLE `user` ADD COLUMN `userRole` VARCHAR(20) DEFAULT 'user' COMMENT '用户角色（user/admin）' AFTER `avatar`;

-- 给关卡表添加优先级字段
ALTER TABLE `level` ADD COLUMN `priority` INT DEFAULT 0 COMMENT '关卡优先级（0-普通，99-推荐，999-精选，9999-置顶）' AFTER `targetSalary`;

-- 添加索引
ALTER TABLE `user` ADD INDEX `idx_userRole` (`userRole`);
ALTER TABLE `level` ADD INDEX `idx_priority` (`priority`);

-- 不预置默认管理员账号（避免 admin/admin123 之类的弱口令随脚本进入生产）。
-- 需要管理员时：先正常注册账号，再手动授权：
-- UPDATE `user` SET `userRole` = 'admin' WHERE `username` = 'your_username';
