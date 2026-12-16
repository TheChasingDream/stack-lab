package com.thechasingdream.codertest.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.thechasingdream.codertest.model.entity.Level;
import com.thechasingdream.codertest.model.enums.LevelPriorityEnum;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 关卡数据清理：每天软删除超期未作答的普通关卡，避免 level 表无限增长。
 * 多实例部署时通过 Redis 锁保证同一时刻只有一个实例执行。
 */
@Component
@Slf4j
public class LevelCleanupTask {

    private static final String LOCK_KEY = "lock:level-cleanup";
    private static final Duration LOCK_TTL = Duration.ofMinutes(10);

    @Resource
    private LevelService levelService;

    @Resource
    private RedisLock redisLock;

    @Value("${app.level-cleanup.enabled:true}")
    private boolean enabled;

    @Value("${app.level-cleanup.retention-days:7}")
    private int retentionDays;

    @Scheduled(cron = "${app.level-cleanup.cron:0 30 3 * * ?}")
    public void scheduledCleanup() {
        if (!enabled) {
            return;
        }
        String lockToken = redisLock.tryLock(LOCK_KEY, LOCK_TTL);
        if (lockToken == null) {
            log.info("关卡清理任务未获取到锁，跳过本次执行");
            return;
        }
        try {
            int removed = cleanupAbandonedLevels();
            if (removed > 0) {
                log.info("关卡清理完成：软删除 {} 个超过 {} 天未作答的普通关卡", removed, retentionDays);
            }
        } catch (Exception e) {
            log.error("关卡清理任务失败", e);
        } finally {
            redisLock.unlock(LOCK_KEY, lockToken);
        }
    }

    /**
     * 软删除创建时间早于保留期、优先级为普通且没有任何作答记录的关卡。
     *
     * @return 被清理的关卡数量
     */
    public int cleanupAbandonedLevels() {
        if (retentionDays <= 0) {
            return 0;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        QueryWrapper<Level> wrapper = new QueryWrapper<>();
        wrapper.eq("priority", LevelPriorityEnum.NORMAL.getValue())
                .lt("createTime", cutoff)
                // 有作答记录（含已逻辑删除的记录）的关卡一律保留
                .notInSql("id", "SELECT levelId FROM user_level WHERE levelId IS NOT NULL");
        long count = levelService.count(wrapper);
        if (count <= 0) {
            return 0;
        }
        levelService.remove(wrapper);
        return (int) Math.min(count, Integer.MAX_VALUE);
    }
}
