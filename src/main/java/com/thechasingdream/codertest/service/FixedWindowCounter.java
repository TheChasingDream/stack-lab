package com.thechasingdream.codertest.service;

import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Redis 固定窗口计数器：INCR 与首次 EXPIRE 用 Lua 原子执行，
 * 避免"自增成功但设置过期失败"导致 key 永不过期。
 */
@Component
public class FixedWindowCounter {

    private static final DefaultRedisScript<Long> INCR_WITH_TTL_SCRIPT = new DefaultRedisScript<>(
            "local current = redis.call('INCR', KEYS[1])\n"
                    + "if current == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end\n"
                    + "return current",
            Long.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 对 key 计数 +1 并返回当前窗口计数；首次计数时设置过期时间。
     */
    public long increment(String key, Duration window) {
        long ttlSeconds = Math.max(1, window.toSeconds());
        Long count = stringRedisTemplate.execute(
                INCR_WITH_TTL_SCRIPT, List.of(key), String.valueOf(ttlSeconds));
        return count == null ? 0L : count;
    }
}
