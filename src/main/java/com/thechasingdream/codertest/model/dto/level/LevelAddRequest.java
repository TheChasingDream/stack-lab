package com.thechasingdream.codertest.model.dto.level;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 关卡添加请求
 */
@Data
public class LevelAddRequest implements Serializable {

    /**
     * 关卡名称
     */
    @NotBlank(message = "关卡名称不能为空")
    @Size(max = 200, message = "关卡名称不能超过 200 个字符")
    private String levelName;

    /**
     * 关卡需求描述
     */
    @NotBlank(message = "关卡描述不能为空")
    private String levelDesc;

    /**
     * 关卡选项（JSON格式存储）
     */
    @NotBlank(message = "关卡选项不能为空")
    private String options;

    /**
     * 难度等级（简单，中等，困难）
     */
    @NotBlank(message = "难度不能为空")
    private String difficulty;

    /**
     * 目标薪资范围（用于难度匹配）
     */
    private Integer targetSalary;

    /**
     * 学习方向
     */
    private String direction;

    /**
     * 关卡优先级（0-普通，99-推荐，999-精选，9999-置顶）
     */
    private Integer priority;

    private static final long serialVersionUID = 1L;
}
