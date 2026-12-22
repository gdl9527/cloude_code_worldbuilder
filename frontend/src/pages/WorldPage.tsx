import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ChevronDown, Map as MapIcon, Pencil, Plus, Trash2, Users } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { api } from '../api/client';
import { imageUrl, useBoard, useSearch } from '../api/hooks';
import type { PlacementDto } from '../api/types';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '../components/ui/tabs';
import {
  CreateCharacterDialog,
  CreateEventDialog,
  CreateMapDialog,
} from '../features/create/CreateDialogs';
import { WorldCanvas, type CanvasHandle } from '../features/board/WorldCanvas';
import { RightDrawer } from '../features/timeline/RightDrawer';

interface ToastState {
  message: string;
  undo?: () => void;
}

export function WorldPage() {
  const { worldId } = useParams();
  const id = Number(worldId);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const board = useBoard(id);
  const canvasRef = useRef<CanvasHandle>(null);
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const search = useSearch(id, debouncedQuery);
  const [createMenuOpen, setCreateMenuOpen] = useState(false);
  const [searchParams, setSearchParams] = useSearchParams();
  const timelineOpen = searchParams.get('panel') === 'timeline';
  const [toast, setToast] = useState<ToastState | null>(null);

  const setTimelineOpen = (open: boolean) => {
    const next = new URLSearchParams(searchParams);
    if (open) {
      next.set('panel', 'timeline');
    } else {
      next.delete('panel');
    }
    setSearchParams(next, { replace: true });
  };

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(query), 300);
    return () => window.clearTimeout(timer);
  }, [query]);

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(null), 5000);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const showToast = (message: string, undo?: () => void) => setToast({ message, undo });

  const moveMap = useMutation({
    mutationFn: ({ mapId, boardX, boardY }: { mapId: number; boardX: number; boardY: number }) =>
      api(`/api/maps/${mapId}`, { method: 'PATCH', body: { boardX, boardY } }),
    onSuccess: () => board.refetch(),
    onError: () => board.refetch(),
  });

  const resizeMap = useMutation({
    mutationFn: ({ mapId, boardWidth }: { mapId: number; boardWidth: number }) =>
      api(`/api/maps/${mapId}`, { method: 'PATCH', body: { boardWidth } }),
    onSuccess: () => board.refetch(),
    onError: () => board.refetch(),
  });

  const deleteMap = useMutation({
    mutationFn: (mapId: number) => api(`/api/maps/${mapId}`, { method: 'DELETE' }),
    onSuccess: () => refreshWorldData(),
  });

  const deleteCharacter = useMutation({
    mutationFn: (characterId: number) => api(`/api/characters/${characterId}`, { method: 'DELETE' }),
    onSuccess: () => refreshWorldData(),
  });

  const placeCharacter = useMutation({
    mutationFn: ({
      characterId,
      mapId,
      x,
      y,
    }: {
      characterId: number;
      mapId: number;
      x: number;
      y: number;
    }) => api(`/api/worlds/${id}/characters/${characterId}/placement`, { method: 'PUT', body: { mapId, x, y } }),
    onSuccess: () => board.refetch(),
    onError: () => board.refetch(),
  });

  if (board.isLoading) {
    return <div className="flex h-screen items-center justify-center text-zinc-500">加载世界…</div>;
  }
  if (board.isError || !board.data) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-3 text-zinc-500">
        <p>世界不存在或无法访问</p>
        <Link to="/" className="text-sky-400 hover:underline">
          返回首页
        </Link>
      </div>
    );
  }

  const { maps, characters } = board.data;

  const handleMoveMap = async (mapId: number, boardX: number, boardY: number) => {
    await moveMap.mutateAsync({ mapId, boardX, boardY });
  };

  const handleResizeMap = async (mapId: number, boardWidth: number) => {
    await resizeMap.mutateAsync({ mapId, boardWidth });
  };

  const handlePlaceCharacter = async (
    characterId: number,
    mapId: number,
    x: number,
    y: number,
    _previous: PlacementDto | null,
  ) => {
    await placeCharacter.mutateAsync({ characterId, mapId, x, y });
  };

  const searchHits =
    search.data && debouncedQuery.trim()
      ? search.data.maps.length + search.data.characters.length + search.data.events.length
      : 0;

  /** After creating content, refresh the canvas data and the timeline. */
  const refreshWorldData = () => {
    void board.refetch();
    void queryClient.invalidateQueries({ queryKey: ['timeline', id] });
  };

  return (
    <div className="flex h-screen flex-col">
      {/* Top bar */}
      <header className="flex h-14 items-center gap-3 border-b border-zinc-800 bg-zinc-950 px-4">
        <Link to="/" className="text-zinc-400 hover:text-zinc-200" title="返回首页">
          <ArrowLeft className="h-5 w-5" />
        </Link>
        <h1 className="max-w-40 truncate text-lg font-semibold">{board.data.world.name}</h1>

        <div className="relative ml-auto w-72">
          <Input
            placeholder="搜索地图、人物、事件…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          {debouncedQuery.trim() && (
            <div className="absolute left-0 right-0 top-10 z-50 rounded-md border border-zinc-700 bg-zinc-900 p-1 shadow-xl">
              {search.isLoading && <p className="p-2 text-sm text-zinc-500">搜索中…</p>}
              {search.data && searchHits === 0 && (
                <p className="p-2 text-sm text-zinc-500">没有匹配结果</p>
              )}
              {search.data && search.data.maps.length > 0 && (
                <div className="px-2 pt-2 pb-1 text-xs text-zinc-500">地图</div>
              )}
              {search.data?.maps.map((m) => (
                <button
                  key={`m-${m.id}`}
                  className="flex w-full items-center gap-2 rounded px-2 py-1.5 text-left text-sm hover:bg-zinc-800 cursor-pointer"
                  onClick={() => {
                    canvasRef.current?.focusMap(m.id);
                    setQuery('');
                  }}
                >
                  <MapIcon className="h-4 w-4 text-zinc-500" /> {m.name}
                </button>
              ))}
              {search.data && search.data.characters.length > 0 && (
                <div className="px-2 pt-2 pb-1 text-xs text-zinc-500">人物</div>
              )}
              {search.data?.characters.map((c) => (
                <button
                  key={`c-${c.id}`}
                  className="flex w-full items-center gap-2 rounded px-2 py-1.5 text-left text-sm hover:bg-zinc-800 cursor-pointer"
                  onClick={() => {
                    const placed = characters.find((bc) => bc.id === c.id)?.placement;
                    if (placed) {
                      canvasRef.current?.focusCharacter(c.id);
                    }
                    navigate(`/worlds/${id}/characters/${c.id}`);
                    setQuery('');
                  }}
                >
                  <Users className="h-4 w-4 text-zinc-500" /> {c.name}
                </button>
              ))}
              {search.data && search.data.events.length > 0 && (
                <div className="px-2 pt-2 pb-1 text-xs text-zinc-500">事件</div>
              )}
              {search.data?.events.map((e) => (
                <button
                  key={`e-${e.id}`}
                  className="block w-full rounded px-2 py-1.5 text-left text-sm hover:bg-zinc-800 cursor-pointer"
                  onClick={() => {
                    navigate(`/worlds/${id}/events/${e.id}`);
                    setQuery('');
                  }}
                >
                  {e.title}
                  <span className="ml-2 text-xs text-zinc-500">{e.timeLabel}</span>
                </button>
              ))}
            </div>
          )}
        </div>

        {/* Create menu */}
        <div className="relative">
          <Button onClick={() => setCreateMenuOpen((v) => !v)}>
            <Plus className="h-4 w-4" /> 创建 <ChevronDown className="h-3 w-3" />
          </Button>
          {createMenuOpen && (
            <>
              <div className="fixed inset-0 z-40" onClick={() => setCreateMenuOpen(false)} />
              <div className="absolute right-0 top-10 z-50 w-36 rounded-md border border-zinc-700 bg-zinc-900 p-1 shadow-xl">
                <CreateMapDialog
                  worldId={id}
                  onCreated={(mapId, style) => {
                    setCreateMenuOpen(false);
                    refreshWorldData();
                    if (style === 'custom') {
                      navigate(`/worlds/${id}/maps/${mapId}/editor`);
                    }
                  }}
                />
                <CreateCharacterDialog
                  worldId={id}
                  onCreated={() => {
                    setCreateMenuOpen(false);
                    refreshWorldData();
                  }}
                />
                <CreateEventDialog
                  worldId={id}
                  maps={maps}
                  characters={characters}
                  onCreated={() => {
                    setCreateMenuOpen(false);
                    refreshWorldData();
                  }}
                />
              </div>
            </>
          )}
        </div>

        <Button variant="secondary" onClick={() => setTimelineOpen(!timelineOpen)}>
          时间线
        </Button>
      </header>

      <div className="flex flex-1 overflow-hidden">
        {/* Left panel */}
        <aside className="w-64 shrink-0 border-r border-zinc-800 bg-zinc-950 p-3">
          <Tabs defaultValue="maps">
            <TabsList>
              <TabsTrigger value="maps">地图 ({maps.length})</TabsTrigger>
              <TabsTrigger value="characters">人物 ({characters.length})</TabsTrigger>
            </TabsList>
            <TabsContent value="maps" className="mt-3 space-y-1">
              {maps.map((m) => (
                <div
                  key={m.id}
                  className="group flex w-full items-center gap-2 rounded px-2 py-1.5 text-sm text-zinc-300 hover:bg-zinc-800"
                >
                  <button
                    className="flex min-w-0 flex-1 items-center gap-2 text-left cursor-pointer"
                    onClick={() => canvasRef.current?.focusMap(m.id)}
                  >
                    <MapIcon className="h-4 w-4 shrink-0 text-zinc-500" />
                    <span className="truncate">{m.name}</span>
                    {m.mapStyle === 'custom' && (
                      <span className="shrink-0 rounded bg-zinc-800 px-1 text-[10px] text-zinc-400">手绘</span>
                    )}
                  </button>
                  <button
                    className="shrink-0 text-zinc-600 opacity-0 group-hover:opacity-100 hover:text-sky-400 cursor-pointer"
                    title="编辑地图"
                    onClick={() => navigate(`/worlds/${id}/maps/${m.id}/editor`)}
                  >
                    <Pencil className="h-4 w-4" />
                  </button>
                  <button
                    className="shrink-0 text-zinc-600 opacity-0 group-hover:opacity-100 hover:text-red-400 cursor-pointer"
                    title="删除地图"
                    onClick={() => {
                      if (window.confirm(`确定删除地图「${m.name}」？其上的定位会消失，相关事件保留。`)) {
                        deleteMap.mutate(m.id);
                      }
                    }}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              ))}
              {maps.length === 0 && (
                <p className="p-2 text-sm text-zinc-600">还没有地图，点上方「创建」</p>
              )}
            </TabsContent>
            <TabsContent value="characters" className="mt-3 space-y-1">
              {characters.map((c) => {
                const mapName = maps.find((m) => m.id === c.placement?.mapId)?.name;
                const avatar = imageUrl(c.avatarId);
                return (
                  <div
                    key={c.id}
                    draggable
                    onDragStart={(e) => {
                      e.dataTransfer.setData(
                        'application/x-worldbuilder-character',
                        JSON.stringify({ id: c.id, name: c.name }),
                      );
                      e.dataTransfer.effectAllowed = 'move';
                    }}
                    className="group flex cursor-grab items-center gap-2 rounded px-2 py-1.5 text-sm hover:bg-zinc-800 active:cursor-grabbing"
                    title="拖到画布的地图上放置；点击定位到画布"
                    onClick={() =>
                      c.placement ? canvasRef.current?.focusCharacter(c.id) : navigate(`/worlds/${id}/characters/${c.id}`)
                    }
                  >
                    {avatar ? (
                      <img src={avatar} alt="" className="h-6 w-6 rounded-full object-cover" />
                    ) : (
                      <span className="flex h-6 w-6 items-center justify-center rounded-full bg-zinc-700 text-xs text-zinc-200">
                        {c.name.charAt(0)}
                      </span>
                    )}
                    <span className="truncate">{c.name}</span>
                    <span className="ml-auto truncate text-xs text-zinc-500">
                      {mapName ?? '未放置'}
                    </span>
                    <button
                      className="shrink-0 text-zinc-600 opacity-0 group-hover:opacity-100 hover:text-red-400 cursor-pointer"
                      title="删除人物"
                      onClick={(e) => {
                        e.stopPropagation();
                        if (window.confirm(`确定删除人物「${c.name}」？参与的事件也会移除该人物。`)) {
                          deleteCharacter.mutate(c.id);
                        }
                      }}
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                );
              })}
              {characters.length === 0 && (
                <p className="p-2 text-sm text-zinc-600">还没有人物，点上方「创建」</p>
              )}
            </TabsContent>
          </Tabs>
        </aside>

        {/* Canvas */}
        <main className="relative flex-1 bg-zinc-950">
          <WorldCanvas
            ref={canvasRef}
            board={board.data}
            onMoveMap={handleMoveMap}
            onResizeMap={handleResizeMap}
            onPlaceCharacter={handlePlaceCharacter}
            onDropError={showToast}
            onToast={showToast}
          />
        </main>

        {/* Right panel: event timeline + character relationship graph */}
        {timelineOpen && <RightDrawer worldId={id} maps={maps} characters={characters} />}
      </div>

      {/* Toast */}
      {toast && (
        <div className="fixed bottom-6 left-1/2 z-[110] flex -translate-x-1/2 items-center gap-3 rounded-lg border border-zinc-700 bg-zinc-900 px-4 py-2 text-sm shadow-xl">
          <span>{toast.message}</span>
          {toast.undo && (
            <button
              className="text-sky-400 hover:underline cursor-pointer"
              onClick={() => {
                toast.undo?.();
                setToast(null);
              }}
            >
              撤销
            </button>
          )}
        </div>
      )}
    </div>
  );
}
