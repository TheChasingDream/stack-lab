package com.yupi.codertestbackend.service.ai;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 学习资源工具：根据学习方向返回推荐的学习资源（用于演示 Tool Calling）
 */
@Component
@Slf4j
public class LearningResourceTool {

    private static final Map<String, String> RESOURCE_MAP = Map.of(
            "Java后端开发", "《Spring 实战》、JavaGuide、MySQL 45 讲、Redis 设计与实现",
            "前端开发", "MDN Web Docs、《Vue.js 设计与实现》、web.dev、TypeScript 官方手册",
            "全栈开发", "Full Stack Open、《深入理解计算机系统》、LeetCode 高频题",
            "Python后端开发", "《流畅的 Python》、FastAPI 官方文档、Django 官方教程"
    );

    @Tool("根据用户的学习方向，返回该方向推荐的经典书籍、官方文档等学习资源")
    public String getLearningResources(String direction) {
        log.info("【Tool 被调用】getLearningResources(direction={})", direction);
        String resources = RESOURCE_MAP.getOrDefault(direction,
                "通用建议：官方文档 + 一个完整实战项目 + LeetCode 刷题");
        // 不要在返回值里加调试标记：它会原样进入用户看到的报告
        return direction + " 推荐资源：" + resources;
    }
}
