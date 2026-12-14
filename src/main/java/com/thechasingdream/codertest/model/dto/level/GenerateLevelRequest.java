package com.thechasingdream.codertest.model.dto.level;

import lombok.Data;

import java.io.Serializable;

/**
 * 生成关卡请求体
 */
@Data
public class GenerateLevelRequest implements Serializable {

    private static final long serialVersionUID = 3191241716373120793L;

    /**
     * 当前薪资（用于匹配难度）
     */
    private Integer salary;

    /**
     * 学习方向
     */
    private String direction;

    /**
     * 用户已看过的 AI 讲解全文（可选）。
     * <p>
     * 前端在"AI 实时讲解"流式输出完成后再点"生成关卡"时带上。
     * 讲解里模型已经承诺了"我会设计一道 XX 关卡"，生成的关卡必须与之一致，
     * 否则用户看到的预告和实际题目对不上（实测：讲解说电商库存超卖，
     * 生成的却是仓储波次优化——两个调用互不通信，必然不一致）。
     */
    private String explanation;
}

