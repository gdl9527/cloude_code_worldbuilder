# CLAUDE.md

本文件为 Claude Code（claude.ai/code）在本仓库工作时的指导。

## 项目概述

小说设定管理系统（worldbuilder）：多用户 Web 创作工具。用户创建世界，在世界里维护地图、人物和事件；地图拼成可平移缩放的世界画布，人物作为定位标识钉在地图上、可自由拖动；时间线回答「何时、何地、谁参与了什么」，支持按人物和地点筛选。地图、人物头像与事件封面的图片可上传或通过 AI 描述框生成。

## 技术栈

- 后端：Java 17、Spring Boot 3.5、Spring Security（会话 + CSRF Cookie）、MyBatis 3（XML mapper 在 `backend/src/main/resources/mapper/`）、Flyway、MySQL
- 前端：React 19 + TypeScript + Vite、React Router、TanStack Query、Tailwind CSS v4、React Flow（画布）、react-hook-form + Zod、react-markdown
- 测试：后端 MockMvc 集成测试（连接本机 `worldbuilder_test` 库）、前端 Vitest（画布几何）、Playwright E2E

## 目录结构

```
backend/                  # Spring Boot 后端
  src/main/java/com/worldbuilder/
    auth/                 # 登录注册、安全配置
    user/ world/ map/ character/ event/ placement/ upload/ search/ ai/ common/
  src/main/resources/db/migration/   # Flyway 迁移（V1 初始结构、V2 事件封面）
  src/main/resources/mapper/         # MyBatis XML
frontend/                 # React 前端
  src/pages/              # 登录注册、首页、世界工作台、人物/事件编辑页
  src/features/board/     # 画布与几何换算（boardGeometry.ts 纯函数）
  src/features/timeline/  # 时间线面板
  src/features/create/    # 创建对话框与 ImagePicker（上传/AI 生成）
  e2e/                    # Playwright 核心路径
docs/                     # 实施计划、API 清单、部署说明
deploy/nginx.conf         # 同源部署配置
```

## 常用命令（Windows，本机工具路径）

```bash
# 后端（Maven 与 JDK 位于 F:\workspace\vibeSpace\claude\，运行时需设 JAVA_HOME）
cd backend
JAVA_HOME='F:\workspace\vibeSpace\claude\jdk-17' \
  /f/workspace/vibeSpace/claude/apache-maven-3.9.16/bin/mvn test        # 集成测试（需本机 MySQL 测试库）
# 同上 mvn spring-boot:run / mvn clean package

# 前端
cd frontend
npm run dev          # http://localhost:5173（/api 代理到 8080）
npm test             # vitest（几何单测）
npm run build        # tsc 类型检查 + 产物构建
npm run test:e2e     # Playwright（需前后端均已启动）
```

## 关键约定

- **认证**：会话 Cookie；写请求需带 `X-XSRF-TOKEN` 头（值为 `XSRF-TOKEN` Cookie 原文）；未登录 401、越权/不存在一律 404、参数错误 400、冲突 409，错误体为 ProblemDetail
- **数据**：所有时间戳存 UTC（服务层用注入的 `Clock` 显式写入）；事件时间 = 展示文本 `timeLabel` + 排序值 `timeOrder`（`DECIMAL(20,6)`，**接口一律以字符串传输**，前端禁止转 Number）；人物定位 `placements.x/y` 为地图图片内 0–1 归一化坐标，每人全局唯一
- **前端画布**：坐标换算全部收敛在 `frontend/src/features/board/boardGeometry.ts`（纯函数，改前先改测试）；查询数据刷新不得覆盖拖动中的节点（override 机制）；创建/修改后需刷新 board 与 timeline 查询
- **AI**：阿里百炼 DashScope + Spring AI Alibaba（`spring-ai-alibaba-starter-dashscope`）。对话走兼容模式 `/compatible-mode/v1/chat/completions`（默认 `qwen3.8-max`）；文生图与草图编辑走同步多模态端点（默认 `qwen-image-3.0`，编辑参考图经 `input.image_urls`）；OSS 签名 URL 用 `URI.create` 原样下载（`uri(String)` 会二次编码破坏签名）；模型名全部 `AI_*` 环境变量可换
- **AI Key 安全**：页面输入（或环境 `AI_API_KEY`）三级优先级：请求 encryptedKey > 账号密钥文件 > 环境变量。传输 RSA-OAEP（SHA-256/MGF1-SHA-256，注意 SunJCE 默认 MGF1=SHA-1 必须显式 OAEPParameterSpec）；落盘 `KEYSTORE_DIR` AES-256-GCM 加密，不落数据库
- **测试**：AI 集成测试用 `ScriptedTestGateway`（IntegrationTestBase 的 @Import 注册的 @Primary 测试 Bean，注意超类嵌套 @TestConfiguration 不会被自动扫描）；网关 HTTP 细节由 `DashScopeGatewayTest` 用 MockRestServiceServer 覆盖
- **地图**：导航风格程序化地形（前端 `boardTerrain.ts` 种子+标签确定性生成；标签：多山/干旱/多沼泽/多森林/多水）；世界创建自动附带一张默认随机地图；**自定义手绘地图**（`mapStyle=custom`）并存：SVG 编辑器（`MapEditorPage`，图标/画笔/橡皮/撤销，草图逻辑在 `sketchLogic.ts`），保存为 sketchJson + PNG 底图，可经 `POST /api/ai/render-map`（FLUX.1-Kontext 参考图渲染）生成拟真底图
- **开发流程**：新功能先建 Git 分支；TDD（先写失败测试）；每个实施步骤完成后向用户汇报并等确认；不自动 commit/push（需用户明确要求）

## 环境与注意事项

- 本机无 Docker：开发用本机 MySQL 26.7（服务名 `MySQL267`），库 `worldbuilder_dev` / `worldbuilder_test`
- `backend/.env`（gitignored）保存 DB 与 AI 凭据，应用从 `backend/` 目录运行时自动加载
- `prisma/dev.db`、`.env`、`backend/uploads/`、`frontend/node_modules/` 不提交
- 已知边界：单人创作定位后写覆盖，不解决多标签页并发；上传未引用文件不自动清理；搜索为 LIKE，非全文索引
