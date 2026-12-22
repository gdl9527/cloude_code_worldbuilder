import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import type { UserDto } from '../api/types';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';

export function RegisterPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);

  const register = useMutation({
    mutationFn: () =>
      api<UserDto>('/api/auth/register', {
        method: 'POST',
        body: { email, displayName, password },
      }),
    onSuccess: () => navigate('/', { replace: true }),
    onError: (err) => setError(err instanceof Error ? err.message : '注册失败'),
  });

  return (
    <div className="flex h-screen items-center justify-center">
      <form
        className="w-80 space-y-4 rounded-lg border border-zinc-800 bg-zinc-900 p-6"
        onSubmit={(e) => {
          e.preventDefault();
          setError(null);
          register.mutate();
        }}
      >
        <h1 className="text-xl font-semibold">注册</h1>
        <Input
          type="email"
          placeholder="邮箱"
          value={email}
          autoComplete="email"
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <Input
          placeholder="昵称"
          value={displayName}
          onChange={(e) => setDisplayName(e.target.value)}
          required
        />
        <Input
          type="password"
          placeholder="密码（至少 8 位）"
          value={password}
          autoComplete="new-password"
          onChange={(e) => setPassword(e.target.value)}
          minLength={8}
          required
        />
        {error && <p className="text-sm text-red-400">{error}</p>}
        <Button className="w-full" disabled={register.isPending}>
          {register.isPending ? '注册中…' : '注册'}
        </Button>
        <p className="text-sm text-zinc-500">
          已有账号？{' '}
          <Link to="/login" className="text-zinc-300 underline">
            登录
          </Link>
        </p>
      </form>
    </div>
  );
}
