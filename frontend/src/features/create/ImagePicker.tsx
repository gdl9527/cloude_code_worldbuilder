import { useState } from 'react';
import { encryptKeyForTransport } from '../../api/keyTransport';
import {
  clearAiSettings,
  generateAiImage,
  imageUrl,
  saveAiSettings,
  uploadImage,
  useAiModels,
  useAiSettings,
} from '../../api/hooks';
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
 * The API key travels RSA-OAEP encrypted; checking "保存" stores it AES-GCM
 * encrypted in the backend's local keystore file (per account).
 */
export function ImagePicker({ value, onChange, aiHint }: ImagePickerProps) {
  const [prompt, setPrompt] = useState('');
  const [model, setModel] = useState<string>('');
  const [apiKey, setApiKey] = useState('');
  const [saveKey, setSaveKey] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const aiModels = useAiModels();
  const aiSettings = useAiSettings();
  const saveSettings = saveAiSettings();
  const clearSettings = clearAiSettings();
  const upload = uploadImage();
  const generate = generateAiImage();

  const src = imageUrl(value);
  const effectiveModel =
    model || aiModels.data?.defaultModel || aiModels.data?.models[0]?.id || '';
  const hasSavedKey = Boolean(aiSettings.data?.hasSavedKey);

  function handleFile(file: File | undefined) {
    if (!file) return;
    setError(null);
    upload.mutate(file, {
      onSuccess: (dto) => onChange(dto.id),
      onError: (err) => setError(err instanceof Error ? err.message : '上传失败'),
    });
  }

  async function handleGenerate() {
    if (!prompt.trim()) {
      setError('请先输入图片描述');
      return;
    }
    const enteredKey = apiKey.trim();
    if (!enteredKey && !hasSavedKey && !aiModels.data?.enabled) {
      setError('请输入 API Key（或在 backend/.env 配置 AI_API_KEY）');
      return;
    }
    setError(null);
    try {
      const encryptedKey = enteredKey ? await encryptKeyForTransport(enteredKey) : undefined;
      generate.mutate(
        { prompt: prompt.trim(), model: effectiveModel, encryptedKey },
        {
          onSuccess: (dto) => {
            if (enteredKey && saveKey) {
              void encryptKeyForTransport(enteredKey)
                .then((enc) => saveSettings.mutate(enc))
                .catch(() => undefined);
            }
            onChange(dto.id);
          },
          onError: (err) => setError(err instanceof Error ? err.message : '生成失败'),
        },
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : '密钥加密失败');
    }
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
              {aiModels.data && aiModels.data.models.length > 1 && (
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
                onClick={() => void handleGenerate()}
              >
                {generate.isPending ? '生成中…' : 'AI 生成'}
              </Button>
            </div>
            <div className="flex items-center gap-2 pt-1">
              <input
                type="password"
                placeholder={hasSavedKey ? '已保存密钥（留空则使用）' : 'API Key（传输与保存均加密）'}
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
            <p className="text-[11px] text-zinc-600">
              Key 在浏览器内 RSA 加密后传输；勾选保存则 AES-GCM 加密存入服务器本地密钥文件
            </p>
            {hasSavedKey && (
              <div className="flex items-center justify-between pt-0.5">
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
          </div>
        </div>
      )}
      {error && <p className="text-sm text-red-400">{error}</p>}
    </div>
  );
}
