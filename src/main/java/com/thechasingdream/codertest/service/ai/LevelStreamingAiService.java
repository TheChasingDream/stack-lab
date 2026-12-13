package com.thechasingdream.codertest.service.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import reactor.core.publisher.Flux;

/**
 * 关卡讲解流式 AI 服务：逐 token 返回纯文本（Markdown）
 */
public interface LevelStreamingAiService {

    @SystemMessage(fromResource = "prompts/level-streaming-system.txt")
    @UserMessage("{{userMessage}}")
    Flux<String> stream(String userMessage);// 返回类型是 Flux<String>，不是 DTO
                                            //Flux 就是"一条会陆续发出元素的异步流"，这里每个元素是一小段文本 token
}
