import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from './client';
import type {
  AiModelsDto,
  BoardDto,
  CharacterDetailDto,
  EventDto,
  MapDto,
  SearchResultDto,
  TimelineEventDto,
  UploadDto,
  UserDto,
  WorldDto,
} from './types';

export function useMe() {
  return useQuery({
    queryKey: ['me'],
    queryFn: () => api<UserDto>('/api/auth/me'),
    retry: false,
    staleTime: 60_000,
  });
}

export function useWorlds() {
  return useQuery({ queryKey: ['worlds'], queryFn: () => api<WorldDto[]>('/api/worlds') });
}

export function useBoard(worldId: number) {
  return useQuery({
    queryKey: ['board', worldId],
    queryFn: () => api<BoardDto>(`/api/worlds/${worldId}/board`),
  });
}

export function useCharacter(characterId: number) {
  return useQuery({
    queryKey: ['character', characterId],
    queryFn: () => api<CharacterDetailDto>(`/api/characters/${characterId}`),
    enabled: Number.isFinite(characterId),
  });
}

export function useEvent(eventId: number) {
  return useQuery({
    queryKey: ['event', eventId],
    queryFn: () => api<EventDto>(`/api/events/${eventId}`),
    enabled: Number.isFinite(eventId),
  });
}

export function useTimeline(
  worldId: number,
  filters: { characterId?: number; mapId?: number },
) {
  const params = new URLSearchParams();
  if (filters.characterId) params.set('characterId', String(filters.characterId));
  if (filters.mapId) params.set('mapId', String(filters.mapId));
  return useQuery({
    queryKey: ['timeline', worldId, filters.characterId, filters.mapId],
    queryFn: () => api<TimelineEventDto[]>(`/api/worlds/${worldId}/timeline?${params}`),
    enabled: Number.isFinite(worldId),
  });
}

export function useSearch(worldId: number, q: string) {
  return useQuery({
    queryKey: ['search', worldId, q],
    queryFn: () => api<SearchResultDto>(`/api/worlds/${worldId}/search?q=${encodeURIComponent(q)}`),
    enabled: q.trim().length > 0,
  });
}

export function useBoardMutation(worldId: number) {
  const queryClient = useQueryClient();
  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['board', worldId] });

  const createWorldMutation = useMutation({
    mutationFn: (body: { name: string; description?: string }) =>
      api<WorldDto>('/api/worlds', { method: 'POST', body }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['worlds'] }),
  });

  const createMap = useMutation({
    mutationFn: (body: Record<string, unknown>) =>
      api<MapDto>(`/api/worlds/${worldId}/maps`, { method: 'POST', body }),
    onSuccess: invalidate,
  });

  const createCharacter = useMutation({
    mutationFn: (body: Record<string, unknown>) =>
      api<CharacterDetailDto>(`/api/worlds/${worldId}/characters`, { method: 'POST', body }),
    onSuccess: invalidate,
  });

  const placeCharacter = useMutation({
    mutationFn: ({
      characterId,
      body,
    }: {
      characterId: number;
      body: { mapId: number; x: number; y: number };
    }) => api(`/api/worlds/${worldId}/characters/${characterId}/placement`, { method: 'PUT', body }),
    onSuccess: invalidate,
  });

  const moveMap = useMutation({
    mutationFn: ({ mapId, body }: { mapId: number; body: { boardX: number; boardY: number } }) =>
      api(`/api/maps/${mapId}`, { method: 'PATCH', body }),
    onSuccess: invalidate,
  });

  return { createWorldMutation, createMap, createCharacter, placeCharacter, moveMap, invalidate };
}

export function uploadImage() {
  return useMutation({
    mutationFn: async (file: File) => {
      const formData = new FormData();
      formData.append('file', file);
      return api<UploadDto>('/api/uploads', { method: 'POST', formData });
    },
  });
}

export function useAiModels() {
  return useQuery({
    queryKey: ['ai-models'],
    queryFn: () => api<AiModelsDto>('/api/ai/models'),
    staleTime: 300_000,
  });
}

export function generateAiImage() {
  return useMutation({
    mutationFn: (body: { prompt: string; model?: string }) =>
      api<UploadDto>('/api/ai/images', { method: 'POST', body }),
  });
}

export function imageUrl(uploadId: number | null | undefined): string | null {
  return uploadId ? `/api/uploads/${uploadId}` : null;
}
