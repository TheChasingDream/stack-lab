package com.thechasingdream.codertest.model.vo;

import com.thechasingdream.codertest.model.entity.UserLevel;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UserLevelHistoryVOTest {

    @Test
    void copiesOnlyListFields() {
        LocalDateTime now = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
        UserLevel entity = new UserLevel();
        entity.setId(11L);
        entity.setLevelId(22L);
        entity.setScore(88);
        entity.setSalaryChange(500);
        entity.setComment("不错");
        entity.setCreateTime(now);
        entity.setStandardAnswer("不应出现在列表 VO");

        UserLevelHistoryVO vo = UserLevelHistoryVO.from(entity);

        assertEquals(11L, vo.getId());
        assertEquals(22L, vo.getLevelId());
        assertEquals(88, vo.getScore());
        assertEquals(500, vo.getSalaryChange());
        assertEquals("不错", vo.getComment());
        assertEquals(now, vo.getCreateTime());
        assertNull(vo.getLevelName());
        assertNull(UserLevelHistoryVO.from(null));
    }
}
