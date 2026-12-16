package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 认证接口限流：按用户名 / 客户端 IP 固定窗口计数，防止登录暴力尝试与批量注册。
 */
@Component
public class AuthRateLimiter {

    /** 单个用户名 5 分钟内最多尝试次数 */
    private static final int LOGIN_MAX_PER_USERNAME = 10;
    private static final Duration LOGIN_USERNAME_WINDOW = Duration.ofMinutes(5);

    /** 单个 IP 5 分钟内最多登录尝试次数 */
    private static final int LOGIN_MAX_PER_IP = 30;
    private static final Duration LOGIN_IP_WINDOW = Duration.ofMinutes(5);

    /** 单个 IP 每小时最多注册次数 */
    private static final int REGISTER_MAX_PER_IP = 5;
    private static final Duration REGISTER_IP_WINDOW = Duration.ofHours(1);

    /** 用户名长度上限，避免超长用户名制造大 Redis key */
    private static final int MAX_USERNAME_KEY_LENGTH = 64;

    @Resource
    private FixedWindowCounter counter;

    public void checkLogin(String username, String clientIp) {
        String normalizedUser = username == null ? "" : username.trim();
        if (normalizedUser.length() > MAX_USERNAME_KEY_LENGTH) {
            normalizedUser = normalizedUser.substring(0, MAX_USERNAME_KEY_LENGTH);
        }
        long userCount = counter.increment("rate:login:user:" + normalizedUser, LOGIN_USERNAME_WINDOW);
        if (userCount > LOGIN_MAX_PER_USERNAME) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "登录尝试过于频繁，请稍后再试");
        }
        long ipCount = counter.increment("rate:login:ip:" + clientIp, LOGIN_IP_WINDOW);
        if (ipCount > LOGIN_MAX_PER_IP) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "登录尝试过于频繁，请稍后再试");
        }
    }

    public void checkRegister(String clientIp) {
        long count = counter.increment("rate:register:ip:" + clientIp, REGISTER_IP_WINDOW);
        if (count > REGISTER_MAX_PER_IP) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "注册过于频繁，请稍后再试");
        }
    }

    /**
     * 取客户端 IP：优先使用反向代理覆盖写入的 X-Real-IP（见 DEPLOYMENT.md 的 Nginx 模板），
     * 否则回退到连接地址。后端不应绕过反向代理直接暴露到公网。
     */
    public static String resolveClientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank() && realIp.length() <= 45) {
            return realIp.trim();
        }
        String remoteAddr = request.getRemoteAddr();
        return remoteAddr == null ? "unknown" : remoteAddr;
    }
}
