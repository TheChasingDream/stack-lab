package com.thechasingdream.codertest.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.thechasingdream.codertest.exception.BusinessException;
import com.thechasingdream.codertest.model.enums.LearningDirectionEnum;
import com.thechasingdream.codertest.model.enums.LevelPriorityEnum;
import com.thechasingdream.codertest.model.vo.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * 管理员维护关卡时的字段校验，避免脏数据落库后导致答题/评分异常。
 */
public final class LevelValidationUtils {

    private static final Set<String> VALID_DIFFICULTIES = Set.of("简单", "中等", "困难");

    /** options 存储为 MySQL TEXT（约 64KB），预留转义余量 */
    private static final int MAX_OPTIONS_BYTES = 60_000;

    private LevelValidationUtils() {
    }

    /**
     * 选项必须是 JSON 数组，元素为 {optionName: 非空且不重复, trueAnswer: 布尔}，且至少有一个正确项。
     */
    public static void validateOptions(String optionsJson) {
        if (StrUtil.isBlank(optionsJson)) {
            throw paramsError("关卡选项不能为空");
        }
        if (optionsJson.getBytes(StandardCharsets.UTF_8).length > MAX_OPTIONS_BYTES) {
            throw paramsError("关卡选项数据过大");
        }
        try {
            JSONArray array = JSONUtil.parseArray(optionsJson);
            if (array.isEmpty()) {
                throw paramsError("关卡选项不能为空");
            }
            Set<String> names = new HashSet<>();
            boolean hasTrueOption = false;
            for (Object item : array) {
                if (!(item instanceof JSONObject option)) {
                    throw paramsError("关卡选项格式错误");
                }
                Object name = option.get("optionName");
                Object trueAnswer = option.get("trueAnswer");
                if (!(name instanceof String nameStr) || nameStr.isBlank()) {
                    throw paramsError("选项名称不能为空");
                }
                if (!(trueAnswer instanceof Boolean)) {
                    throw paramsError("选项 trueAnswer 必须为布尔值");
                }
                String trimmedName = nameStr.trim();
                if (!names.add(trimmedName)) {
                    throw paramsError("选项名称不能重复: " + trimmedName);
                }
                if (Boolean.TRUE.equals(trueAnswer)) {
                    hasTrueOption = true;
                }
            }
            if (!hasTrueOption) {
                throw paramsError("关卡至少需要一个正确选项");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw paramsError("关卡选项必须是合法的 JSON 数组");
        }
    }

    public static void validateDifficulty(String difficulty) {
        if (difficulty == null || !VALID_DIFFICULTIES.contains(difficulty)) {
            throw paramsError("难度等级只能是：简单、中等、困难");
        }
    }

    public static String validateDirection(String direction) {
        if (StrUtil.isBlank(direction)) {
            throw paramsError("学习方向不能为空");
        }
        String trimmed = direction.trim();
        if (LearningDirectionEnum.getEnumByValue(trimmed) == null) {
            throw paramsError("不支持的学习方向");
        }
        return trimmed;
    }

    public static void validatePriority(Integer priority) {
        if (priority == null || LevelPriorityEnum.getEnumByValue(priority) == null) {
            throw paramsError("无效的优先级值");
        }
    }

    private static BusinessException paramsError(String message) {
        return new BusinessException(ErrorCode.PARAMS_ERROR.getCode(), message);
    }
}
