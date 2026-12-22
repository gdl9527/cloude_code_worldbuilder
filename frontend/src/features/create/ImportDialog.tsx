import { useMutation } from '@tanstack/react-query';
import { FileUp, Sparkles } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../../api/client';
import { clearAiSettings, saveAiSettings, useAiSettings } from '../../api/hooks';
import { encryptKeyForTransport } from '../../api/keyTransport';
import type { ImportResultDto } from '../../api/types';
import { Button } from '../../components/ui/button';
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogTitle,
  DialogTrigger,
} from '../../components/ui/dialog';

/**
 * Import dialog: a setting document (.txt/.md/.docx) plus optional images are
 * sent to the AI, which generates a complete world with maps/characters/events.
 */
export function ImportDialog() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [file, setFile] = useState<File | null>(null);
  const [images, setImages] = useState<File[]>([]);
  const [apiKey, setApiKey] = useState('');
  const [saveKey, setSaveKey] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const aiSettings = useAiSettings();
  const saveSettings = saveAiSettings();
  const clearSettings = clearAiSettings();

  const importMutation = useMutation({
    mutationFn: async () => {
      if (!file) throw new Error('请选择设定文档');
      const encryptedKey = apiKey.trim()
        ? await encryptKeyForTransport(apiKey.trim())
        : undefined;
      const formData = new FormData();
      formData.append('file', file);
      images.forEach((image) => formData.append('images', image));
      if (encryptedKey) formData.append('encryptedKey', encryptedKey);
      return api<ImportResultDto>('/api/import', { method: 'POST', formData });
    },
    onSuccess: (result) => {
      if (apiKey.trim() && saveKey) {
        void encryptKeyForTransport(apiKey.trim())
          .then((enc) => saveSettings.mutate(enc))
          .catch(() => undefined);
      }
      setOpen(false);
      setFile(null);
      setImages([]);
      setApiKey('');
      setError(null);
      navigate(`/worlds/${result.worldId}`);
    },
    onError: (err) => setError(err instanceof Error ? err.message : '导入失败'),
  });

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger>
        <Button variant="outline" size="sm">
          <FileUp className="h-4 w-4" /> 导入设定
        </Button>
      </DialogTrigger>
      <DialogContent className="max-w-md">
        <DialogTitle>导入设定文档</DialogTitle>
        <DialogDescription className="mb-4">
          上传设定文档与图片，AI 将自动生成世界、地图、人物和事件（需要 AI Key）
        </DialogDescription>
        <div className="space-y-3">
          <label className="block">
            <span className="mb-1 block text-sm text-zinc-400">设定文档（txt / md / docx）</span>
            <input
              type="file"
              accept=".txt,.md,.docx"
              className="block w-full text-sm text-zinc-400 file:mr-3 file:rounded file:border-0 file:bg-zinc-800 file:px-3 file:py-1.5 file:text-zinc-200"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
            />
          </label>
          <label className="block">
            <span className="mb-1 block text-sm text-zinc-400">参考图片（可选，最多 10 张）</span>
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              multiple
              className="block w-full text-sm text-zinc-400 file:mr-3 file:rounded file:border-0 file:bg-zinc-800 file:px-3 file:py-1.5 file:text-zinc-200"
              onChange={(e) => setImages(Array.from(e.target.files ?? []))}
            />
          </label>
          <div className="flex items-center gap-2">
            <input
              type="password"
              placeholder={aiSettings.data?.hasSavedKey ? '已保存密钥（留空则使用）' : 'API Key（传输加密）'}
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
              autoComplete="off"
              className="h-8 flex-1 rounded border border-zinc-800 bg-zinc-900 px-2 text-xs text-zinc-100 placeholder:text-zinc-600 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-zinc-600"
            />
            <label className="flex shrink-0 items-center gap-1 text-xs text-zinc-400 cursor-pointer">
              <input
                type="checkbox"
                checked={saveKey}
                onChange={(e) => setSaveKey(e.target.checked)}
                className="accent-sky-500"
              />
              保存
            </label>
          </div>
          {aiSettings.data?.hasSavedKey && (
            <div className="flex items-center justify-between">
              <span className="text-xs text-zinc-600">已为该账号保存密钥</span>
              <button
                type="button"
                className="text-xs text-zinc-500 hover:text-red-400 cursor-pointer"
                onClick={() => clearSettings.mutate()}
              >
                清除已保存
              </button>
            </div>
          )}
          {error && <p className="text-sm text-red-400">{error}</p>}
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs text-zinc-600">解析与生成可能需要 30–60 秒</p>
            <div className="flex gap-2">
              <DialogClose>
                <Button type="button" variant="ghost" size="sm">
                  取消
                </Button>
              </DialogClose>
              <Button
                size="sm"
                disabled={importMutation.isPending || !file}
                onClick={() => {
                  setError(null);
                  importMutation.mutate();
                }}
              >
                <Sparkles className="h-4 w-4" />
                {importMutation.isPending ? '生成中…' : 'AI 生成世界'}
              </Button>
            </div>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  );
}
