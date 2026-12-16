package com.thechasingdream.codertest.service.ai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SceneCategoryPoolTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    private SceneCategoryPool pool;

    @BeforeEach
    void setUp() {
        pool = new SceneCategoryPool();
        ReflectionTestUtils.setField(pool, "stringRedisTemplate", stringRedisTemplate);
    }

    @Test
    void pickReturnsSceneFromRedisQueue() {
        String scene = SceneCategoryPool.all().get(0);
        when(stringRedisTemplate.execute(
                any(RedisScript.class), eq(List.of(SceneCategoryPool.QUEUE_KEY)), anyString()))
                .thenReturn(scene);

        assertEquals(scene, pool.pick());
        verify(stringRedisTemplate).execute(
                any(RedisScript.class), eq(List.of(SceneCategoryPool.QUEUE_KEY)), anyString());
    }

    @Test
    void pickFallsBackToLocalPoolWhenRedisReturnsNull() {
        when(stringRedisTemplate.execute(
                any(RedisScript.class), eq(List.of(SceneCategoryPool.QUEUE_KEY)), anyString()))
                .thenReturn(null);

        assertTrue(SceneCategoryPool.all().contains(pool.pick()));
    }

    @Test
    void pickFallsBackToLocalPoolWhenRedisReturnsBlank() {
        when(stringRedisTemplate.execute(
                any(RedisScript.class), eq(List.of(SceneCategoryPool.QUEUE_KEY)), anyString()))
                .thenReturn(" ");

        assertTrue(SceneCategoryPool.all().contains(pool.pick()));
    }
}
