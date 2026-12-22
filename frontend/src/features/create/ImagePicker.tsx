import { useState } from 'react';
import { imageUrl, generateAiImage, uploadImage, useAiModels } from '../../api/hooks';
import { Button } from '../../components/ui/button';

interface ImagePickerProps {
  /** Current upload id (null = none). */
  value: number | null;
  onChange: (uploadId: number | null) => void;
  /** AI prompt hint, e.g. "描述你想生成的场景". */
  aiHint?: string;
}

/**
 * Image chooser: upload a file OR generate one via AI from a text description.
 * The last action wins; preview with a clear button.
 */
export function ImagePicker({ value, onChange, aiHint }: ImagePickerProps) {
  const [prompt, setPrompt] = useState('');
  const [model, setModel] = useState<string>('');
  const [error, setError] = useState<string | null>(null);
  const aiModels = useAiModels();
  const upload = uploadImage();
  const generate = generateAiImage();

  const src = imageUrl(value);
  const effectiveModel =
    model || aiModels.data?.defaultModel || aiModels.data?.models[0]?.id || '';

  function handleFile(file: File | undefined) {
    if (!file) return;
    setError(null);
    upload.mutate(file, {
      onSuccess: (dto) => onChange(dto.id),
      onError: (err) => setError(err instanceof Error ? err.message : '上传失败'),
    });
  }

  function handleGenerate() {
    if (!prompt.trim()) {
      setError('请先输入图片描述');
      return;
    }
    setError(null);
    generate.mutate(
      { prompt: prompt.trim(), model: effectiveModel },
      {
        onSuccess: (dto) => onChange(dto.id),
        onError: (err) => setError(err instanceof Error ? err.message : '生成失败'),
      },
    );
  }

  return (
    <div className="space-y-2 rounded-md border border-zinc-800 bg-zinc-950/60 p-3">
      {src ? (
        <div className="flex items-start gap-3">
          <img src={src} alt="预览" className="h-24 w-24 rounded object-cover" />
          <Button type="button" variant="ghost" size="sm" onClick={() => onChange(null)}>
            清除图片
          </Button>
        </div>
      ) : (
        <div className="space-y-2">
          <label className="block">
            <span className="mb-1 block text-sm text-zinc-400">上传图片（JPG/PNG/WebP）</span>
            <input
              type="file"
              accept="image/jpeg,image/png,image/webp"
              className="block w-full text-sm text-zinc-400 file:mr-3 file:rounded file:border-0 file:bg-zinc-800 file:px-3 file:py-1.5 file:text-zinc-200"
              onChange={(e) => handleFile(e.target.files?.[0])}
            />
          </label>

          {aiModels.data?.enabled ? (
            <div className="space-y-1 border-t border-zinc-800 pt-2">
              <span className="block text-sm text-zinc-400">或用 AI 生成</span>
              <textarea
                placeholder={aiHint ?? '描述你想要的图片…'}
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                rows={2}
                className="w-full rounded border border-zinc-800 bg-zinc-900 px-2 py-1 text-sm text-zinc-100 placeholder:text-zinc-600 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-zinc-600"
              />
              <div className="flex items-center gap-2">
                {aiModels.data.models.length > 1 && (
                  <select
                    value={effectiveModel}
                    onChange={(e) => setModel(e.target.value)}
                    className="h-8 rounded border border-zinc-800 bg-zinc-900 px-2 text-xs text-zinc-300"
                  >
                    {aiModels.data.models.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.name}
                      </option>
                    ))}
                  </select>
                )}
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={generate.isPending}
                  onClick={handleGenerate}
                >
                  {generate.isPending ? '生成中…' : 'AI 生成'}
                </Button>
              </div>
            </div>
          ) : (
            <p className="border-t border-zinc-800 pt-2 text-xs text-zinc-600">
              AI 生成未启用：在 backend/.env 配置 AI_API_KEY 后可用
            </p>
          )}
        </div>
      )}
      {error && <p className="text-sm text-red-400">{error}</p>}
    </div>
  );
}
