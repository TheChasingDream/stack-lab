package com.thechasingdream.codertest.config;

import com.alibaba.dashscope.protocol.ConnectionConfigurations;
import com.alibaba.dashscope.utils.Constants;
import com.thechasingdream.codertest.service.ai.LearningResourceTool;
import com.thechasingdream.codertest.service.ai.LevelGenerationAiService;
import com.thechasingdream.codertest.service.ai.LevelStreamingAiService;
import com.thechasingdream.codertest.service.ai.ResultReportAiService;
import dev.langchain4j.community.model.dashscope.QwenChatModel;
import dev.langchain4j.community.model.dashscope.QwenStreamingChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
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

    /** 读取/写入超时（连接超时固定 10s） */
    @Value("${langchain4j.dashscope.timeout:60s}")
    private Duration timeout;

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

    @Resource
    private LearningResourceTool learningResourceTool;

    @Resource
    private AiResponseLoggingListener aiResponseLoggingListener;

    /**
     * QwenChatModel / QwenStreamingChatModel 的 builder 都没有 timeout 方法，
     * 但底层 DashScope SDK 的 OkHttpClient 在首次请求时读取 {@link Constants#connectionConfigurations}。
     * 这里在 Bean 初始化阶段写入超时配置，避免模型无响应时请求线程无限阻塞；
     * 超时后的异常由上层重试/降级逻辑处理。
     */
    @PostConstruct
    public void configureDashScopeHttpTimeouts() {
        ConnectionConfigurations config = ConnectionConfigurations.builder().build();
        config.setConnectTimeout(CONNECT_TIMEOUT);
        config.setReadTimeout(timeout);
        config.setWriteTimeout(timeout);
        Constants.connectionConfigurations = config;
    }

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
        // HTTP 超时由 configureDashScopeHttpTimeouts() 统一写入 DashScope SDK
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
