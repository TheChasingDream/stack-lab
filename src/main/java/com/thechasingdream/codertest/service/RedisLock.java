package com.thechasingdream.codertest.service;

import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 基于 Redis 的分布式互斥锁：SET NX + 过期时间加锁，Lua 校验持有者后释放。
 * 用于多实例部署下跨进程互斥；锁值随机 token，避免误删其他持有者的锁。
 */
@Component
public class RedisLock {

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then\n"
                    + "  return redis.call('DEL', KEYS[1])\n"
                    + "end\n"
                    + "return 0",
            Long.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 尝试获取锁；成功返回持有凭证，已被占用返回 null。
     */
    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        Boolean success = stringRedisTemplate.opsForValue().setIfAbsent(key, token, ttl);
        return Boolean.TRUE.equals(success) ? token : null;
    }

    /**
     * 仅当当前持有者 token 与锁值一致时删除锁。
     */
    public void unlock(String key, String token) {
        if (token == null) {
            return;
        }
        stringRedisTemplate.execute(RELEASE_SCRIPT, List.of(key), token);
    }
}
