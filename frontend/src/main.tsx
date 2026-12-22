import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import '@xyflow/react/dist/style.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ensureCsrf } from './api/client';
import { useMe } from './api/hooks';
import './index.css';
import { CharacterPage } from './pages/CharacterPage';
import { EventPage } from './pages/EventPage';
import { HomePage } from './pages/HomePage';
import { LoginPage } from './pages/LoginPage';
import { MapEditorPage } from './pages/MapEditorPage';
import { RegisterPage } from './pages/RegisterPage';
import { WorldPage } from './pages/WorldPage';

const queryClient = new QueryClient({
  defaultOptions: { queries: { staleTime: 5_000 } },
});

// The CSRF cookie must exist before the first login/register POST.
void ensureCsrf();

function RequireAuth({ children }: { children: React.ReactNode }) {
  const me = useMe();
  if (me.isLoading) {
    return (
      <div className="flex h-screen items-center justify-center text-zinc-500">加载中…</div>
    );
  }
  if (me.isError) {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route
            path="/"
            element={
              <RequireAuth>
                <HomePage />
              </RequireAuth>
            }
          />
          <Route
            path="/worlds/:worldId"
            element={
              <RequireAuth>
                <WorldPage />
              </RequireAuth>
            }
          />
          <Route
            path="/worlds/:worldId/characters/:characterId"
            element={
              <RequireAuth>
                <CharacterPage />
              </RequireAuth>
            }
          />
          <Route
            path="/worlds/:worldId/events/:eventId"
            element={
              <RequireAuth>
                <EventPage />
              </RequireAuth>
            }
          />
          <Route
            path="/worlds/:worldId/maps/:mapId/editor"
            element={
              <RequireAuth>
                <MapEditorPage />
              </RequireAuth>
            }
          />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  </StrictMode>,
);
