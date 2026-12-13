package com.yupi.codertestbackend.config;

import com.yupi.codertestbackend.service.ai.InterviewQuestionSearchTool;
import com.yupi.codertestbackend.service.ai.LearningResourceTool;
import com.yupi.codertestbackend.service.ai.LevelGenerationAiService;
import com.yupi.codertestbackend.service.ai.LevelStreamingAiService;
import com.yupi.codertestbackend.service.ai.ResultReportAiService;
import dev.langchain4j.community.model.dashscope.QwenChatModel;
import dev.langchain4j.community.model.dashscope.QwenStreamingChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
    
    @Resource
    private InterviewQuestionSearchTool interviewQuestionSearchTool;

    @Resource
    private LearningResourceTool learningResourceTool;

    /**
     * 配置 ChatModel Bean
     */
    @Bean
    public ChatModel chatModel() {
        return QwenChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(temperature)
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
                .tools(interviewQuestionSearchTool, learningResourceTool)
                .build();
    }
}
