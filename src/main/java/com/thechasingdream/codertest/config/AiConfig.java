package com.thechasingdream.codertest.config;

import com.thechasingdream.codertest.service.ai.LearningResourceTool;
import com.thechasingdream.codertest.service.ai.LevelGenerationAiService;
import com.thechasingdream.codertest.service.ai.LevelStreamingAiService;
import com.thechasingdream.codertest.service.ai.ResultReportAiService;
import dev.langchain4j.community.model.dashscope.QwenChatModel;
import dev.langchain4j.community.model.dashscope.QwenStreamingChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * AI 配置类
 */
@Configuration
public class AiConfig {

    @Value("${langchain4j.dashscope.api-key}")
    private String apiKey;

    @Value("${langchain4j.dashscope.model-name}")
    private String modelName;

    @Value("${langchain4j.dashscope.temperature:0.7}")
    private Float temperature;

    /**
     * 报告生成的最大输出 token 数。qwen-plus 默认 2048，长报告会被截断，
     * 截断后的 JSON 解析必然失败（表现为"系统维护中"的降级结果）
     */
    @Value("${langchain4j.dashscope.max-tokens:8192}")
    private Integer maxTokens;

    @Resource
    private LearningResourceTool learningResourceTool;

    @Resource
    private AiResponseLoggingListener aiResponseLoggingListener;

    /**
     * 配置 ChatModel Bean
     */
    @Bean
    public ChatModel chatModel() {
        return QwenChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
                .maxTokens(maxTokens)
                // 打印 AI 原始输出，解析失败时靠它定位（截断 / 格式非法 / 内容问题）
                .listeners(List.of(aiResponseLoggingListener))
                .build();
    }

    /**
     * 流式 ChatModel（用于 SSE 逐字输出）
     */
    @Bean
    public StreamingChatModel streamingChatModel() {
        // 注意是 QwenStreamingChatModel，不是 QwenChatModel
        // 该 builder 不支持 timeout，application.yml 里的 langchain4j.dashscope.timeout 对它不生效
        return QwenStreamingChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
                // 提示词要求 300~500 字，限制上限避免模型长篇大论拖慢流式输出
                .maxTokens(1000)
                .build();
    }

    /**
     * 流式讲解 AI 服务
     */
    @Bean
    public LevelStreamingAiService levelStreamingAiService(StreamingChatModel streamingChatModel) {
        return AiServices.builder(LevelStreamingAiService.class)
                .streamingChatModel(streamingChatModel)
                .build();
    }

    /**
     * 配置关卡生成 AI 服务
     */
    @Bean
    public LevelGenerationAiService levelGenerationAiService(ChatModel chatModel) {
        return AiServices.builder(LevelGenerationAiService.class)
                .chatModel(chatModel)
                .build();
    }

    /**
     * 配置结果报告生成 AI 服务
     */
    @Bean
    public ResultReportAiService resultReportAiService(ChatModel chatModel) {
        return AiServices.builder(ResultReportAiService.class)
                .chatModel(chatModel)
                .tools(learningResourceTool)
                .build();
    }
}
