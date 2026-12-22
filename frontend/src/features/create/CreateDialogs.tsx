import { useMutation } from '@tanstack/react-query';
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
import { ImagePicker } from './ImagePicker';

interface CreateMapDialogProps {
  worldId: number;
  onCreated: () => void;
}

/** Create map dialog: upload a map image or generate one with AI. */
export function CreateMapDialog({ worldId, onCreated }: CreateMapDialogProps) {
  const [open, setOpen] = useState(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [imageId, setImageId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const create = useMutation({
    mutationFn: () =>
      api(`/api/worlds/${worldId}/maps`, { method: 'POST', body: { name, description, imageId } }),
    onSuccess: () => {
      setOpen(false);
      setName('');
      setDescription('');
      setImageId(null);
      setError(null);
      onCreated();
    },
    onError: (err) => setError(err instanceof Error ? err.message : '创建失败'),
  });

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger>
        <Button variant="ghost" className="w-full justify-start">
          新建地图
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>新建地图</DialogTitle>
        <DialogDescription className="mb-4">地图将作为板块出现在世界画布上</DialogDescription>
        <form
          className="space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            setError(null);
            create.mutate();
          }}
        >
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
          <ImagePicker
            value={imageId}
            onChange={setImageId}
            aiHint="描述地图场景，例如：雾气弥漫的针叶森林，俯视视角，奇幻风格"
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
