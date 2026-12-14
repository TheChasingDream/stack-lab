package com.thechasingdream.codertest.service.ai;

import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 学习资源工具：根据学习方向返回推荐的学习资源（用于演示 Tool Calling）
 * <p>
 * 键必须与前端的学习方向选项一致（Challenge.vue 的 directionOptions、Admin.vue 的下拉），
 * 否则会落到兜底文案，报告里就会出现好几行一模一样的"通用建议"。
 * Map.of 最多 10 组键值，这里超过 10 个，所以用 Map.ofEntries。
 * <p>
 * <b>内容只放官方文档与经典书籍</b>，与提示词第 82 条的禁令保持一致：
 * 提示词禁止模型写"具体开源项目名、课程名"，工具就不该提供这类数据，
 * 否则模型会收到"原样列入"与"严禁写课程名"两条冲突指令。
 * <p>
 * 已移除的条目（历史版本里有，违反禁令或指向付费产品）：
 * JavaGuide（开源项目名）、MySQL 45 讲（付费课程，且写法不完整指向极客时间）、
 * Full Stack Open（课程名）、PortSwigger Web Security Academy（公司课程）。
 * OWASP / ISTQB / Hugging Face / LeetCode 属于官方文档或行业标准，予以保留。
 */
@Component
@Slf4j
public class LearningResourceTool {

    private static final Map<String, String> RESOURCE_MAP = Map.ofEntries(
            Map.entry("Java后端开发", "《Spring 实战》、《MySQL 技术内幕：InnoDB 存储引擎》、《Redis 设计与实现》"),
            Map.entry("前端开发", "MDN Web Docs、《Vue.js 设计与实现》、web.dev、TypeScript 官方手册"),
            Map.entry("全栈开发", "《深入理解计算机系统》、《HTTP 权威指南》、LeetCode 高频题"),
            Map.entry("Python后端开发", "《流畅的 Python》、FastAPI 官方文档、Django 官方教程"),
            Map.entry("软件测试", "《软件测试的艺术》、ISTQB 测试基础大纲、pytest 官方文档、Selenium 官方文档"),
            Map.entry("AI算法", "《统计学习方法》、PyTorch 官方教程、Hugging Face 文档、《深度学习》"),
            Map.entry("网络运维", "《TCP/IP 详解》、Nginx 官方文档、Wireshark 官方文档、Linux man 手册"),
            Map.entry("数据分析", "《利用 Python 进行数据分析》、pandas 官方文档、NumPy 官方文档"),
            Map.entry("移动端开发", "Android 开发者文档、Flutter 官方文档、《第一行代码》"),
            Map.entry("DevOps运维", "Kubernetes 官方文档、Docker 官方文档、Terraform 官方文档、《Kubernetes 权威指南》"),
            Map.entry("网络安全", "OWASP Top 10、《白帽子讲 Web 安全》、《Web 安全攻防》"),
            Map.entry("游戏开发", "Unity 官方文档、Unreal Engine 官方文档、《游戏编程模式》")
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
