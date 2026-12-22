import { useMutation } from '@tanstack/react-query';
import { Dices } from 'lucide-react';
import { useState } from 'react';
import { api } from '../../api/client';
import type { EventDto } from '../../api/types';
import { Button } from '../../components/ui/button';
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogTitle,
  DialogTrigger,
} from '../../components/ui/dialog';
import { Input } from '../../components/ui/input';
import { TERRAIN_TAGS } from '../board/boardTerrain';
import { ImagePicker } from './ImagePicker';
import { TerrainPreview } from './TerrainPreview';

function randomSeed(): number {
  return Math.floor(Math.random() * 2 ** 31);
}

interface CreateMapDialogProps {
  worldId: number;
  /** Called with the new map id and style; custom maps jump straight into the editor. */
  onCreated: (mapId: number, mapStyle: 'terrain' | 'custom') => void;
}

/** Create map dialog: random terrain OR a custom hand-drawn sketch map. */
export function CreateMapDialog({ worldId, onCreated }: CreateMapDialogProps) {
  const [open, setOpen] = useState(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [mapStyle, setMapStyle] = useState<'terrain' | 'custom'>('terrain');
  const [terrainSeed, setTerrainSeed] = useState(randomSeed);
  const [terrainTags, setTerrainTags] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);

  const create = useMutation({
    mutationFn: () =>
      api<{ id: number; mapStyle: string }>(`/api/worlds/${worldId}/maps`, {
        method: 'POST',
        body: mapStyle === 'terrain'
          ? { name, description, mapStyle, terrainSeed, terrainTags }
          : { name, description, mapStyle },
      }),
    onSuccess: (result) => {
      setOpen(false);
      setName('');
      setDescription('');
      setMapStyle('terrain');
      setTerrainSeed(randomSeed());
      setTerrainTags([]);
      setError(null);
      onCreated(result.id, result.mapStyle as 'terrain' | 'custom');
    },
    onError: (err) => setError(err instanceof Error ? err.message : '创建失败'),
  });

  function toggleTag(tag: string) {
    setTerrainTags((prev) =>
      prev.includes(tag) ? prev.filter((t) => t !== tag) : [...prev, tag],
    );
  }

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger>
        <Button variant="ghost" className="w-full justify-start">
          新建地图
        </Button>
      </DialogTrigger>
      <DialogContent className="max-w-md">
        <DialogTitle>新建地图</DialogTitle>
        <DialogDescription className="mb-4">随机地形或自定义手绘，两种方式可选</DialogDescription>
        <form
          className="space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            create.mutate();
          }}
        >
          <div className="flex gap-1 rounded-md bg-zinc-950 p-1">
            <button
              type="button"
              className={`flex-1 rounded px-3 py-1.5 text-sm cursor-pointer ${
                mapStyle === 'terrain' ? 'bg-zinc-800 text-zinc-100' : 'text-zinc-400 hover:text-zinc-200'
              }`}
              onClick={() => setMapStyle('terrain')}
            >
              随机地形
            </button>
            <button
              type="button"
              className={`flex-1 rounded px-3 py-1.5 text-sm cursor-pointer ${
                mapStyle === 'custom' ? 'bg-zinc-800 text-zinc-100' : 'text-zinc-400 hover:text-zinc-200'
              }`}
              onClick={() => setMapStyle('custom')}
            >
              自定义绘制
            </button>
          </div>
          <Input
            placeholder="地图名称"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
          <Input
            placeholder="描述（可选）"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
          {mapStyle === 'terrain' ? (
            <>
              <div>
                <span className="mb-1 block text-sm text-zinc-400">地貌标签（可选，影响随机生成）</span>
                <div className="flex flex-wrap gap-1.5">
                  {TERRAIN_TAGS.map((tag) => {
                    const active = terrainTags.includes(tag);
                    return (
                      <button
                        type="button"
                        key={tag}
                        className={`rounded-full border px-3 py-1 text-xs cursor-pointer ${
                          active
                            ? 'border-emerald-500 bg-emerald-900/50 text-emerald-200'
                            : 'border-zinc-700 bg-zinc-900 text-zinc-400 hover:border-zinc-500'
                        }`}
                        onClick={() => toggleTag(tag)}
                      >
                        {tag}
                      </button>
                    );
                  })}
                </div>
              </div>
              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  onClick={() => setTerrainSeed(randomSeed())}
                  title="重新随机生成地貌"
                >
                  <Dices className="h-4 w-4" /> 随机生成
                </Button>
                <span className="text-xs text-zinc-500">种子 {terrainSeed}</span>
              </div>
              <TerrainPreview seed={terrainSeed} tags={terrainTags} width={320} height={213} />
            </>
          ) : (
            <p className="rounded border border-zinc-800 bg-zinc-950/60 p-3 text-sm text-zinc-400">
              创建后将进入编辑器：拖放地形图标、画笔涂绘、橡皮修改，保存后可交给 AI 渲染成拟真地图。
            </p>
          )}
          {error && <p className="text-sm text-red-400">{error}</p>}
          <div className="flex justify-end gap-2">
            <DialogClose>
              <Button type="button" variant="ghost">
                取消
              </Button>
            </DialogClose>
            <Button type="submit" disabled={create.isPending}>
              {create.isPending ? '创建中…' : mapStyle === 'custom' ? '创建并开始绘制' : '创建'}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}

interface CreateCharacterDialogProps {
  worldId: number;
  onCreated: () => void;
}

/** Create character dialog: upload an avatar or generate one with AI. */
export function CreateCharacterDialog({ worldId, onCreated }: CreateCharacterDialogProps) {
  const [open, setOpen] = useState(false);
  const [name, setName] = useState('');
  const [summary, setSummary] = useState('');
  const [avatarId, setAvatarId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const create = useMutation({
    mutationFn: () =>
      api(`/api/worlds/${worldId}/characters`, { method: 'POST', body: { name, summary, avatarId } }),
    onSuccess: () => {
      setOpen(false);
      setName('');
      setSummary('');
      setAvatarId(null);
      setError(null);
      onCreated();
    },
    onError: (err) => setError(err instanceof Error ? err.message : '创建失败'),
  });

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger>
        <Button variant="ghost" className="w-full justify-start">
          新建人物
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>新建人物</DialogTitle>
        <DialogDescription className="mb-4">创建后从左侧列表拖到地图上放置</DialogDescription>
        <form
          className="space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            create.mutate();
          }}
        >
          <Input
            placeholder="人物姓名"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
          <Input
            placeholder="一句话摘要（悬停卡片显示，可选）"
            value={summary}
            onChange={(e) => setSummary(e.target.value)}
          />
          <ImagePicker
            value={avatarId}
            onChange={setAvatarId}
            aiHint="描述人物肖像，例如：银发紫瞳的年轻剑士，半身像，动漫风格"
          />
          {error && <p className="text-sm text-red-400">{error}</p>}
          <div className="flex justify-end gap-2">
            <DialogClose>
              <Button type="button" variant="ghost">
                取消
              </Button>
            </DialogClose>
            <Button type="submit" disabled={create.isPending}>
              {create.isPending ? '创建中…' : '创建'}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}

interface CreateEventDialogProps {
  worldId: number;
  maps: { id: number; name: string }[];
  characters: { id: number; name: string }[];
  onCreated: () => void;
}

/** Create event dialog with optional participants, map, and cover image. */
export function CreateEventDialog({ worldId, maps, characters, onCreated }: CreateEventDialogProps) {
  const [open, setOpen] = useState(false);
  const [title, setTitle] = useState('');
  const [timeLabel, setTimeLabel] = useState('');
  const [timeOrder, setTimeOrder] = useState('');
  const [mapId, setMapId] = useState('');
  const [locationText, setLocationText] = useState('');
  const [coverId, setCoverId] = useState<number | null>(null);
  const [participants, setParticipants] = useState<number[]>([]);
  const [error, setError] = useState<string | null>(null);

  const create = useMutation({
    mutationFn: () =>
      api<EventDto>(`/api/worlds/${worldId}/events`, {
        method: 'POST',
        body: {
          title,
          timeLabel,
          timeOrder,
          mapId: mapId ? Number(mapId) : null,
          locationText,
          coverId,
          participants: participants.map((characterId) => ({ characterId })),
        },
      }),
    onSuccess: () => {
      setOpen(false);
      setTitle('');
      setTimeLabel('');
      setTimeOrder('');
      setMapId('');
      setLocationText('');
      setCoverId(null);
      setParticipants([]);
      setError(null);
      onCreated();
    },
    onError: (err) => setError(err instanceof Error ? err.message : '创建失败'),
  });

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next && !timeOrder) {
          // Prefill the next available sort value when the dialog opens.
          api<{ timeOrder: string }>(`/api/worlds/${worldId}/events/next-time-order`)
            .then((dto) => setTimeOrder(dto.timeOrder))
            .catch(() => setTimeOrder('1'));
        }
      }}
    >
      <DialogTrigger>
        <Button variant="ghost" className="w-full justify-start">
          新建事件
        </Button>
      </DialogTrigger>
      <DialogContent className="max-w-lg">
        <DialogTitle>新建事件</DialogTitle>
        <DialogDescription className="mb-4">事件会按时间排序出现在时间线中</DialogDescription>
        <form
          className="space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            create.mutate();
          }}
        >
          <Input
            placeholder="事件标题"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
          />
          <div className="flex gap-2">
            <Input
              placeholder="时间文本（如：第三纪元 102 年春）"
              value={timeLabel}
              onChange={(e) => setTimeLabel(e.target.value)}
              required
            />
            <Input
              placeholder="排序值"
              value={timeOrder}
              onChange={(e) => setTimeOrder(e.target.value)}
              className="w-28"
              title="数字仅用于排序，不会显示"
              required
            />
          </div>
          <div className="flex gap-2">
            <select
              value={mapId}
              onChange={(e) => setMapId(e.target.value)}
              className="h-9 flex-1 rounded-md border border-zinc-800 bg-zinc-900 px-3 text-sm text-zinc-100"
            >
              <option value="">发生地点（地图，可选）</option>
              {maps.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.name}
                </option>
              ))}
            </select>
            <Input
              placeholder="地点文字（可选）"
              value={locationText}
              onChange={(e) => setLocationText(e.target.value)}
            />
          </div>
          {characters.length > 0 && (
            <div>
              <span className="mb-1 block text-sm text-zinc-400">参与人物</span>
              <div className="flex max-h-28 flex-wrap gap-1.5 overflow-y-auto">
                {characters.map((c) => {
                  const checked = participants.includes(c.id);
                  return (
                    <button
                      type="button"
                      key={c.id}
                      className={`rounded-full border px-3 py-1 text-xs cursor-pointer ${
                        checked
                          ? 'border-sky-500 bg-sky-900/50 text-sky-200'
                          : 'border-zinc-700 bg-zinc-900 text-zinc-400 hover:border-zinc-500'
                      }`}
                      onClick={() =>
                        setParticipants((prev) =>
                          checked ? prev.filter((id) => id !== c.id) : [...prev, c.id],
                        )
                      }
                    >
                      {c.name}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
          <ImagePicker
            value={coverId}
            onChange={setCoverId}
            aiHint="描述事件场景，例如：两军对峙的战场，夕阳，史诗风格"
          />
          {error && <p className="text-sm text-red-400">{error}</p>}
          <div className="flex justify-end gap-2">
            <DialogClose>
              <Button type="button" variant="ghost">
                取消
              </Button>
            </DialogClose>
            <Button type="submit" disabled={create.isPending}>
              {create.isPending ? '创建中…' : '创建'}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
