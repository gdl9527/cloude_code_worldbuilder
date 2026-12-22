import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Eraser, Minus, MousePointer2, Paintbrush, Plus, Save, Sparkles, Trash2, Undo2, ZoomIn } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api/client';
import { renderMap, uploadImage, useAiSettings, useBoard } from '../api/hooks';
import { encryptKeyForTransport } from '../api/keyTransport';
import { Button } from '../components/ui/button';
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogTitle,
  DialogTrigger,
} from '../components/ui/dialog';
import { Input } from '../components/ui/input';
import { generateTerrainSketch } from '../features/board/boardTerrain';
import { SketchSvg } from '../features/editor/SketchSvg';
import {
  eraseFromPath,
  gridCoordinateOf,
  hitTestStamp,
  shouldHandleDeleteKey,
  SKETCH_HEIGHT,
  SKETCH_WIDTH,
  STAMP_RADIUS,
  TERRAIN_BY_KIND,
  TERRAIN_DEFS,
  toSvgMarkup,
  type SketchData,
  type SketchElement,
  type TerrainKind,
} from '../features/editor/sketchLogic';

type Tool = 'select' | 'stamp' | 'brush' | 'eraser';

function newId(): string {
  return `${Date.now()}-${Math.floor(Math.random() * 1e6)}`;
}

async function svgMarkupToPngBlob(markup: string): Promise<Blob> {
  const url = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(markup);
  const img = new Image();
  await new Promise<void>((resolve, reject) => {
    img.onload = () => resolve();
    img.onerror = () => reject(new Error('SVG 渲染失败'));
    img.src = url;
  });
  const canvas = document.createElement('canvas');
  canvas.width = SKETCH_WIDTH;
  canvas.height = SKETCH_HEIGHT;
  const ctx = canvas.getContext('2d');
  if (!ctx) throw new Error('canvas 不可用');
  ctx.drawImage(img, 0, 0, SKETCH_WIDTH, SKETCH_HEIGHT);
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('PNG 导出失败'))), 'image/png'),
  );
}

/** Custom map sketch editor: terrain stamps + brush + eraser + undo, saves sketch + PNG. */
export function MapEditorPage() {
  const { worldId, mapId } = useParams();
  const worldIdNum = Number(worldId);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const board = useBoard(worldIdNum);
  const map = board.data?.maps.find((m) => m.id === Number(mapId));

  const [elements, setElements] = useState<SketchElement[]>([]);
  const [history, setHistory] = useState<SketchElement[][]>([]);
  const [tool, setTool] = useState<Tool>('stamp');
  const [terrain, setTerrain] = useState<TerrainKind>('mountain');
  const [brushSize, setBrushSize] = useState(24);
  const [zoom, setZoom] = useState(1);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const canvasWrapRef = useRef<HTMLDivElement>(null);
  const [pointerCoord, setPointerCoord] = useState('A1');
  const drawingRef = useRef<{
    id: string;
    kind: TerrainKind;
    width: number;
    points: [number, number][];
  } | null>(null);
  const dragRef = useRef<{
    id: string;
    startX: number;
    startY: number;
    origX: number;
    origY: number;
  } | null>(null);
  const resizeRef = useRef<{ id: string; origScale: number; startDist: number } | null>(null);

  useEffect(() => {
    if (!map) return;
    try {
      const sketch = map.sketchJson ? (JSON.parse(map.sketchJson) as SketchData) : null;
      if (sketch) {
        setElements(sketch.elements ?? []);
      } else if (map.mapStyle === 'terrain') {
        // Terrain maps start from their deterministic generated sketch.
        setElements(generateTerrainSketch(map.terrainSeed, map.terrainTags));
      } else {
        setElements([]);
      }
    } catch {
      setElements([]);
    }
  }, [map]);

  const upload = uploadImage();
  const saveMutation = useMutation({
    mutationFn: async () => {
      if (!map) throw new Error('地图未加载');
      const sketch: SketchData = { width: SKETCH_WIDTH, height: SKETCH_HEIGHT, elements };
      await api(`/api/maps/${map.id}`, {
        method: 'PATCH',
        // Keep the map's own style: terrain maps stay terrain maps with a manual sketch.
        body: { sketchJson: JSON.stringify(sketch), mapStyle: map.mapStyle },
      });
      const blob = await svgMarkupToPngBlob(toSvgMarkup(sketch));
      const file = new File([blob], 'map-sketch.png', { type: 'image/png' });
      const dto = await upload.mutateAsync(file);
      await api(`/api/maps/${map.id}`, { method: 'PATCH', body: { imageId: dto.id } });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['board', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
    onError: (err) => setError(err instanceof Error ? err.message : '保存失败'),
  });

  // ---- AI render (sketch -> realistic map) ----
  const aiSettings = useAiSettings();
  const render = renderMap();
  const [renderOpen, setRenderOpen] = useState(false);
  const [renderPrompt, setRenderPrompt] = useState('');
  const [renderKey, setRenderKey] = useState('');
  const [renderError, setRenderError] = useState<string | null>(null);

  const renderMutation = useMutation({
    mutationFn: async () => {
      if (!map) throw new Error('地图未加载');
      const encryptedKey = renderKey.trim()
        ? await encryptKeyForTransport(renderKey.trim())
        : undefined;
      const dto = await render.mutateAsync({
        mapId: map.id,
        prompt: renderPrompt.trim() || undefined,
        encryptedKey,
      });
      await api(`/api/maps/${map.id}`, { method: 'PATCH', body: { imageId: dto.id } });
    },
    onSuccess: () => {
      setRenderOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['board', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
    onError: (err) => setRenderError(err instanceof Error ? err.message : '渲染失败'),
  });

  // ---- Map rename (title bar input) ----
  const [mapName, setMapName] = useState(map?.name ?? '');
  useEffect(() => {
    setMapName(map?.name ?? '');
  }, [map?.name]);

  const renameMutation = useMutation({
    mutationFn: async (name: string) => {
      if (!map) throw new Error('地图未加载');
      await api(`/api/maps/${map.id}`, { method: 'PATCH', body: { name } });
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['board', worldIdNum] });
    },
    onError: (err) => setError(err instanceof Error ? err.message : '改名失败'),
  });

  function commitRename() {
    const name = mapName.trim();
    if (!name || name === map?.name) {
      setMapName(map?.name ?? '');
      return;
    }
    renameMutation.mutate(name);
  }

  // Delete/Backspace removes the selected stamp (not while typing in a field).
  // Must stay before the early returns below so the hook count is stable.
  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (
        (event.key === 'Delete' || event.key === 'Backspace') &&
        selectedId &&
        shouldHandleDeleteKey(document.activeElement)
      ) {
        event.preventDefault();
        deleteStamp(selectedId);
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedId, elements]);

  if (board.isLoading) {
    return <div className="flex h-screen items-center justify-center text-zinc-500">加载中…</div>;
  }
  if (!map) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-3 text-zinc-500">
        <p>地图不存在或无法访问</p>
        <Link to={`/worlds/${worldIdNum}`} className="text-sky-400 hover:underline">
          返回世界
        </Link>
      </div>
    );
  }

  function pushHistory() {
    setHistory((h) => [...h, elements]);
  }

  function commit(next: SketchElement[]) {
    pushHistory();
    setElements(next);
  }

  function toSketchPoint(event: React.PointerEvent): [number, number] {
    const rect = canvasWrapRef.current!.getBoundingClientRect();
    return [
      ((event.clientX - rect.left) / rect.width) * SKETCH_WIDTH,
      ((event.clientY - rect.top) / rect.height) * SKETCH_HEIGHT,
    ];
  }

  function onPointerDown(event: React.PointerEvent) {
    const point = toSketchPoint(event);
    if (tool === 'stamp') {
      const element: SketchElement = {
        id: newId(),
        type: 'stamp',
        terrain,
        x: point[0],
        y: point[1],
        scale: 1,
      };
      commit([...elements, element]);
      setSelectedId(element.id);
      setTool('select');
      return;
    }
    if (tool === 'brush') {
      drawingRef.current = { id: newId(), kind: terrain, width: brushSize, points: [point] };
      return;
    }
    if (tool === 'eraser') {
      drawingRef.current = { id: 'eraser', kind: 'forest', width: brushSize, points: [point] };
      return;
    }
    // select: hit test for stamp dragging / resize handle
    const hit = [...elements].reverse().find(
      (el): el is Extract<SketchElement, { type: 'stamp' }> =>
        el.type === 'stamp' && hitTestStamp(el, point[0], point[1]),
    );
    setSelectedId(hit ? hit.id : null);
    if (hit) {
      dragRef.current = { id: hit.id, startX: point[0], startY: point[1], origX: hit.x, origY: hit.y };
    }
  }

  function onPointerMove(event: React.PointerEvent) {
    const point = toSketchPoint(event);
    setPointerCoord(gridCoordinateOf(point[0], point[1]));
    if (drawingRef.current) {
      const draw = drawingRef.current;
      if (draw.id === 'eraser') {
        setElements((prev) => {
          const next: SketchElement[] = [];
          for (const element of prev) {
            if (element.type === 'path') {
              const segments = eraseFromPath(element.points, point[0], point[1], draw.width);
              for (const segment of segments) {
                next.push({ ...element, id: newId(), points: segment });
              }
            } else {
              next.push(element);
            }
          }
          return next;
        });
        return;
      }
      draw.points.push(point);
      setElements((prev) => {
        const others = prev.filter((el) => el.id !== draw.id);
        return [
          ...others,
          { id: draw.id, type: 'path', terrain: draw.kind, points: [...draw.points], strokeWidth: draw.width },
        ];
      });
      return;
    }
    if (dragRef.current) {
      const drag = dragRef.current;
      const dx = point[0] - drag.startX;
      const dy = point[1] - drag.startY;
      setElements((prev) =>
        prev.map((el) =>
          el.id === drag.id && el.type === 'stamp'
            ? { ...el, x: drag.origX + dx, y: drag.origY + dy }
            : el,
        ),
      );
      return;
    }
    if (resizeRef.current) {
      const stamp = elements.find((el) => el.id === resizeRef.current!.id);
      if (stamp && stamp.type === 'stamp') {
        const dist = Math.hypot(point[0] - stamp.x, point[1] - stamp.y);
        const scale = Math.max(0.3, Math.min(4, (dist / STAMP_RADIUS) * (resizeRef.current.origScale / (resizeRef.current.startDist / STAMP_RADIUS))));
        setElements((prev) => prev.map((el) => (el.id === stamp.id ? { ...el, scale } : el)));
      }
    }
  }

  function onPointerUp() {
    if (drawingRef.current && drawingRef.current.id !== 'eraser' && drawingRef.current.points.length > 1) {
      pushHistory();
    }
    drawingRef.current = null;
    dragRef.current = null;
    resizeRef.current = null;
  }

  function undo() {
    const previous = history[history.length - 1];
    if (!previous) return;
    setHistory((h) => h.slice(0, -1));
    setElements(previous);
  }

  function clearAll() {
    if (elements.length === 0) return;
    pushHistory();
    setElements([]);
  }

  const selectedStamp = selectedId
    ? elements.find(
        (el): el is Extract<SketchElement, { type: 'stamp' }> =>
          el.id === selectedId && el.type === 'stamp',
      )
    : null;

  function updateStampLabel(stampId: string, label: string) {
    setElements((prev) =>
      prev.map((el) => (el.id === stampId && el.type === 'stamp' ? { ...el, label } : el)),
    );
  }

  function deleteStamp(stampId: string) {
    pushHistory();
    setElements((prev) => prev.filter((el) => el.id !== stampId));
    setSelectedId(null);
  }

  return (
    <div className="flex h-screen flex-col">
      {/* Top bar */}
      <header className="flex h-14 items-center gap-3 border-b border-zinc-800 bg-zinc-950 px-4">
        <Link to={`/worlds/${worldIdNum}`} className="text-zinc-400 hover:text-zinc-200" title="返回世界">
          <ArrowLeft className="h-5 w-5" />
        </Link>
        <div className="flex items-center gap-2">
          <span className="text-sm text-zinc-500">编辑地图</span>
          <Input
            className="h-8 w-56 text-lg font-semibold"
            placeholder="地图名称"
            value={mapName}
            onChange={(e) => setMapName(e.target.value)}
            onBlur={commitRename}
            onKeyDown={(e) => {
              if (e.key === 'Enter') (e.target as HTMLInputElement).blur();
            }}
          />
        </div>
        <div className="ml-auto flex items-center gap-2">
          <Button variant="ghost" size="sm" onClick={undo} disabled={history.length === 0} title="撤销">
            <Undo2 className="h-4 w-4" /> 撤销
          </Button>
          <Button variant="ghost" size="sm" onClick={clearAll} disabled={elements.length === 0} title="清空">
            <Trash2 className="h-4 w-4" /> 清空
          </Button>
          <Button size="sm" disabled={saveMutation.isPending} onClick={() => { setError(null); saveMutation.mutate(); }}>
            <Save className="h-4 w-4" />
            {saveMutation.isPending ? '保存中…' : '保存'}
          </Button>
          <Dialog open={renderOpen} onOpenChange={setRenderOpen}>
            <DialogTrigger>
              <Button size="sm" variant="secondary" disabled={!map.imageId} title={map.imageId ? 'AI 渲染拟真地图' : '请先保存草图'}>
                <Sparkles className="h-4 w-4" />
                AI 渲染
              </Button>
            </DialogTrigger>
            <DialogContent>
              <DialogTitle>AI 渲染拟真地图</DialogTitle>
              <DialogDescription className="mb-4">
                草图作为参考图，AI 保持布局渲染成写实地图（约 30–60 秒）
              </DialogDescription>
              <div className="space-y-3">
                <Input
                  placeholder="风格补充（可选），如：水墨风格 / 羊皮卷风格"
                  value={renderPrompt}
                  onChange={(e) => setRenderPrompt(e.target.value)}
                />
                <Input
                  type="password"
                  placeholder={aiSettings.data?.hasSavedKey ? '已保存密钥（留空则使用）' : 'API Key（传输加密）'}
                  value={renderKey}
                  onChange={(e) => setRenderKey(e.target.value)}
                  autoComplete="off"
                />
                {renderError && <p className="text-sm text-red-400">{renderError}</p>}
                <div className="flex justify-end gap-2">
                  <DialogClose>
                    <Button type="button" variant="ghost" size="sm">
                      取消
                    </Button>
                  </DialogClose>
                  <Button
                    size="sm"
                    disabled={renderMutation.isPending}
                    onClick={() => {
                      setRenderError(null);
                      renderMutation.mutate();
                    }}
                  >
                    <Sparkles className="h-4 w-4" />
                    {renderMutation.isPending ? '渲染中…' : '开始渲染'}
                  </Button>
                </div>
              </div>
            </DialogContent>
          </Dialog>
        </div>
      </header>

      <div className="flex flex-1 overflow-hidden">
        {/* Left toolbar: tools fixed, terrain list scrollable */}
        <aside className="flex w-20 shrink-0 flex-col border-r border-zinc-800 bg-zinc-950 p-2">
          <div className="space-y-1">
            <button
              className={`flex w-full flex-col items-center gap-0.5 rounded p-2 text-[10px] cursor-pointer ${tool === 'select' ? 'bg-zinc-800 text-zinc-100' : 'text-zinc-400 hover:bg-zinc-900'}`}
              onClick={() => setTool('select')}
            >
              <MousePointer2 className="h-4 w-4" /> 选择
            </button>
            <button
              className={`flex w-full flex-col items-center gap-0.5 rounded p-2 text-[10px] cursor-pointer ${tool === 'brush' ? 'bg-zinc-800 text-zinc-100' : 'text-zinc-400 hover:bg-zinc-900'}`}
              onClick={() => setTool('brush')}
            >
              <Paintbrush className="h-4 w-4" /> 画笔
            </button>
            <button
              className={`flex w-full flex-col items-center gap-0.5 rounded p-2 text-[10px] cursor-pointer ${tool === 'eraser' ? 'bg-zinc-800 text-zinc-100' : 'text-zinc-400 hover:bg-zinc-900'}`}
              onClick={() => setTool('eraser')}
            >
              <Eraser className="h-4 w-4" /> 橡皮
            </button>
          </div>
          <div className="my-1 border-t border-zinc-800" />
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto pr-0.5">
          {TERRAIN_DEFS.map((def) => (
            <button
              key={def.kind}
              className={`flex w-full flex-col items-center gap-0.5 rounded p-2 text-[10px] cursor-pointer ${
                tool === 'stamp' && terrain === def.kind
                  ? 'bg-zinc-800 text-zinc-100'
                  : 'text-zinc-400 hover:bg-zinc-900'
              }`}
              onClick={() => {
                setTerrain(def.kind);
                setTool((t) => (t === 'eraser' || t === 'select' ? 'stamp' : t));
              }}
              title={def.label}
            >
              <svg viewBox="0 0 40 40" className="h-6 w-6">
                {def.paths.map((d, i) => (
                  <path key={i} d={d} fill={def.color} stroke="rgba(0,0,0,0.25)" strokeWidth={1} />
                ))}
              </svg>
              {def.label}
            </button>
          ))}
          </div>
          <div className="my-1 border-t border-zinc-800" />
          <div className="space-y-1 px-1">
            <label className="block text-center text-[10px] text-zinc-500">
              大小 {brushSize}
            </label>
            <input
              type="range"
              min={6}
              max={60}
              value={brushSize}
              onChange={(e) => setBrushSize(Number(e.target.value))}
              className="w-full accent-zinc-400"
            />
          </div>
        </aside>

        {/* Canvas */}
        <main className="flex flex-1 items-center justify-center overflow-auto bg-zinc-900 p-6">
          <div className="flex flex-col gap-2">
            <div className="flex items-center justify-center gap-2">
              <Button variant="outline" size="icon" onClick={() => setZoom((z) => Math.max(0.2, z - 0.1))}>
                <Minus className="h-4 w-4" />
              </Button>
              <span className="w-12 text-center text-xs text-zinc-500">{Math.round(zoom * 100)}%</span>
              <Button variant="outline" size="icon" onClick={() => setZoom((z) => Math.min(3, z + 0.1))}>
                <Plus className="h-4 w-4" />
              </Button>
              <Button variant="outline" size="icon" onClick={() => setZoom(1)} title="适应">
                <ZoomIn className="h-4 w-4" />
              </Button>
            </div>
            {selectedStamp && (
              <div className="flex items-center gap-2 rounded border border-zinc-800 bg-zinc-950 px-3 py-1.5 text-sm">
                <span className="shrink-0 text-zinc-400">
                  地形：<span className="text-zinc-200">{TERRAIN_BY_KIND[selectedStamp.terrain].label}</span>
                </span>
                <Input
                  className="h-7 w-48"
                  placeholder="自定义名称（如：白漫城）"
                  value={selectedStamp.label ?? ''}
                  onChange={(e) => updateStampLabel(selectedStamp.id, e.target.value)}
                />
                <button
                  className="shrink-0 text-zinc-500 hover:text-red-400 cursor-pointer"
                  title="删除该地形标识"
                  onClick={() => deleteStamp(selectedStamp.id)}
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            )}
            <div
              ref={canvasWrapRef}
              data-testid="sketch-canvas"
              className="rounded border border-zinc-700 shadow-xl"
              style={{ width: SKETCH_WIDTH * zoom, height: SKETCH_HEIGHT * zoom, touchAction: 'none' }}
            >
              <SketchSvg
                elements={elements}
                width={SKETCH_WIDTH}
                height={SKETCH_HEIGHT}
                selectedId={selectedId}
                onResizeHandlePointerDown={(e, stampId) => {
                  const stamp = elements.find((el) => el.id === stampId);
                  if (!stamp || stamp.type !== 'stamp') return;
                  const p = toSketchPoint(e);
                  resizeRef.current = {
                    id: stamp.id,
                    origScale: stamp.scale,
                    startDist: Math.max(1, Math.hypot(p[0] - stamp.x, p[1] - stamp.y)),
                  };
                }}
                onDeleteStamp={deleteStamp}
                onPointerDown={onPointerDown}
                onPointerMove={onPointerMove}
                onPointerUp={onPointerUp}
                onPointerLeave={onPointerUp}
              />
            </div>
            <p className="text-center text-xs text-zinc-600">
              坐标 {pointerCoord} · 点击地形图标放置 · 画笔涂绘 · 橡皮擦除 · 选择后可拖动和缩放 · 右上角保存
            </p>
          </div>
        </main>
      </div>
      {error && (
        <div className="fixed bottom-4 left-1/2 z-50 -translate-x-1/2 rounded-lg border border-red-800 bg-red-950 px-4 py-2 text-sm text-red-300">
          {error}
        </div>
      )}
    </div>
  );
}
