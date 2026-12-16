-- 同一用户对同一关卡只允许作答一次：先清理历史重复记录（每个组合保留最早一条），再加唯一索引
-- 执行前请备份 user_level 表
USE `coder-test`;

DELETE ul
FROM user_level ul
         JOIN user_level keep_row
              ON ul.userId = keep_row.userId
                  AND ul.levelId = keep_row.levelId
                  AND ul.id > keep_row.id;

ALTER TABLE `user_level`
    ADD UNIQUE KEY `uk_userId_levelId` (`userId`, `levelId`);
