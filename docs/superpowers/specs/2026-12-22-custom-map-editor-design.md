# 自定义地图编辑器设计

日期：2026-12-22
状态：待批准

## 意图

用户需要「高度自定义的地图生成方式」：在地图编辑界面拖动地形图标（山峰/森林/湖泊/城镇等）、用画笔勾画形状和范围，得到一张粗糙示意图；保存后可以（a）把草图交给 AI 生成拟真渲染图作为真实地图，或（b）直接让 AI 文生图生成真实地图。与现有「随机地形地图」并存，创建地图时二选一。

## 已确认决策

- **两种类型并存**：创建地图时可选「随机地形」或「自定义绘制」；随机地形保持现状（种子+标签）。
- **编辑器核心版**：地形图标拖放（可缩放）、画笔涂绘、橡皮、撤销/清空、画布缩放。单图层。
- **AI 渲染尽量保持布局**：草图作为参考图传给支持图像编辑的模型（默认 FLUX.1-Kontext @ 硅基流动），让「草图上的山在渲染图上也是山」。

## 目标 / 非目标

- 目标：自绘示意图 → 保存 → AI 渲染 → 拟真地图；未渲染时地图板块直接显示草图。
- 非目标：多图层、文字标注、道路自动连接（进阶版再议）；AI 渲染的位置精确对齐（模型能力所限，只能尽量）。

## 数据模型（V5 迁移）

`maps` 表新增：

| 列 | 说明 |
|---|---|
| `map_style VARCHAR(20) NOT NULL DEFAULT 'terrain'` | `terrain` \| `custom` |
| `sketch_json MEDIUMTEXT NULL` | 草图元素数据（可重新编辑） |
| `image_id BIGINT UNSIGNED NULL` | 底图（草图 PNG 或 AI 渲染图），FK → uploads ON DELETE SET NULL |

草图 JSON：

```json
{"width": 800, "height": 533, "elements": [
  {"id": "s1", "type": "stamp", "terrain": "mountain", "x": 120, "y": 80, "scale": 1.2},
  {"id": "p1", "type": "path", "terrain": "forest", "points": [[120,80],[130,85],...], "strokeWidth": 24}
]}
```

- `stamp`：内置 SVG 地形图标（山峰/森林/湖泊/城镇/沙漠/沼泽/丘陵），点击工具后点画布放置，拖拽图标直接放置，可拖动位置、右下角缩放。
- `path`：画笔自由线条（按地形着色与线宽），橡皮=按半径擦除路径上的点（把一条 path 切段）。

## AI 渲染

- 前端保存草图时把 SVG 序列化为 PNG（SVG → canvas → blob，无需后端渲染引擎）并上传，`image_id` 先指向草图 PNG。
- `POST /api/ai/render-map {mapId, prompt?, encryptedKey?}`（后端）：
  1. 读取地图草图 PNG（image_id），作为参考图传给 FLUX.1-Kontext（OpenAI 兼容多模态/图像编辑格式，具体按硅基流动 API 实测调整）；
  2. 渲染完成后把结果存为 upload，返回 uploadId；前端 PATCH 地图 `imageId` 替换底图。
- 直接文生图路径：复用现有 `POST /api/ai/images`，生成后 PATCH 地图 `imageId`。
- 渲染时长 30–90 秒，前端显示进行中状态。

## 地图板块显示

- `terrain` 地图：现状（程序化地形画布）。
- `custom` 地图：显示 `image_id` 图片（草图或渲染图），无图时显示占位提示「进入编辑器绘制」。人物定位、拖放、缩放等画布行为完全复用。

## 实施顺序（每步完成后停下汇报）

1. **后端数据层**：V5 迁移 + Map 实体/Mapper/DTO（mapStyle、sketchJson、imageId、imageAspect）+ 测试
2. **AI render-map 端点**：参考图 → FLUX.1-Kontext 渲染 + mock 测试
3. **地图编辑器页面**：`/worlds/:worldId/maps/:mapId/editor`，SVG 画布 + 图标/画笔/橡皮/撤销/清空 + 保存（序列化 PNG 上传）
4. **创建与显示接线**：创建对话框加「自定义绘制」入口（新建后进编辑器）；地图板块显示草图/渲染图
5. **验证收尾**：E2E（创建自定义地图 → 画几笔 → 保存 → 板块显示草图）、文档更新

## 风险

- FLUX.1-Kontext 的确切 API 形态需实测，失败时降级为普通 img2img（氛围一致）。
- 草图 PNG 前端序列化对复杂 SVG 有兼容性边界（字体/滤镜不用，风险低）。
