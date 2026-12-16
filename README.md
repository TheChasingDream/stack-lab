# 技术选型实验室（stack-lab）

AI 扮演产品经理提出真实业务需求，你从数十个技术选项中判断哪些可行——每次推演都会得到评分、薪资评估与一份带架构图的复盘报告。

> 本项目基于 [liyupi/coder-test](https://github.com/liyupi/coder-test) 二次开发。对外分发前请核对上游仓库的许可条款与署名义务。

## 项目介绍

技术选型实验室是一个**技术选型与方案设计能力**的演练平台，考查的不是背八股文，而是"面对一个真实业务需求，你能否判断出哪些技术方案可行"。

流程：

1. 选择学习方向（12 个方向：前端、Java 后端、Python 后端、软件测试、AI 算法、网络运维、数据分析、移动端、DevOps、网络安全、游戏开发、全栈）
2. AI 根据你的当前薪资与方向，生成一个贴近企业真实场景的业务需求，并给出约 24–30 个技术选项（其中约 30–40% 为正确选项；模型先生成更多选项，再由程序随机裁剪）
3. 你通过拖拽把认为可行的选项组合成方案
4. AI 按**技术可行性、成本合理性、场景适配性、团队适用性**四条标准评分，调整你的模拟薪资
5. 生成复盘报告：评分原因、选项对照（选对 / 漏选 / 选错）、详细解析（含 Mermaid 架构图与流程图）、按技术栈分组的面试题（附考察要点）、个性化学习建议

## 核心功能

### AI 智能生成业务需求

系统根据你当前的模拟薪资档位与学习方向，调用大模型动态生成贴合企业真实业务背景的需求场景，覆盖电商、社交、支付、订单等常见领域。

### 拖拽式方案组合

不同于纯文本选择题，平台采用拖拽交互，把多项技术组件或架构措施自由拖入方案区进行组合。选项区实时显示"共 N 项"与"已选 N 项"，并提示正确选项约占三成。

### 薪资动态评估

每轮推演结束后，AI 结合方案合理性、技术选型完整度与系统思维调整当前模拟薪资，给你一个直观的技术水位刻度。

### 复盘报告

- **选项对照**：把正确答案分成"选对了 / 漏选了 / 选错了"三组，一眼看出差距
- **详细解析**：技术原理解析 + Mermaid 自动渲染的系统架构图与业务流程图（语法非法时降级为可折叠的代码块，不显示报错图）
- **面试题**：按技术栈分组，每题附难度、标签与一句话考察要点
- **学习建议**：调用工具按学习方向返回官方文档与经典书籍清单

### 推演记录与薪资曲线

持久化保存每次推演与完整报告，可视化展示薪资评估的变化曲线。

### AI 实时讲解

在答题页可以直接发起流式讲解，实时输出方案思路。支持中途停止、空闲超时提示、状态徽标（输出中 / 已完成 / 已中断）。

## 技术架构

前后端分离：后端 Spring Boot 3 + LangChain4j 对接通义千问，前端 Vue 3 + Vite。

| 模块 | 技术 |
| --- | --- |
| 后端 | Spring Boot 3.5.5、Java 21、MyBatis-Plus、MySQL、Redis（会话存储） |
| AI | LangChain4j、DashScope（通义千问）、提示词工程、结构化输出、Tool Calling、SSE 流式 |
| 前端 | Vue 3、Element Plus、Vue Router、Pinia、Axios、Vite、ByteMD、Mermaid |
| 接口文档 | Knife4j / springdoc-openapi |

关于 AI 集成的更多细节，见 [`AI_INTEGRATION_GUIDE.md`](./AI_INTEGRATION_GUIDE.md)。

## 快速开始

### 环境要求

| 依赖 | 版本 |
| --- | --- |
| JDK | 21 及以上 |
| Maven | 3.8 及以上 |
| MySQL | 8.0 及以上 |
| Redis | 6.0 及以上 |
| Node.js | 18 及以上 |

### 配置环境变量

后端从环境变量读取敏感配置，不要把密钥写进 `application.yml`：

| 变量 | 说明 |
| --- | --- |
| `API-KEY` | 阿里云 DashScope（通义千问）API Key |
| `DB_PASSWORD` | MySQL 密码 |
| `DB_USERNAME` | MySQL 用户名，缺省 `root` |
| `SESSION_COOKIE_SECURE` | 仅生产 profile：Session Cookie 是否只允许 HTTPS（缺省 `true`；临时纯 HTTP 部署可设 `false`） |
| `AI_DAILY_GLOBAL_LIMIT` | 每日全局 LLM 调用上限，跨所有账号生效（缺省 `2000`） |
| `AI_DAILY_USER_LIMIT` | 每日单用户 LLM 调用上限（缺省 `100`） |
| `LEVEL_CLEANUP_ENABLED` | 是否启用每日清理超期未作答关卡（缺省 `true`） |
| `LEVEL_CLEANUP_RETENTION_DAYS` | 未作答普通关卡保留天数（缺省 `7`，≤0 时不清理） |
| `LEVEL_CLEANUP_CRON` | 清理任务 cron 表达式（缺省 `0 30 3 * * ?`） |

### 启动后端

```bash
git clone https://github.com/TheChasingDream/stack-lab.git
cd stack-lab

# 创建数据库并导入表结构
mysql -u root -p -e "CREATE DATABASE \`coder-test\` DEFAULT CHARACTER SET utf8mb4;"
mysql -u root -p coder-test < database/create_tables.sql

# 启动（默认端口 8123，上下文路径 /api）
mvn spring-boot:run
```

接口文档：`http://localhost:8123/api/doc.html`

健康检查：`http://localhost:8123/api/actuator/health`（仅暴露 health，不返回内部详情）

#### 已有数据库升级

`database/create_tables.sql` 已包含最新表结构，新库无需执行迁移脚本。如果数据库是由旧版本初始化的，请按需执行尚未应用的迁移脚本（已有对应列/索引的跳过）：

```bash
mysql -u root -p coder-test < database/add_avatar_column.sql
mysql -u root -p coder-test < database/add_direction_column.sql
mysql -u root -p coder-test < database/add_admin_features.sql
mysql -u root -p coder-test < database/add_recommended_questions_column.sql
mysql -u root -p coder-test < database/add_unique_user_level.sql
```

> 管理员不随脚本预置：先正常注册账号，再手动执行 `UPDATE \`user\` SET \`userRole\` = 'admin' WHERE \`username\` = '你的用户名';` 授权。

### 启动前端

```bash
cd coder-test-frontend
npm install
npm run dev
```

访问 `http://localhost:3001`

生产构建：`npm run build`，产物在 `coder-test-frontend/dist/`，Nginx 配置模板见 [`coder-test-frontend/DEPLOYMENT.md`](./coder-test-frontend/DEPLOYMENT.md)（含 gzip、静态资源长缓存、SSE 所需的 `proxy_buffering off`）。

## 项目结构

```
├── src/main/java/com/thechasingdream/codertest/   后端源码
│   ├── config/         Spring 与 AI 配置
│   ├── controller/     接口层
│   ├── service/ai/     AI 服务与工具（Tool Calling）
│   ├── service/impl/   业务实现
│   └── model/          实体、DTO、VO
├── src/main/resources/prompts/                    提示词
├── database/           建表与迁移脚本
├── coder-test-frontend/                           Vue 3 前端
└── AI_INTEGRATION_GUIDE.md                        AI 集成说明
```

## 许可

本项目未附加独立开源许可协议。由于基于 [liyupi/coder-test](https://github.com/liyupi/coder-test) 二次开发，分发前请先确认上游仓库的许可声明并履行其署名/许可义务。
