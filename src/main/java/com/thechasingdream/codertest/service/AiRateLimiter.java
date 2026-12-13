package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * AI 接口限流：按用户 + 固定时间窗计数，防止刷 LLM 额度
 */
@Component
public class AiRateLimiter {

    /** 每个窗口允许的最大 AI 调用次数 */
    private static final int MAX_PER_WINDOW = 10;
    /** 窗口大小（分钟） */
    private static final long WINDOW_MINUTES = 1;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 校验用户当前窗口内的 AI 调用配额，超出则抛 42900
     */
    public void check(Long userId) {
        // ① 计算"当前分钟桶"：同一分钟内的请求落在同一个 key
        long window = System.currentTimeMillis() / (WINDOW_MINUTES * 60_000);

        // ② key 里带 userId + 窗口 → 每个用户每个窗口一个独立计数
        String key = "rate:ai:" + userId + ":" + window;

        // ③ 原子自增，返回自增后的值（Redis 单线程，多实例并发也安全）
        Long count = stringRedisTemplate.opsForValue().increment(key);

        // ④ 第一次（count==1）时设置过期，防止 key 永远堆积在 Redis
        if (count != null && count == 1) {
            // 首次计数时设置过期，避免 key 永久驻留
            stringRedisTemplate.expire(key, Duration.ofMinutes(WINDOW_MINUTES * 2));
        }

        // ⑤ 超过阈值 → 抛业务异常（带 42900），由全局处理器返回给前端
        if (count != null && count > MAX_PER_WINDOW) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS.getCode(),
                    ErrorCode.TOO_MANY_REQUESTS.getMessage());
        }
    }
}
