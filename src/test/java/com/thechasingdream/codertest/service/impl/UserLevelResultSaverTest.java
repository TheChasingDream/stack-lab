package com.thechasingdream.codertest.service.impl;

import com.thechasingdream.codertest.mapper.UserLevelMapper;
import com.thechasingdream.codertest.model.entity.UserLevel;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证 UserLevelResultSaver 的事务原子性：
 * 当"更新薪资"这一步失败时，前面插入的闯关记录必须被回滚。
 * 集成测试：需要本地 MySQL、Redis 与 API-KEY 环境变量，默认不随 mvn test 运行。
 */
@Tag("integration")
@SpringBootTest
@ActiveProfiles("local")
class UserLevelResultSaverTest {

    @Resource
    private UserLevelResultSaver userLevelResultSaver;

    @Resource
    private UserLevelMapper userLevelMapper;

    @Test
    void testRollbackWhenUpdateSalaryFails() {
        UserLevel userLevel = new UserLevel();
        userLevel.setUserId(999999999999999999L);   // 不存在的用户 → updateUserSalary 返回 false
        userLevel.setLevelId(0L);
        userLevel.setUserOptions("[]");
        userLevel.setScore(88);
        userLevel.setSalaryChange(500);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> userLevelResultSaver.saveResultAndAdjustSalary(userLevel, "999999999999999999", 500));
        assertTrue(ex.getMessage().contains("更新用户薪资"),
                "异常原因应为更新薪资失败，实际：" + ex.getMessage());

        assertNotNull(userLevel.getId(), "插入前应已分配雪花 ID");
        assertNull(userLevelMapper.selectById(userLevel.getId()),
                "插入的记录应被回滚，但数据库仍能查到 → 事务未生效");
    }
}
