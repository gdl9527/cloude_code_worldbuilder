import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/client';
import type { UserDto } from '../api/types';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';

export function LoginPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);

  const login = useMutation({
    mutationFn: () => api<UserDto>('/api/auth/login', { method: 'POST', body: { email, password } }),
    onSuccess: () => navigate('/', { replace: true }),
    onError: (err) => setError(err instanceof Error ? err.message : '登录失败'),
  });

  return (
    <div className="flex h-screen items-center justify-center">
      <form
        className="w-80 space-y-4 rounded-lg border border-zinc-800 bg-zinc-900 p-6"
        onSubmit={(e) => {
          e.preventDefault();
          setError(null);
          login.mutate();
        }}
      >
        <h1 className="text-xl font-semibold">登录</h1>
        <Input
          type="email"
          placeholder="邮箱"
          value={email}
          autoComplete="email"
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <Input
          type="password"
          placeholder="密码"
          value={password}
          autoComplete="current-password"
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        {error && <p className="text-sm text-red-400">{error}</p>}
        <Button className="w-full" disabled={login.isPending}>
          {login.isPending ? '登录中…' : '登录'}
        </Button>
        <p className="text-sm text-zinc-500">
          还没有账号？{' '}
          <Link to="/register" className="text-zinc-300 underline">
            注册
          </Link>
        </p>
      </form>
    </div>
  );
}
