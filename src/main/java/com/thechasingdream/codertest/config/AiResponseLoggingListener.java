package com.thechasingdream.codertest.config;

import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 记录 AI 原始输出，用于排查"报告生成失败"。
 * <p>
 * 报告走 AiServices 的 JSON 解析，解析失败时异常信息里通常不带模型原始输出，
 * 没有这段日志就无法判断是输出被截断、格式非法还是内容本身有问题。
 * <p>
 * 截断发生在末尾，所以同时打印开头与结尾两段。
 */
@Component
@Slf4j
public class AiResponseLoggingListener implements ChatModelListener {

    private static final int HEAD = 500;
    private static final int TAIL = 200;

    @Value("${langchain4j.dashscope.log-responses:true}")
    private boolean enabled;

    @Override
    public void onResponse(ChatModelResponseContext context) {
        if (!enabled) {
            return;
        }
        String text;
        try {
            text = context.chatResponse() == null || context.chatResponse().aiMessage() == null
                    ? null
                    : context.chatResponse().aiMessage().text();
        } catch (Exception e) {
            log.warn("[AI 原始输出] 读取响应失败：{}", e.getMessage());
            return;
        }
        if (text == null) {
            log.warn("[AI 原始输出] 响应为空");
            return;
        }
        log.info("[AI 原始输出] 共 {} 字符 | 开头 {} 字符：{} | 结尾 {} 字符：{}",
                text.length(), HEAD, head(text), TAIL, tail(text));
    }

    @Override
    public void onError(ChatModelErrorContext context) {
        Throwable error = context.error();
        log.warn("[AI 调用失败] 异常类型：{}，信息：{}",
                error == null ? "未知" : error.getClass().getName(),
                error == null ? "无" : error.getMessage());
    }

    private String head(String text) {
        return text.length() <= HEAD ? text : text.substring(0, HEAD);
    }

    private String tail(String text) {
        return text.length() <= TAIL ? text : text.substring(text.length() - TAIL);
    }
}
