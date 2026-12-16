package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AI 每日调用额度：按日期分桶统计"实际模型调用次数"，含全局上限与单用户上限，
 * 避免多账号绕过按用户分钟限流消耗 LLM 成本。
 * <p>
 * 校验与自增在 Redis Lua 脚本中原子完成，两个计数都未超限才扣减，
 * 被拒绝的请求不会消耗额度。
 */
@Component
public class AiQuotaService {

    /**
     * 返回值：0 允许；1 全局额度已用完；2 个人额度已用完。
     */
    private static final DefaultRedisScript<Long> QUOTA_SCRIPT = new DefaultRedisScript<>(
            "local g = tonumber(redis.call('GET', KEYS[1]) or '0')\n"
                    + "local u = tonumber(redis.call('GET', KEYS[2]) or '0')\n"
                    + "if g >= tonumber(ARGV[1]) then return 1 end\n"
                    + "if u >= tonumber(ARGV[2]) then return 2 end\n"
                    + "local ng = redis.call('INCR', KEYS[1])\n"
                    + "if ng == 1 then redis.call('EXPIRE', KEYS[1], ARGV[3]) end\n"
                    + "local nu = redis.call('INCR', KEYS[2])\n"
                    + "if nu == 1 then redis.call('EXPIRE', KEYS[2], ARGV[3]) end\n"
                    + "return 0",
            Long.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;
    /** key 保留两天，跨日切换后自动失效 */
    private static final long KEY_TTL_SECONDS = Duration.ofDays(2).toSeconds();

    @Value("${app.ai.daily-global-limit:2000}")
    private long dailyGlobalLimit;

    @Value("${app.ai.daily-user-limit:100}")
    private long dailyUserLimit;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 占用一次当日 AI 调用额度；超限抛 42900。
     */
    public void consume(Long userId) {
        String day = LocalDate.now(ZONE).format(DAY_FORMAT);
        String globalKey = "rate:ai:daily:global:" + day;
        String userKey = "rate:ai:daily:user:" + day + ":" + userId;
        Long result = stringRedisTemplate.execute(
                QUOTA_SCRIPT,
                List.of(globalKey, userKey),
                String.valueOf(dailyGlobalLimit),
                String.valueOf(dailyUserLimit),
                String.valueOf(KEY_TTL_SECONDS));
        if (result == null || result == 0L) {
            return;
        }
        if (result == 1L) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "今日 AI 调用总配额已用完，请明天再试");
        }
        throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "今日个人 AI 调用额度已用完，请明天再试");
    }
}
