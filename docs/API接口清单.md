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
| `POST /api/worlds/{w}/maps` | 创建，201；boardX/Y 默认 0，boardWidth 默认 800 |
| `PATCH /api/maps/{id}` | 部分更新；`clearImage: true` 清除图片 |
| `DELETE /api/maps/{id}` | 删除，204；其上定位消失，引用事件 mapId 置空 |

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
| `GET /api/ai/models` | 可用模型列表 + 默认模型 + `enabled`（未配置 Key 为 false） |
| `POST /api/ai/images` | `{prompt, model?}` → 调用 OpenAI 兼容 images 接口，下载结果存为 upload，201；服务商错误 502 |

AI 配置全部走环境变量（`AI_BASE_URL`/`AI_API_KEY`/`AI_MODELS`/`AI_DEFAULT_MODEL`/`AI_IMAGE_SIZE`），默认硅基流动，换厂商不改代码。

## 上传 `/api/uploads`

| 方法与路径 | 说明 |
|---|---|
| `POST /api/uploads` | multipart 字段 `file`；JPG/PNG/WebP（按内容嗅探），≤10MB；201 |
| `GET /api/uploads/{id}` | 按所有者校验后返回图片字节 |

## 搜索 `/api/worlds/{w}/search?q=`

返回 `{ maps, characters, events }` 三组结果，各限量 10 条；LIKE 通配符（`%`、`_`、`\`）按字面匹配。

## 越权与不存在的统一语义

除认证接口外，所有接口都以「当前用户」为范围：不属于当前用户的资源一律 404（不区分不存在与无权）；未登录一律 401；参数校验失败 400；唯一约束冲突 409。
