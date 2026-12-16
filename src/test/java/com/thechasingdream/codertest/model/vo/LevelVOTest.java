package com.thechasingdream.codertest.model.vo;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.thechasingdream.codertest.model.entity.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelVOTest {

    @Test
    void stripsTrueAnswerFromOptions() {
        Level level = new Level();
        level.setId(1L);
        level.setLevelName("测试关卡");
        level.setLevelDesc("需求描述");
        level.setDifficulty("中等");
        level.setTargetSalary(10000);
        level.setDirection("Java后端开发");
        level.setPriority(0);
        level.setOptions("[{\"optionName\":\"Redis\",\"trueAnswer\":true},{\"optionName\":\"Servlet\",\"trueAnswer\":false}]");

        LevelVO vo = LevelVO.from(level);

        assertEquals(1L, vo.getId());
        assertEquals("测试关卡", vo.getLevelName());
        assertEquals("中等", vo.getDifficulty());
        assertFalse(vo.getOptions().contains("trueAnswer"), "选项里不应再包含 trueAnswer: " + vo.getOptions());

        JSONArray options = JSONUtil.parseArray(vo.getOptions());
        assertEquals(2, options.size());
        assertEquals("Redis", options.getJSONObject(0).getStr("optionName"));
        assertEquals("Servlet", options.getJSONObject(1).getStr("optionName"));
        assertFalse(options.getJSONObject(0).containsKey("trueAnswer"));
    }

    @Test
    void malformedOptionsBecomeEmptyArray() {
        Level level = new Level();
        level.setOptions("not-json");

        LevelVO vo = LevelVO.from(level);

        assertEquals("[]", vo.getOptions());
    }

    @Test
    void nullLevelReturnsNull() {
        assertNull(LevelVO.from(null));
    }

    @Test
    void emptyOptionsStayEmptyArray() {
        Level level = new Level();
        level.setOptions("[]");

        LevelVO vo = LevelVO.from(level);

        assertTrue(vo.getOptions().startsWith("[]"), "空选项应保持为空数组: " + vo.getOptions());
    }
}
