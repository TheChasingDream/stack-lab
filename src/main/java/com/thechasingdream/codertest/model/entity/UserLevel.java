package com.thechasingdream.codertest.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户关卡表
 * @TableName user_level
 */
@TableName(value = "user_level")
@Data
public class UserLevel implements Serializable {
    /**
     * 主键
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户ID（DB 为 BIGINT，Long 承载；JSON 由全局配置序列化为字符串）
     */
    private Long userId;

    /**
     * 关卡ID
     */
    private Long levelId;

    /**
     * 用户选择的选项（JSON格式存储）
     */
    private String userOptions;

    /**
     * 得分（0-100分）
     */
    private Integer score;

    /**
     * 评价
     */
    private String comment;

    /**
     * 薪资变化（正数为加薪，负数为减薪）
     */
    private Integer salaryChange;

    /**
     * 公司投递建议
     */
    private String suggest;

    /**
     * 评分原因
     */
    private String reason;

    /**
     * 正确选项（JSON格式存储）
     */
    private String trueOptions;

    /**
     * 标准答案解析
     */
    private String standardAnswer;

    /**
     * 推荐面试题
     */
    private String recommendedQuestions;

    /**
     * 关卡名称（非表字段，历史列表展示时填充）
     */
    @TableField(exist = false)
    private String levelName;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除（0-未删除，1-已删除）
     */
    @TableLogic
    private Integer isDelete;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}

