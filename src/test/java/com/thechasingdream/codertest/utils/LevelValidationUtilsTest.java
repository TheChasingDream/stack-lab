package com.thechasingdream.codertest.utils;

import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.vo.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LevelValidationUtilsTest {

    private static final String VALID_OPTIONS =
            "[{\"optionName\":\"Redis\",\"trueAnswer\":true},{\"optionName\":\"Servlet\",\"trueAnswer\":false}]";

    @Test
    void acceptsValidOptions() {
        assertDoesNotThrow(() -> LevelValidationUtils.validateOptions(VALID_OPTIONS));
    }

    @Test
    void rejectsMalformedJson() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions("not-json"));
        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), ex.getCode());
        assertEquals("关卡选项必须是合法的 JSON 数组", ex.getMessage());
    }

    @Test
    void rejectsEmptyOptions() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions("[]"));
        assertEquals("关卡选项不能为空", ex.getMessage());
    }

    @Test
    void rejectsDuplicateOptionNames() {
        String duplicated = "[{\"optionName\":\"Redis\",\"trueAnswer\":true},"
                + "{\"optionName\":\" Redis \",\"trueAnswer\":false}]";
        BusinessException ex = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions(duplicated));
        assertEquals("选项名称不能重复: Redis", ex.getMessage());
    }

    @Test
    void rejectsMissingOrWrongTrueAnswer() {
        BusinessException missing = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions("[{\"optionName\":\"Redis\"}]"));
        assertEquals("选项 trueAnswer 必须为布尔值", missing.getMessage());

        BusinessException wrongType = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions(
                        "[{\"optionName\":\"Redis\",\"trueAnswer\":\"true\"}]"));
        assertEquals("选项 trueAnswer 必须为布尔值", wrongType.getMessage());
    }

    @Test
    void rejectsOptionsWithoutTrueAnswer() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> LevelValidationUtils.validateOptions(
                        "[{\"optionName\":\"Redis\",\"trueAnswer\":false}]"));
        assertEquals("关卡至少需要一个正确选项", ex.getMessage());
    }

    @Test
    void validatesDifficulty() {
        assertDoesNotThrow(() -> LevelValidationUtils.validateDifficulty("简单"));
        assertDoesNotThrow(() -> LevelValidationUtils.validateDifficulty("中等"));
        assertDoesNotThrow(() -> LevelValidationUtils.validateDifficulty("困难"));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validateDifficulty("很难"));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validateDifficulty(null));
    }

    @Test
    void validatesDirectionAgainstEnum() {
        assertEquals("Java后端开发", LevelValidationUtils.validateDirection(" Java后端开发 "));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validateDirection("火星开发"));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validateDirection(" "));
    }

    @Test
    void validatesPriorityAgainstEnum() {
        assertDoesNotThrow(() -> LevelValidationUtils.validatePriority(0));
        assertDoesNotThrow(() -> LevelValidationUtils.validatePriority(9999));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validatePriority(123));
        assertThrows(BusinessException.class, () -> LevelValidationUtils.validatePriority(null));
    }
}
