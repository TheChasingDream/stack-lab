package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthRateLimiterTest {

    @Mock
    private FixedWindowCounter counter;

    private AuthRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new AuthRateLimiter();
        ReflectionTestUtils.setField(limiter, "counter", counter);
    }

    @Test
    void loginPassesWhenUnderLimits() {
        when(counter.increment(anyString(), any(Duration.class))).thenReturn(1L);

        limiter.checkLogin("alice", "1.2.3.4");

        verify(counter).increment("rate:login:user:alice", Duration.ofMinutes(5));
        verify(counter).increment("rate:login:ip:1.2.3.4", Duration.ofMinutes(5));
    }

    @Test
    void loginRejectsWhenUsernameLimitExceeded() {
        when(counter.increment(anyString(), any(Duration.class))).thenReturn(11L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> limiter.checkLogin("alice", "1.2.3.4"));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
        assertEquals("登录尝试过于频繁，请稍后再试", ex.getMessage());
    }

    @Test
    void loginRejectsWhenIpLimitExceeded() {
        when(counter.increment("rate:login:user:alice", Duration.ofMinutes(5))).thenReturn(1L);
        when(counter.increment("rate:login:ip:1.2.3.4", Duration.ofMinutes(5))).thenReturn(31L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> limiter.checkLogin("alice", "1.2.3.4"));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
    }

    @Test
    void registerRejectsWhenIpLimitExceeded() {
        when(counter.increment("rate:register:ip:1.2.3.4", Duration.ofHours(1))).thenReturn(6L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> limiter.checkRegister("1.2.3.4"));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
        assertEquals("注册过于频繁，请稍后再试", ex.getMessage());
    }

    @Test
    void resolveClientIpPrefersRealIpHeader() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Real-IP")).thenReturn(" 5.6.7.8 ");

        assertEquals("5.6.7.8", AuthRateLimiter.resolveClientIp(request));
    }

    @Test
    void resolveClientIpFallsBackToRemoteAddr() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Real-IP")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        assertEquals("127.0.0.1", AuthRateLimiter.resolveClientIp(request));
    }
}
