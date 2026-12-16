package com.thechasingdream.codertest.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisLockTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private RedisLock redisLock;

    @BeforeEach
    void setUp() {
        redisLock = new RedisLock();
        ReflectionTestUtils.setField(redisLock, "stringRedisTemplate", stringRedisTemplate);
    }

    @Test
    void tryLockReturnsTokenWhenAcquired() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq("lock:k"), anyString(), eq(Duration.ofSeconds(180))))
                .thenReturn(true);

        String token = redisLock.tryLock("lock:k", Duration.ofSeconds(180));

        assertNotNull(token);
        verify(valueOperations).setIfAbsent("lock:k", token, Duration.ofSeconds(180));
    }

    @Test
    void tryLockReturnsNullWhenAlreadyHeld() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq("lock:k"), anyString(), eq(Duration.ofSeconds(180))))
                .thenReturn(false);

        assertNull(redisLock.tryLock("lock:k", Duration.ofSeconds(180)));
    }

    @Test
    void unlockSkipsWhenTokenIsNull() {
        redisLock.unlock("lock:k", null);

        verifyNoInteractions(stringRedisTemplate);
    }

    @Test
    void unlockExecutesReleaseScriptWithToken() {
        redisLock.unlock("lock:k", "tok");

        verify(stringRedisTemplate).execute(
                any(RedisScript.class), eq(List.of("lock:k")), eq("tok"));
    }
}
