import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Plus, LogOut } from 'lucide-react';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import { useMe, useWorlds } from '../api/hooks';
import { Button } from '../components/ui/button';
import { ImportDialog } from '../features/create/ImportDialog';
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogTitle,
  DialogTrigger,
} from '../components/ui/dialog';
import { Input } from '../components/ui/input';

export function HomePage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const me = useMe();
  const worlds = useWorlds();
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [createOpen, setCreateOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const createWorld = useMutation({
    mutationFn: () => api('/api/worlds', { method: 'POST', body: { name, description } }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['worlds'] });
      setName('');
      setDescription('');
      setCreateOpen(false);
      setError(null);
    },
    onError: (err) => setError(err instanceof Error ? err.message : '创建失败'),
  });

  const deleteWorld = useMutation({
    mutationFn: (worldId: number) => api(`/api/worlds/${worldId}`, { method: 'DELETE' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['worlds'] }),
  });

  const logout = useMutation({
    mutationFn: () => api('/api/auth/logout', { method: 'POST' }),
    onSuccess: () => navigate('/login', { replace: true }),
  });

  return (
    <div className="mx-auto max-w-4xl px-6 py-10">
      <header className="mb-8 flex items-center justify-between">
        <h1 className="text-2xl font-semibold">我的世界</h1>
        <div className="flex items-center gap-3">
          <span className="text-sm text-zinc-400">{me.data?.displayName}</span>
          <ImportDialog />
          <Button variant="ghost" size="sm" onClick={() => logout.mutate()}>
            <LogOut className="h-4 w-4" /> 退出
          </Button>
        </div>
      </header>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {worlds.data?.map((world) => (
          <div
            key={world.id}
            className="group rounded-lg border border-zinc-800 bg-zinc-900 p-4 hover:border-zinc-700"
          >
            <Link to={`/worlds/${world.id}`} className="block">
              <h2 className="mb-1 text-lg font-medium text-zinc-100 group-hover:underline">
                {world.name}
              </h2>
              <p className="mb-3 line-clamp-2 text-sm text-zinc-500">{world.description || '暂无描述'}</p>
            </Link>
            <button
              className="text-xs text-zinc-600 hover:text-red-400 cursor-pointer"
              onClick={() => {
                if (window.confirm(`确定删除世界「${world.name}」？其下所有地图、人物、事件都会被删除。`)) {
                  deleteWorld.mutate(world.id);
                }
              }}
            >
              删除
            </button>
          </div>
        ))}
      </div>

      {worlds.data?.length === 0 && (
        <p className="mt-10 text-center text-zinc-500">还没有世界，点击右下角「新建世界」开始创作。</p>
      )}

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogTrigger>
          <Button className="fixed right-8 bottom-8 rounded-full px-5 py-6 shadow-lg">
            <Plus className="h-5 w-5" /> 新建世界
          </Button>
        </DialogTrigger>
        <DialogContent>
          <DialogTitle>新建世界</DialogTitle>
          <DialogDescription className="mb-4">创建一个新的设定世界</DialogDescription>
          <form
            className="space-y-3"
            onSubmit={(e) => {
              e.preventDefault();
              setError(null);
              createWorld.mutate();
            }}
          >
            <Input
              placeholder="世界名称"
              value={name}
              onChange={(e) => setName(e.target.value)}
              required
            />
            <Input
              placeholder="描述（可选）"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
            {error && <p className="text-sm text-red-400">{error}</p>}
            <div className="flex justify-end gap-2">
              <DialogClose>
                <Button type="button" variant="ghost">
                  取消
                </Button>
              </DialogClose>
              <Button type="submit" disabled={createWorld.isPending}>
                {createWorld.isPending ? '创建中…' : '创建'}
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
