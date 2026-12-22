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
- **AI 图片**：OpenAI 兼容 images 接口，厂商与模型走 `AI_BASE_URL`/`AI_API_KEY`/`AI_MODELS` 等环境变量（默认硅基流动），换厂商不改代码；下载生成图用无鉴权客户端，Key 不发给 CDN
- **开发流程**：新功能先建 Git 分支；TDD（先写失败测试）；每个实施步骤完成后向用户汇报并等确认；不自动 commit/push（需用户明确要求）

## 环境与注意事项

- 本机无 Docker：开发用本机 MySQL 26.7（服务名 `MySQL267`），库 `worldbuilder_dev` / `worldbuilder_test`
- `backend/.env`（gitignored）保存 DB 与 AI 凭据，应用从 `backend/` 目录运行时自动加载
- `prisma/dev.db`、`.env`、`backend/uploads/`、`frontend/node_modules/` 不提交
- 已知边界：单人创作定位后写覆盖，不解决多标签页并发；上传未引用文件不自动清理；搜索为 LIKE，非全文索引
