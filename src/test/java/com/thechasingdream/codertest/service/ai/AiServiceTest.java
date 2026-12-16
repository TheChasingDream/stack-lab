package com.thechasingdream.codertest.service.ai;

import com.thechasingdream.codertest.model.dto.ai.LevelGenerationResponse;
import com.thechasingdream.codertest.model.dto.ai.ResultReportResponse;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 人工冒烟测试：真实调用 DashScope 付费接口，默认禁用。
 * 需要配置有效 API-KEY，移除 @Disabled 后单独运行。
 */
@Disabled("手动运行：需要有效 API Key，且会真实调用 DashScope 付费接口")
@Tag("integration")
@SpringBootTest
@ActiveProfiles("local")
class AiServiceTest {

    @Resource
    private LevelGenerationAiService levelGenerationAiService;

    @Resource
    private ResultReportAiService resultReportAiService;

    @Test
    void testLevelGeneration() {
        String userMessage = "当前薪资：10000\n学习方向：Java后端开发\n本次指定的场景类别：电商系统（订单、支付、库存、优惠券、退款）";
        LevelGenerationResponse response = levelGenerationAiService.generateLevel(userMessage);

        assertNotNull(response);
        assertNotNull(response.getLevelName());
        assertNotNull(response.getLevelDesc());
        assertFalse(response.getLevelDesc().isBlank());
        assertNotNull(response.getOptions());
        assertFalse(response.getOptions().isEmpty());
    }

    @Test
    void testResultReportGeneration() {
        String userMessage = """
                ### 关卡名称
                测试关卡

                ## 关卡的需求描述
                这是一个测试关卡描述

                ## 用户选择的选项
                ["选项1", "选项2"]

                ### 本关卡的正确选项
                ["选项1", "选项3"]

                ### 作答统计（由程序精确统计，reason 字段引用数量时必须与此完全一致，不得自行清点）
                - 用户共选择 2 项
                - 选对 1 项：["选项1"]
                - 选错 1 项：["选项2"]
                - 漏选 1 项：["选项3"]

                ### 用户的学习方向
                Java后端开发

                ### 用户当前的薪资
                10000
                """;
        ResultReportResponse response = resultReportAiService.generateResultReport(userMessage);

        assertNotNull(response);
        assertNotNull(response.getScore());
        assertTrue(response.getScore() >= 0 && response.getScore() <= 100);
        assertNotNull(response.getSalaryChange());
        assertNotNull(response.getComment());
        assertNotNull(response.getStandardAnswer());
    }
}
