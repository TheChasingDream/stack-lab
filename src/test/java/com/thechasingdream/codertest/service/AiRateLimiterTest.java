package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AI 限流逻辑：同一用户同一窗口前 10 次通过，第 11 次抛 42900。
 * 用 Mockito 模拟计数器，不依赖 Redis。
 */
@ExtendWith(MockitoExtension.class)
class AiRateLimiterTest {

    @Mock
    private FixedWindowCounter counter;

    private AiRateLimiter aiRateLimiter;

    @BeforeEach
    void setUp() {
        aiRateLimiter = new AiRateLimiter();
        ReflectionTestUtils.setField(aiRateLimiter, "counter", counter);
    }

    @Test
    void allowsUpToTenCallsPerWindow() {
        when(counter.increment(anyString(), any(Duration.class))).thenReturn(10L);

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> aiRateLimiter.check(42L));
        }

        verify(counter, times(10)).increment(startsWith("rate:ai:42:"), eq(Duration.ofMinutes(2)));
    }

    @Test
    void rejectsEleventhCall() {
        when(counter.increment(anyString(), any(Duration.class))).thenReturn(11L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> aiRateLimiter.check(42L));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
    }
}
