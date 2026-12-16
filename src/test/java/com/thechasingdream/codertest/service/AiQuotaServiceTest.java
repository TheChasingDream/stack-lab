package com.thechasingdream.codertest.service;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiQuotaServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    private AiQuotaService service;

    @BeforeEach
    void setUp() {
        service = new AiQuotaService();
        ReflectionTestUtils.setField(service, "stringRedisTemplate", stringRedisTemplate);
        ReflectionTestUtils.setField(service, "dailyGlobalLimit", 2000L);
        ReflectionTestUtils.setField(service, "dailyUserLimit", 100L);
    }

    @Test
    void passesWhenQuotaAvailable() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString()))
                .thenReturn(0L);

        assertDoesNotThrow(() -> service.consume(42L));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(stringRedisTemplate).execute(
                any(RedisScript.class),
                keysCaptor.capture(),
                eq("2000"),
                eq("100"),
                eq(String.valueOf(Duration.ofDays(2).toSeconds())));
        List<String> keys = keysCaptor.getValue();
        assertEquals(2, keys.size());
        assertTrue(keys.get(0).startsWith("rate:ai:daily:global:"));
        assertTrue(keys.get(1).startsWith("rate:ai:daily:user:"));
        assertTrue(keys.get(1).endsWith(":42"));
    }

    @Test
    void rejectsWhenGlobalQuotaExhausted() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString()))
                .thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.consume(42L));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
        assertEquals("今日 AI 调用总配额已用完，请明天再试", ex.getMessage());
    }

    @Test
    void rejectsWhenUserQuotaExhausted() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString()))
                .thenReturn(2L);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.consume(42L));

        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), ex.getCode());
        assertEquals("今日个人 AI 调用额度已用完，请明天再试", ex.getMessage());
    }

    @Test
    void allowsWhenRedisReturnsNull() {
        when(stringRedisTemplate.execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString()))
                .thenReturn(null);

        assertDoesNotThrow(() -> service.consume(42L));
    }
}
