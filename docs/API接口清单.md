# API 接口清单

统一约定：认证为会话 Cookie（登录后 JSESSIONID）；写请求需携带 `X-XSRF-TOKEN` 头（值为 `XSRF-TOKEN` Cookie 的原始内容）；错误响应为 `application/problem+json` 的 ProblemDetail；`timeOrder` 一律以字符串传输；时间戳为 UTC ISO-8601。

## 认证 `/api/auth`

| 方法与路径 | 说明 |
|---|---|
| `POST /register` | 注册，201；邮箱重复 409；密码超 72 字节（UTF-8）400 |
| `POST /login` | 登录，200（建会话）；错误 401 |
| `POST /logout` | 登出，204 |
| `GET /me` | 当前用户，200；未登录 401 |
| `GET /csrf` | 触发下发 `XSRF-TOKEN` Cookie，200 |

## 世界 `/api/worlds`

| 方法与路径 | 说明 |
|---|---|
| `GET /api/worlds` | 当前用户的世界列表（新的在前） |
| `POST /api/worlds` | 创建，201 |
| `GET /api/worlds/{w}` | 世界详情 |
| `PATCH /api/worlds/{w}` | 部分更新（name/description） |
| `DELETE /api/worlds/{w}` | 删除，204（级联删除下属内容） |
| `GET /api/worlds/{w}/board` | 工作台一次取全：世界 + 地图（含 imageAspect）+ 人物（含 placement） |

## 地图 `/api/worlds/{w}/maps`

| 方法与路径 | 说明 |
|---|---|
| `POST /api/worlds/{w}/maps` | 创建，201；`terrainSeed` 缺省随机、`terrainTags` 地貌标签（多山/干旱/多沼泽/多森林/多水）；boardX/Y 默认 0，boardWidth 默认 800 |
| `PATCH /api/maps/{id}` | 部分更新；terrainSeed 换种子、terrainTags 整体替换 |
| `DELETE /api/maps/{id}` | 删除，204；其上定位消失，引用事件 mapId 置空 |

地图为程序化生成的导航风格地貌（种子 + 标签决定，前端确定性渲染）；**创建世界时自动生成一张包含大部分地貌的默认随机地图**。`mapStyle=custom` 的手绘地图带 `sketchJson`（草图数据）与 `imageId`（底图：草图 PNG 或 AI 渲染图），`terrain/custom` 两种类型并存。

## 人物 `/api/worlds/{w}/characters`

| 方法与路径 | 说明 |
|---|---|
| `POST /api/worlds/{w}/characters` | 创建，201 |
| `GET /api/characters/{id}` | 详情（含 placement，未放置为 null） |
| `PATCH /api/characters/{id}` | 部分更新；`clearAvatar: true` 清除头像 |
| `DELETE /api/characters/{id}` | 删除，204（级联清理参与关系与定位） |

## 定位 `/api/worlds/{w}/characters/{c}/placement`

| 方法与路径 | 说明 |
|---|---|
| `PUT ...` | 放置/移动（upsert），x/y 为图片内 0–1 归一化坐标 |
| `DELETE ...` | 取消定位，204（幂等） |

## 事件 `/api/worlds/{w}/events`

| 方法与路径 | 说明 |
|---|---|
| `POST /api/worlds/{w}/events` | 创建，201；participants 整体保存（含 roleNote）；可带 `coverId` 封面 |
| `GET /api/events/{id}` | 详情（参与人物含姓名头像） |
| `PATCH /api/events/{id}` | 部分更新；participants 非 null 时整体替换；`clearMap: true` / `clearCover: true` 清除地点/封面 |
| `DELETE /api/events/{id}` | 删除，204 |
| `GET /api/worlds/{w}/events/next-time-order` | 下一个可用排序值（max+1，空世界为 1） |
| `GET /api/worlds/{w}/timeline?characterId=&mapId=` | 按 (time_order, id) 升序的时间线，两个筛选可组合 |

## AI 图片生成 `/api/ai`

| 方法与路径 | 说明 |
|---|---|
| `GET /api/ai/public-key` | RSA 公钥（SPKI base64），前端用它加密 Key 后再传输 |
| `GET /api/ai/models` | 可用模型列表 + 默认模型 + `enabled` |
| `GET /api/ai/settings` | `{hasSavedKey}` 该账号是否有本地密钥文件 |
| `PUT /api/ai/settings` | `{encryptedKey}`（RSA-OAEP/SHA-256 加密）保存到本地 keystore |
| `DELETE /api/ai/settings` | 清除该账号的本地密钥文件 |
| `POST /api/ai/images` | `{prompt, model?, encryptedKey?}` → 调用 OpenAI 兼容 images 接口，下载结果存为 upload，201；服务商错误 502 |
| `POST /api/ai/render-map` | `{mapId, prompt?, encryptedKey?}` → 取该自定义地图的草图 PNG 作为参考图，调渲染模型（`AI_RENDER_MODEL`，默认 FLUX.1-Kontext）保持布局渲染拟真地图，201 返回新 upload（前端自行 PATCH 地图 imageId） |

**Key 安全模型**：传输时浏览器用后端公钥 RSA-OAEP（SHA-256，MGF1=SHA-256）加密；落盘为 `KEYSTORE_DIR/user-{id}.key`，AES-256-GCM 加密（主密钥自动生成于 `KEYSTORE_DIR/master.key`）；**不写入数据库**。解密后的明文只在内存中用于当次请求的 Authorization 头。

**Key 解析优先级：请求里的 `encryptedKey` > 该账号保存的密钥文件 > 环境变量 `AI_API_KEY`**。页面输入不勾选保存时仅当次请求携带；勾选保存则写入本地密钥文件（每个账号独立）。

**服务商**：阿里云百炼（DashScope），接入 Spring AI Alibaba 框架（`spring-ai-alibaba-starter-dashscope`）。对话走兼容模式 `/compatible-mode/v1/chat/completions`（默认 `qwen3.8-max`）；文生图与参考图编辑走同步多模态端点 `/api/v1/services/aigc/multimodal-generation/generation`（默认 `qwen-image-3.0`，编辑时参考图经 `input.image_urls` 传入）；结果 OSS 签名 URL 原样下载（不二次编码）。模型名均可通过 `AI_*` 环境变量更换。

## 上传 `/api/uploads`

| 方法与路径 | 说明 |
|---|---|
| `POST /api/uploads` | multipart 字段 `file`；JPG/PNG/WebP（按内容嗅探），≤10MB；201 |
| `GET /api/uploads/{id}` | 按所有者校验后返回图片字节 |

## 人物关系 `/api/worlds/{w}/relationships`

`GET` → `{characters: [{characterId, name, avatarId}], links: [{source, target, weight}]}`。关系由「共同参与事件」派生，weight 为共同事件数。

## 导入 `/api/import`

`POST`（multipart：`file` = txt/md/docx 设定文档，`images` = 可选多图 ≤10，`encryptedKey` = 可选 RSA 加密 Key）→ 调用配置的文本模型（`AI_TEXT_MODEL`，默认 SiliconFlow `deepseek-ai/DeepSeek-V3`）解析文档，自动创建**新世界**及地图/人物/事件，图片按模型的 imageNumber 提示分配给实体，201 返回 `{worldId, worldName, maps, characters, events}`。AI 输出不可解析时 502。

## 搜索 `/api/worlds/{w}/search?q=`

返回 `{ maps, characters, events }` 三组结果，各限量 10 条；LIKE 通配符（`%`、`_`、`\`）按字面匹配。

## 越权与不存在的统一语义

除认证接口外，所有接口都以「当前用户」为范围：不属于当前用户的资源一律 404（不区分不存在与无权）；未登录一律 401；参数校验失败 400；唯一约束冲突 409。
