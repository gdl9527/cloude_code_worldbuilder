import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Save, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { z } from 'zod';
import { api } from '../api/client';
import { useBoard, useCharacter } from '../api/hooks';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';
import { ImagePicker } from '../features/create/ImagePicker';
import { gridCoordinateOf } from '../features/editor/sketchLogic';
import { MarkdownView } from '../features/editor/MarkdownView';

const schema = z.object({
  name: z.string().trim().min(1, '姓名不能为空').max(200, '姓名过长'),
  summary: z.string().max(1000, '摘要过长'),
  detailsMd: z.string(),
});

type FormValues = z.infer<typeof schema>;

export function CharacterPage() {
  const { worldId, characterId } = useParams();
  const worldIdNum = Number(worldId);
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const character = useCharacter(Number(characterId));
  const board = useBoard(worldIdNum);
  const [avatarId, setAvatarId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (character.data) {
      reset({
        name: character.data.name,
        summary: character.data.summary ?? '',
        detailsMd: character.data.detailsMd ?? '',
      });
      setAvatarId(character.data.avatarId);
    }
  }, [character.data, reset]);

  const save = useMutation({
    mutationFn: (values: FormValues) => {
      const originalAvatar = character.data?.avatarId ?? null;
      const body: Record<string, unknown> = {
        name: values.name,
        summary: values.summary,
        detailsMd: values.detailsMd,
      };
      if (avatarId === null && originalAvatar != null) {
        body.clearAvatar = true;
      } else if (avatarId !== originalAvatar) {
        body.avatarId = avatarId;
      }
      return api(`/api/characters/${characterId}`, { method: 'PATCH', body });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['character', Number(characterId)] });
      queryClient.invalidateQueries({ queryKey: ['board', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
    onError: (err) => setError(err instanceof Error ? err.message : '保存失败'),
  });

  const remove = useMutation({
    mutationFn: () => api(`/api/characters/${characterId}`, { method: 'DELETE' }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['board', worldIdNum] });
      navigate(`/worlds/${worldIdNum}`);
    },
  });

  if (character.isLoading) {
    return <div className="flex h-screen items-center justify-center text-zinc-500">加载中…</div>;
  }
  if (character.isError || !character.data) {
    return (
      <div className="flex h-screen flex-col items-center justify-center gap-3 text-zinc-500">
        <p>人物不存在或无法访问</p>
        <Link to={`/worlds/${worldIdNum}`} className="text-sky-400 hover:underline">
          返回世界
        </Link>
      </div>
    );
  }

  const placement = character.data.placement;
  const placementMap = placement
    ? board.data?.maps.find((m) => m.id === placement.mapId)
    : null;
  const mapName = placementMap?.name ?? null;
  const coord = placement && placementMap
    ? gridCoordinateOf(
        placement.x * placementMap.boardWidth,
        placement.y * placementMap.boardWidth * (2 / 3),
      )
    : null;
  const detailsMd = watch('detailsMd') ?? '';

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
            if (window.confirm(`确定删除人物「${character.data!.name}」？参与的事件也会移除该人物。`)) {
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
          <ImagePicker value={avatarId} onChange={setAvatarId} aiHint="描述人物肖像，例如：银发紫瞳的年轻剑士，半身像，动漫风格" />
          <div className="flex-1 space-y-3">
            <div>
              <Input placeholder="人物姓名" {...register('name')} className="text-lg font-semibold" />
              {errors.name && <p className="mt-1 text-xs text-red-400">{errors.name.message}</p>}
            </div>
            <div>
              <Input placeholder="一句话摘要（悬停卡片显示）" {...register('summary')} />
              {errors.summary && <p className="mt-1 text-xs text-red-400">{errors.summary.message}</p>}
            </div>
            <p className="text-sm text-zinc-400">
              {mapName ? `当前位于「${mapName}」${coord ? ` · 坐标 ${coord}` : ''}` : '尚未放置到地图'}
            </p>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="mb-1 block text-sm text-zinc-400">人物详情（支持 Markdown）</label>
            <textarea
              {...register('detailsMd')}
              rows={14}
              className="w-full rounded-md border border-zinc-800 bg-zinc-900 px-3 py-2 font-mono text-sm text-zinc-100 placeholder:text-zinc-600 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-zinc-600"
              placeholder={'# 艾伦\n\n一位来自北境的年轻剑士……'}
            />
          </div>
          <div>
            <span className="mb-1 block text-sm text-zinc-400">预览</span>
            <div className="min-h-[14rem] rounded-md border border-zinc-800 bg-zinc-950 p-3">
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
