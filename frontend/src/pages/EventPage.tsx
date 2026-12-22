import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Save, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { z } from 'zod';
import { api } from '../api/client';
import { imageUrl, useBoard, useEvent } from '../api/hooks';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';
import { ImagePicker } from '../features/create/ImagePicker';
import { MarkdownView } from '../features/editor/MarkdownView';

const schema = z.object({
  title: z.string().trim().min(1, '标题不能为空').max(200, '标题过长'),
  timeLabel: z.string().trim().min(1, '时间文本不能为空').max(200),
  timeOrder: z.string().trim().min(1, '排序值不能为空').regex(/^-?\d+(\.\d+)?$/, '排序值必须是数字'),
  mapId: z.string(),
  locationText: z.string().max(500, '地点文字过长'),
  detailsMd: z.string(),
});

type FormValues = z.infer<typeof schema>;

interface ParticipantEdit {
  characterId: number;
  roleNote: string;
}

export function EventPage() {
  const { worldId, eventId } = useParams();
  const worldIdNum = Number(worldId);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const event = useEvent(Number(eventId));
  const board = useBoard(worldIdNum);
  const [coverId, setCoverId] = useState<number | null>(null);
  const [participants, setParticipants] = useState<ParticipantEdit[]>([]);
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (event.data) {
      reset({
        title: event.data.title,
        timeLabel: event.data.timeLabel,
        timeOrder: event.data.timeOrder,
        mapId: event.data.mapId != null ? String(event.data.mapId) : '',
        locationText: event.data.locationText ?? '',
        detailsMd: event.data.detailsMd ?? '',
      });
      setCoverId(event.data.coverId);
      setParticipants(
        event.data.participants.map((p) => ({
          characterId: p.characterId,
          roleNote: p.roleNote ?? '',
        })),
      );
    }
  }, [event.data, reset]);

  const save = useMutation({
    mutationFn: (values: FormValues) => {
      const original = event.data!;
      const body: Record<string, unknown> = {
        title: values.title,
        timeLabel: values.timeLabel,
        timeOrder: values.timeOrder,
        locationText: values.locationText,
        detailsMd: values.detailsMd,
        participants: participants.map((p) => ({ characterId: p.characterId, roleNote: p.roleNote })),
      };
      const newMapId = values.mapId ? Number(values.mapId) : null;
      if (newMapId !== (original.mapId ?? null)) {
        body.mapId = newMapId ?? null;
        body.clearMap = newMapId == null;
      }
      if (coverId === null && original.coverId != null) {
        body.clearCover = true;
      } else if (coverId !== (original.coverId ?? null)) {
        body.coverId = coverId;
      }
      return api(`/api/events/${eventId}`, { method: 'PATCH', body });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['event', Number(eventId)] });
      queryClient.invalidateQueries({ queryKey: ['timeline', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
    onError: (err) => setError(err instanceof Error ? err.message : '保存失败'),
  });

  const remove = useMutation({
    mutationFn: () => api(`/api/events/${eventId}`, { method: 'DELETE' }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['timeline', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
  });

  if (event.isLoading) {
    return <div className="flex h-screen items-center justify-center text-zinc-500">加载中…</div>;
  }
  if (event.isError || !event.data) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-3 text-zinc-500">
        <p>事件不存在或无法访问</p>
        <Link to={`/worlds/${worldIdNum}`} className="text-sky-400 hover:underline">
          返回世界
        </Link>
      </div>
    );
  }

  const maps = board.data?.maps ?? [];
  const characters = board.data?.characters ?? [];
  const detailsMd = watch('detailsMd') ?? '';
  const toggleParticipant = (characterId: number) => {
    setParticipants((prev) =>
      prev.some((p) => p.characterId === characterId)
        ? prev.filter((p) => p.characterId !== characterId)
        : [...prev, { characterId, roleNote: '' }],
    );
  };

  return (
    <div className="mx-auto max-w-4xl px-6 py-8">
      <div className="mb-6 flex items-center justify-between">
        <Link
          to={`/worlds/${worldIdNum}`}
          className="inline-flex items-center gap-1 text-sm text-zinc-400 hover:text-zinc-200"
        >
          <ArrowLeft className="h-4 w-4" /> 返回世界
        </Link>
        <Button
          variant="destructive"
          size="sm"
          disabled={remove.isPending}
          onClick={() => {
            if (window.confirm(`确定删除事件「${event.data!.title}」？`)) {
              remove.mutate();
            }
          }}
        >
          <Trash2 className="h-4 w-4" /> 删除
        </Button>
      </div>

      <form
        onSubmit={handleSubmit((values) => {
          setError(null);
          save.mutate(values);
        })}
        className="space-y-5"
      >
        <div className="flex items-start gap-5">
          <ImagePicker
            value={coverId}
            onChange={setCoverId}
            aiHint="描述事件场景，例如：两军对峙的战场，夕阳，史诗风格"
          />
          <div className="flex-1 space-y-3">
            <div>
              <Input placeholder="事件标题" {...register('title')} className="text-lg font-semibold" />
              {errors.title && <p className="mt-1 text-xs text-red-400">{errors.title.message}</p>}
            </div>
            <div className="flex gap-2">
              <Input placeholder="时间文本（如：第三纪元 102 年春）" {...register('timeLabel')} />
              <Input
                placeholder="排序值"
                {...register('timeOrder')}
                className="w-28"
                title="数字仅用于排序，不会显示"
              />
            </div>
            {(errors.timeLabel || errors.timeOrder) && (
              <p className="text-xs text-red-400">
                {errors.timeLabel?.message ?? errors.timeOrder?.message}
              </p>
            )}
            <div className="flex gap-2">
              <select
                {...register('mapId')}
                className="h-9 flex-1 rounded-md border border-zinc-800 bg-zinc-900 px-3 text-sm text-zinc-100"
              >
                <option value="">发生地点（地图，可选）</option>
                {maps.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.name}
                  </option>
                ))}
              </select>
              <Input placeholder="地点文字（可选）" {...register('locationText')} />
            </div>
          </div>
        </div>

        <div>
          <span className="mb-1 block text-sm text-zinc-400">参与人物（可为空，如纯自然事件）</span>
          <div className="flex flex-wrap gap-1.5">
            {characters.map((c) => {
              const selected = participants.some((p) => p.characterId === c.id);
              return (
                <button
                  type="button"
                  key={c.id}
                  className={`flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs cursor-pointer ${
                    selected
                      ? 'border-sky-500 bg-sky-900/50 text-sky-200'
                      : 'border-zinc-700 bg-zinc-900 text-zinc-400 hover:border-zinc-500'
                  }`}
                  onClick={() => toggleParticipant(c.id)}
                >
                  {imageUrl(c.avatarId) ? (
                    <img src={imageUrl(c.avatarId)!} alt="" className="h-4 w-4 rounded-full object-cover" />
                  ) : (
                    <span className="flex h-4 w-4 items-center justify-center rounded-full bg-zinc-700 text-[10px]">
                      {c.name.charAt(0)}
                    </span>
                  )}
                  {c.name}
                </button>
              );
            })}
          </div>
          {participants.length > 0 && (
            <div className="mt-2 space-y-1">
              {participants.map((p) => (
                <div key={p.characterId} className="flex items-center gap-2">
                  <span className="w-28 truncate text-sm text-zinc-300">
                    {characters.find((c) => c.id === p.characterId)?.name}
                  </span>
                  <Input
                    className="h-8 flex-1"
                    placeholder="角色备注（可选，如：主角 / 见证人）"
                    value={p.roleNote}
                    onChange={(e) =>
                      setParticipants((prev) =>
                        prev.map((x) =>
                          x.characterId === p.characterId ? { ...x, roleNote: e.target.value } : x,
                        ),
                      )
                    }
                  />
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="mb-1 block text-sm text-zinc-400">事件详情（支持 Markdown）</label>
            <textarea
              {...register('detailsMd')}
              rows={12}
              className="w-full rounded-md border border-zinc-800 bg-zinc-900 px-3 py-2 font-mono text-sm text-zinc-100 placeholder:text-zinc-600 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-zinc-600"
              placeholder={'## 经过\n\n……'}
            />
          </div>
          <div>
            <span className="mb-1 block text-sm text-zinc-400">预览</span>
            <div className="min-h-[12rem] rounded-md border border-zinc-800 bg-zinc-950 p-3">
              {detailsMd ? (
                <MarkdownView>{detailsMd}</MarkdownView>
              ) : (
                <p className="text-sm text-zinc-600">编辑内容后此处显示预览</p>
              )}
            </div>
          </div>
        </div>

        {error && <p className="text-sm text-red-400">{error}</p>}
        <div className="flex justify-end">
          <Button type="submit" disabled={save.isPending}>
            <Save className="h-4 w-4" />
            {save.isPending ? '保存中…' : '保存'}
          </Button>
        </div>
      </form>
    </div>
  );
}
