# 技术选型实验室 - 前端

基于 Vue 3 + Vite 的答题与复盘界面，配合根目录的 Spring Boot 后端使用。项目完整介绍见 [根目录 README](../README.md)。

## 技术栈

- Vue 3、Vue Router、Pinia
- Element Plus、Axios
- Vite、ByteMD、Mermaid

## 环境要求

- Node.js >= 18
- 后端运行在 `http://localhost:8123`

## 本地开发

```bash
npm ci            # 严格按 package-lock.json 安装；修改依赖后用 npm install
npm run dev       # http://localhost:3001，/api 代理到 http://localhost:8123
npm run test      # Vitest 单元测试
npm run lint
npm run format:check
npm run build     # 产物输出到 dist/
npm run preview
```

## 目录结构

```
src/
├── api/            # 接口封装（user / level / userLevel / ranking / admin）
├── assets/         # 图片资源
├── components/     # 公共组件（导航栏、页脚、昵称弹窗）
├── constants/      # 站点常量
├── router/         # 路由与登录/管理员守卫
├── stores/         # Pinia 用户状态
├── utils/          # 请求封装、CJK 加粗、Mermaid 插件、面试题徽章插件
├── views/          # 页面
│   ├── Home.vue
│   ├── Login.vue
│   ├── Register.vue
│   ├── Challenge.vue
│   ├── History.vue
│   ├── Result.vue
│   └── Admin.vue
├── App.vue
└── main.js
```

## 主要接口（baseURL `/api`）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/user/register` | 注册 |
| POST | `/user/login` | 登录 |
| POST | `/user/logout` | 注销 |
| GET | `/user/current` | 当前登录用户 |
| GET | `/user/csrf` | 当前会话的 CSRF Token |
| POST | `/user/update-nickname` | 修改昵称 |
| POST | `/level/generate` | 生成关卡（`direction`、可选 `explanation`；薪资取服务端当前用户） |
| POST | `/level/generate/stream` | AI 实时讲解（SSE，响应流） |
| GET | `/level/{id}` | 关卡详情（选项不含正确答案） |
| GET | `/level/featured` | 精选关卡分页 |
| POST | `/user-level/submit` | 提交答案并生成报告 |
| GET | `/user-level/{id}` | 闯关详情 |
| GET | `/user-level/history` | 闯关历史分页 |
| GET | `/user-level/history/stats` | 闯关统计 |
| GET | `/ranking/salary` | 薪资排行榜 |
| POST | `/admin/level/*` | 管理员关卡管理 |

## 说明

- 关卡选项接口不返回 `trueAnswer`，正确答案只在提交后的报告里出现。
- 除登录/注册外，所有写请求（POST/PUT/PATCH/DELETE）由 `request.js` 与流式 `fetch` 自动携带 `X-CSRF-Token`；Token 在登录/刷新登录态时从 `/user/csrf` 获取。
- 后端全局把 `Long` 类型（雪花 ID）序列化为字符串，避免浏览器数字精度丢失；薪资为普通数字。
- 开发环境使用 Vite 代理 `/api`，生产环境由 Nginx 同源反向代理，详见 [DEPLOYMENT.md](./DEPLOYMENT.md)。

## 许可证

本项目未附加开源许可协议，详见根目录 [README](../README.md) 的「许可」一节。
