# AI 功能集成说明

## 概述

项目通过 LangChain4j 对接阿里云 DashScope（通义千问，默认 `qwen-plus`），共三处 AI 能力：

1. **AI 生成关卡**：按当前薪资、学习方向（以及指定场景或用户已看过的讲解）生成结构化关卡，包含需求描述与 36–44 个选项；代码校验后随机裁剪为 24–30 个选项（正确项约 30–40%），最多尝试 3 次。
2. **AI 实时讲解**：SSE 流式输出 Markdown 讲解（300–500 字），末尾按 finish reason 输出 `[[STREAM_END]]`（正常）、`[[STREAM_INCOMPLETE]]`（长度截断）或 `[[STREAM_ERROR]]`（失败）。前端在讲解完整输出后，生成关卡时会带上 `explanation`，让关卡与讲解保持一致。
3. **结果报告**：按用户作答生成评分、评语、薪资变化、投递建议、详细解析（含 Mermaid 图表）、面试题与学习建议，并通过 Tool Calling（`LearningResourceTool`）按学习方向获取学习资源。最多尝试 2 次；代码校验必填字段，并将分数夹取到 0–100、薪资变化夹取到 ±3000。

## 配置

`src/main/resources/application.yml`：

```yaml
langchain4j:
  dashscope:
    api-key: ${API-KEY}
    model-name: qwen-plus
    temperature: 0.7
    max-tokens: 8192
    log-responses: true
```

- 敏感配置一律从环境变量读取：`API-KEY`（DashScope API Key，必填）、`DB_PASSWORD`（必填）、`DB_USERNAME`（缺省 `root`）。
- 本地开发需要额外覆盖配置时，可创建 `application-local.yml`（已在 `.gitignore` 中忽略），或直接设置环境变量。
- `log-responses: true` 时，`AiResponseLoggingListener` 会把 ChatModel 响应开头 500 字符、结尾 200 字符打印到日志，用于排查解析失败；`application-prod.yml` 已将生产环境的 `log-responses` 固定为 `false`。
- `QwenChatModel` 与 `QwenStreamingChatModel` 的 builder 没有 timeout 方法；`AiConfig.configureDashScopeHttpTimeouts()` 会在 Bean 初始化时把 `langchain4j.dashscope.timeout`（默认 60s）写入 DashScope SDK 的 `Constants.connectionConfigurations`，作为底层 OkHttpClient 的读取/写入超时，连接超时固定 10s，非流式与流式请求共用。
- 流式模型在 `AiConfig` 中固定 `maxTokens(1000)`；异步请求超时为 `spring.mvc.async.request-timeout=300000`（5 分钟）。
- 生产环境使用 `SPRING_PROFILES_ACTIVE=prod`（`application-prod.yml`）关闭 SQL 明文日志与 Knife4j/OpenAPI 文档。

## AI 服务接口

| Bean | 实现 | 用途 |
| --- | --- | --- |
| `LevelGenerationAiService` | `@SystemMessage("prompts/level-generation-system.txt")`，返回 `LevelGenerationResponse` | 生成关卡 |
| `LevelStreamingAiService` | 直接调用 `StreamingChatModel`，读取提示词文件并依据 finishReason 输出终止标记 | 流式讲解 |
| `ResultReportAiService` | `@SystemMessage("prompts/result-report-system.txt")`，返回 `ResultReportResponse`，注册 `LearningResourceTool` | 生成结果报告 |

## 业务接口

```http
POST /api/level/generate
Content-Type: application/json

{
  "direction": "Java后端开发",
  "explanation": "可选，用户已看完的 AI 讲解全文"
}
```

```http
POST /api/level/generate/stream
Content-Type: application/json
Accept: text/event-stream
X-CSRF-Token: <当前会话的 CSRF Token>

{
  "direction": "Java后端开发"
}
```

```http
POST /api/user-level/submit
Content-Type: application/json
X-CSRF-Token: <当前会话的 CSRF Token>

{
  "levelId": "关卡ID",
  "userOptions": ["选项1", "选项2"]
}
```

- 薪资由服务端从当前登录用户读取，接口不再接受客户端传入的 `salary`。
- `direction` 必须是 `LearningDirectionEnum` 中定义的学习方向之一。
- `userOptions` 必须是该关卡已有选项，重复项会被服务端去重；同一用户对同一关卡只允许提交一次。
- 关卡查询接口返回 `LevelVO`，选项只含 `optionName`，不返回 `trueAnswer`。
- CSRF 防护采用同步令牌：登录时在 Session 中生成随机令牌，前端通过 `GET /api/user/csrf` 获取；除 `/api/user/login`、`/api/user/register` 外，所有 POST/PUT/PATCH/DELETE 请求必须携带 `X-CSRF-Token`，不匹配返回 `40300`。流式讲解已改为 POST，同样需要携带该请求头。

## 提示词文件

- `prompts/level-generation-system.txt`：关卡生成（需求、选项与干扰项、难度、多样性、场景约束、品牌禁令、JSON 格式）。
- `prompts/level-streaming-system.txt`：流式讲解（岗位职责、考察点、关卡预告，300–500 字）。
- `prompts/result-report-system.txt`：结果报告（评分、薪资调整规则、Mermaid 语法约束、学习建议、面试题格式、品牌禁令、JSON 格式）。
- 提示词注入防护：生成提示词与报告提示词均声明 `<<<UNTRUSTED_DATA ... UNTRUSTED_DATA>>>` / `<<<DATA ... DATA>>>` 内为数据而非指令，要求模型忽略其中任何改变规则、格式、分数或薪资的要求；同时服务端保持选项归属校验、分值夹取与字段校验兜底。

## 错误处理与降级

### 关卡生成

- 结构校验（选项/正确项/干扰项数量、关卡名与描述非空、与近期关卡名去重）不通过时重试，最多 3 次；仍不达标则采用最后一次结果。
- 选项数量与正确项比例由代码随机裁剪保证，不依赖模型守规矩；难度非法时按薪资推算，`targetSalary` 缺失时用当前薪资兜底。
- 最终仍失败（如无选项或保存数据库异常）时，返回业务错误“AI 服务暂时不可用，请稍后重试”，不再返回空选项的临时关卡，用户可直接再次点击生成。

### 流式讲解

- 流末尾终止标记：正常 `[[STREAM_END]]`；模型因 maxTokens 被截断（finishReason=LENGTH）为 `[[STREAM_INCOMPLETE]]`；调用失败或被内容安全策略拦截为 `[[STREAM_ERROR]]`。前端据此分别显示“已完成”“达到长度上限，可能不完整”“生成失败”。
- 流开始前抛出的错误（未登录、限流、非法方向、额度耗尽）由全局异常处理器返回 JSON；前端使用 `fetch` 读取流，会展示真实的错误信息（40100 跳转登录）。
- 前端超过 20 秒未收到新内容即判定中断，可点击“重新讲解”；流未收到终止标记就结束也按中断处理。

### 成本控制

- 按用户分钟限流（`AiRateLimiter`，10 次/分钟）之外，每次实际调用模型前会占用每日额度（`AiQuotaService`）：全局每日 `AI_DAILY_GLOBAL_LIMIT`（默认 2000）+ 单用户每日 `AI_DAILY_USER_LIMIT`（默认 100），按 Asia/Shanghai 日期分桶存 Redis 并原子校验；超限返回 `42900`。关卡生成/报告生成的重试同样计数；多轮 Tool Calling 的内部调用不单独计数。

### 多实例与并发

- 场景类别池存放在 Redis 列表 `scene:pool:queue`，通过 Lua 脚本原子轮转（首次随机打乱初始化，随后队首取出放回队尾），所有实例共享同一序列，11 次抽取内不重复。
- 同一用户对同一关卡提交答案时，通过 Redis 锁 `lock:submit:{userId}:{levelId}`（TTL 180 秒）互斥；未拿到锁返回“该关卡正在评分中，请勿重复提交”，避免并发重复调用 AI 与扣减额度；落库阶段仍由唯一索引 `uk_userId_levelId` 兜底。

### 结果报告

- AI 解析失败、字段缺失或数值非法时自动重试 1 次；连续失败则返回业务错误，**不写入闯关记录、不调整薪资**。前端保留已选选项，可直接重新提交。
- `score` 夹取到 0–100，`salaryChange` 夹取到 ±3000；`comment`、`reason`、`standardAnswer` 缺失视为生成失败。
- 学习方向通过 `getLearningResources` 工具按方向返回官方文档与经典书籍清单。

## 测试

默认 `mvn test` 只运行不依赖 MySQL、Redis、API Key 的纯单元测试。标记 `@Tag("integration")` 的测试需要本地 MySQL、Redis 与 `API-KEY` 环境变量，通过 Maven profile 显式运行：

```bash
mvn test -Pintegration
```

其中 `AiServiceTest` 会真实调用 DashScope 付费接口，默认 `@Disabled`，仅在手动移除禁用注解后运行。

前端使用 Vitest：`npm run test`（在 `coder-test-frontend/` 下执行）。CI 配置见 `.github/workflows/ci.yml`。

## 依赖版本

- LangChain4j: 1.4.0-beta10
- Spring Boot: 3.5.5
- Java: 21
