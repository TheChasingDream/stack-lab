package com.thechasingdream.codertest.service.ai;

import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.output.FinishReason;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证流式讲解根据 finishReason 输出不同终止标记。
 */
class LevelStreamingAiServiceTest {

    private LevelStreamingAiService createService(StreamingChatModel model) {
        return new LevelStreamingAiService(model, new ClassPathResource("prompts/level-streaming-system.txt"));
    }

    private StreamingChatModel modelCompletingWith(FinishReason finishReason, String partial) {
        StreamingChatModel model = mock(StreamingChatModel.class);
        ChatResponse response = mock(ChatResponse.class);
        when(response.finishReason()).thenReturn(finishReason);
        doAnswer(invocation -> {
            StreamingChatResponseHandler handler = invocation.getArgument(1);
            if (partial != null) {
                handler.onPartialResponse(partial);
            }
            handler.onCompleteResponse(response);
            return null;
        }).when(model).chat(anyList(), any(StreamingChatResponseHandler.class));
        return model;
    }

    @Test
    void emitsEndMarkerWhenStoppedNormally() {
        StreamingChatModel model = modelCompletingWith(FinishReason.STOP, "你好");

        List<String> events = createService(model).stream("msg").collectList().block();

        assertEquals(List.of("你好", LevelStreamingAiService.STREAM_END), events);
    }

    @Test
    void emitsIncompleteMarkerWhenTruncatedByLength() {
        StreamingChatModel model = modelCompletingWith(FinishReason.LENGTH, "说到一半");

        List<String> events = createService(model).stream("msg").collectList().block();

        assertEquals(List.of("说到一半", LevelStreamingAiService.STREAM_INCOMPLETE), events);
    }

    @Test
    void emitsErrorMarkerWhenContentFiltered() {
        StreamingChatModel model = modelCompletingWith(FinishReason.CONTENT_FILTER, null);

        List<String> events = createService(model).stream("msg").collectList().block();

        assertEquals(List.of(LevelStreamingAiService.STREAM_ERROR), events);
    }

    @Test
    void emitsErrorMarkerWhenModelFails() {
        StreamingChatModel model = mock(StreamingChatModel.class);
        doAnswer(invocation -> {
            StreamingChatResponseHandler handler = invocation.getArgument(1);
            handler.onError(new RuntimeException("boom"));
            return null;
        }).when(model).chat(anyList(), any(StreamingChatResponseHandler.class));

        List<String> events = createService(model).stream("msg").collectList().block();

        assertEquals(List.of(LevelStreamingAiService.STREAM_ERROR), events);
    }
}
