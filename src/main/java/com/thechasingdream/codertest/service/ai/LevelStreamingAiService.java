package com.thechasingdream.codertest.service.ai;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.FinishReason;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 关卡讲解流式 AI 服务：逐 token 输出 Markdown，并附带结束/异常/截断标记。
 * <p>
 * 不走 AiServices 的 Flux&lt;String&gt;：那条通道拿不到 finishReason，模型输出达到
 * maxTokens 被截断时也会正常结束，前端会误显示"已完成"。这里直接调用
 * {@link StreamingChatModel}，在 onCompleteResponse 中检查 finishReason。
 */
@Service
@Slf4j
public class LevelStreamingAiService {

    /** 正常结束标记 */
    public static final String STREAM_END = "[[STREAM_END]]";

    /** 调用失败 / 被内容安全策略拦截 */
    public static final String STREAM_ERROR = "[[STREAM_ERROR]]";

    /** 输出达到长度上限被截断（非完整输出） */
    public static final String STREAM_INCOMPLETE = "[[STREAM_INCOMPLETE]]";

    private final StreamingChatModel streamingChatModel;
    private final String systemPrompt;

    public LevelStreamingAiService(StreamingChatModel streamingChatModel,
                                   @Value("classpath:prompts/level-streaming-system.txt") Resource systemPromptResource) {
        this.streamingChatModel = streamingChatModel;
        try {
            this.systemPrompt = systemPromptResource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("读取流式讲解提示词失败", e);
        }
    }

    /**
     * 返回流式文本流；流末尾一定带一个终止标记（END / INCOMPLETE / ERROR）。
     */
    public Flux<String> stream(String userMessage) {
        return Flux.create(sink -> {
            List<ChatMessage> messages = List.of(
                    SystemMessage.from(systemPrompt),
                    UserMessage.from(userMessage));
            streamingChatModel.chat(messages, new StreamingChatResponseHandler() {
                @Override
                public void onPartialResponse(String partialResponse) {
                    if (partialResponse != null && !partialResponse.isEmpty()) {
                        sink.next(partialResponse);
                    }
                }

                @Override
                public void onCompleteResponse(ChatResponse completeResponse) {
                    FinishReason finishReason = completeResponse == null ? null : completeResponse.finishReason();
                    if (finishReason == FinishReason.LENGTH) {
                        log.warn("流式讲解达到输出长度上限被截断");
                        sink.next(STREAM_INCOMPLETE);
                    } else if (finishReason == FinishReason.CONTENT_FILTER) {
                        log.warn("流式讲解被内容安全策略拦截");
                        sink.next(STREAM_ERROR);
                    } else {
                        sink.next(STREAM_END);
                    }
                    sink.complete();
                }

                @Override
                public void onError(Throwable error) {
                    log.error("AI 流式讲解失败", error);
                    sink.next(STREAM_ERROR);
                    sink.complete();
                }
            });
        });
    }
}
