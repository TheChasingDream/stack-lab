package com.thechasingdream.codertest.model.entity;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.thechasingdream.codertest.config.JacksonConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证全局 Long→String 序列化：
 * 1) 实体的 Long 类型 id 输出为字符串；
 * 2) 分页对象的 long 基本类型（total 等）仍保持数字，不被字符串化。
 * 不启动 Spring 上下文，直接使用 JacksonConfig 注册的 Module。
 */
class UserLevelJsonTest {

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .addModule(new JacksonConfig().longToStringModule())
            .build();

    @Test
    void idFieldsShouldSerializeAsString() throws Exception {
        UserLevel userLevel = new UserLevel();
        userLevel.setId(2130219049680842753L);
        userLevel.setUserId(2130219049680842754L);
        userLevel.setLevelId(2130219049680842755L);

        String json = objectMapper.writeValueAsString(userLevel);

        assertTrue(json.contains("\"id\":\"2130219049680842753\""), "id 应为字符串: " + json);
        assertTrue(json.contains("\"userId\":\"2130219049680842754\""), "userId 应为字符串: " + json);
        assertTrue(json.contains("\"levelId\":\"2130219049680842755\""), "levelId 应为字符串: " + json);
    }

    @Test
    void pageNumbersStayNumeric() throws Exception {
        Page<Level> page = new Page<>(1, 10);
        page.setTotal(5);

        String json = objectMapper.writeValueAsString(page);

        assertTrue(json.contains("\"total\":5"), "total 应保持数字而非字符串: " + json);
    }
}
