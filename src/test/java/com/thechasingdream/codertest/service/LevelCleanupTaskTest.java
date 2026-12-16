package com.thechasingdream.codertest.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LevelCleanupTaskTest {

    @Mock
    private LevelService levelService;

    @Mock
    private RedisLock redisLock;

    private LevelCleanupTask task;

    @BeforeEach
    void setUp() {
        task = new LevelCleanupTask();
        ReflectionTestUtils.setField(task, "levelService", levelService);
        ReflectionTestUtils.setField(task, "redisLock", redisLock);
        ReflectionTestUtils.setField(task, "enabled", true);
        ReflectionTestUtils.setField(task, "retentionDays", 7);
    }

    @Test
    void skipsWhenLockNotAcquired() {
        when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn(null);

        task.scheduledCleanup();

        verifyNoInteractions(levelService);
        verify(redisLock, never()).unlock(anyString(), anyString());
    }

    @Test
    void cleansAbandonedLevelsAndUnlocksWhenLockAcquired() {
        when(redisLock.tryLock("lock:level-cleanup", Duration.ofMinutes(10))).thenReturn("token");
        when(levelService.count(any(QueryWrapper.class))).thenReturn(3L);
        when(levelService.remove(any(QueryWrapper.class))).thenReturn(true);

        task.scheduledCleanup();

        verify(levelService).count(any(QueryWrapper.class));
        verify(levelService).remove(any(QueryWrapper.class));
        verify(redisLock).unlock("lock:level-cleanup", "token");
    }

    @Test
    void doesNotRemoveWhenNothingMatches() {
        when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn("token");
        when(levelService.count(any(QueryWrapper.class))).thenReturn(0L);

        task.scheduledCleanup();

        verify(levelService, never()).remove(any(QueryWrapper.class));
        verify(redisLock).unlock("lock:level-cleanup", "token");
    }

    @Test
    void unlocksEvenWhenCleanupThrows() {
        when(redisLock.tryLock(anyString(), any(Duration.class))).thenReturn("token");
        when(levelService.count(any(QueryWrapper.class))).thenThrow(new RuntimeException("db down"));

        assertDoesNotThrow(() -> task.scheduledCleanup());

        verify(redisLock).unlock("lock:level-cleanup", "token");
    }

    @Test
    void skipsWhenDisabled() {
        ReflectionTestUtils.setField(task, "enabled", false);

        task.scheduledCleanup();

        verifyNoInteractions(redisLock);
        verifyNoInteractions(levelService);
    }

    @Test
    void returnsZeroWhenRetentionDaysNotPositive() {
        ReflectionTestUtils.setField(task, "retentionDays", 0);

        assertEquals(0, task.cleanupAbandonedLevels());
        verifyNoInteractions(levelService);
    }
}
