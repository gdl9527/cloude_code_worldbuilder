import { useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { imageUrl, useTimeline } from '../../api/hooks';
import type { TimelineEventDto } from '../../api/types';

interface TimelineDrawerProps {
  worldId: number;
  maps: { id: number; name: string }[];
  characters: { id: number; name: string; avatarId: number | null }[];
}

interface HoverState {
  event: TimelineEventDto;
  clientX: number;
  clientY: number;
}

/**
 * Right-side timeline panel. Filters (character/map) live in the URL so a
 * refresh keeps them: ?panel=timeline&characterId=&mapId=
 */
export function TimelineDrawer({ worldId, maps, characters }: TimelineDrawerProps) {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const characterId = searchParams.get('characterId') ?? '';
  const mapId = searchParams.get('mapId') ?? '';
  const timeline = useTimeline(worldId, {
    characterId: characterId ? Number(characterId) : undefined,
    mapId: mapId ? Number(mapId) : undefined,
  });
  const [hover, setHover] = useState<HoverState | null>(null);
  const hoverTimer = useRef<number | null>(null);

  function setFilter(key: 'characterId' | 'mapId', value: string) {
    const next = new URLSearchParams(searchParams);
    next.set('panel', 'timeline');
    if (value) {
      next.set(key, value);
    } else {
      next.delete(key);
    }
    setSearchParams(next, { replace: true });
  }

  function clearHoverSoon() {
    if (hoverTimer.current != null) window.clearTimeout(hoverTimer.current);
    hoverTimer.current = window.setTimeout(() => setHover(null), 150);
  }

  function keepHover() {
    if (hoverTimer.current != null) window.clearTimeout(hoverTimer.current);
  }

  return (
    <aside className="flex h-full w-80 shrink-0 flex-col border-l border-zinc-800 bg-zinc-950">
      <div className="border-b border-zinc-800 p-3">
        <h2 className="mb-2 text-sm font-semibold text-zinc-300">时间线</h2>
        <div className="flex gap-2">
          <select
            value={characterId}
            onChange={(e) => setFilter('characterId', e.target.value)}
            className="h-8 flex-1 rounded border border-zinc-800 bg-zinc-900 px-2 text-xs text-zinc-300"
          >
            <option value="">全部人物</option>
            {characters.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          <select
            value={mapId}
            onChange={(e) => setFilter('mapId', e.target.value)}
            className="h-8 flex-1 rounded border border-zinc-800 bg-zinc-900 px-2 text-xs text-zinc-300"
          >
            <option value="">全部地点</option>
            {maps.map((m) => (
              <option key={m.id} value={m.id}>
                {m.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto p-3">
        {timeline.isLoading && <p className="text-sm text-zinc-600">加载中…</p>}
        {timeline.data?.length === 0 && <p className="text-sm text-zinc-600">还没有事件</p>}
        <ol className="space-y-1 border-l border-zinc-800 pl-4">
          {timeline.data?.map((event) => (
            <li key={event.id} className="relative">
              <span className="absolute -left-[21px] top-2.5 h-2.5 w-2.5 rounded-full border border-zinc-600 bg-zinc-900" />
              <button
                className="w-full rounded px-2 py-1.5 text-left hover:bg-zinc-900 cursor-pointer"
                onMouseEnter={(e) => {
                  keepHover();
                  setHover({ event, clientX: e.clientX, clientY: e.clientY });
                }}
                onMouseLeave={clearHoverSoon}
                onClick={() => navigate(`/worlds/${worldId}/events/${event.id}`)}
              >
                <div className="text-xs text-zinc-500">
                  {event.timeLabel}
                  {event.mapName && ` · ${event.mapName}`}
                </div>
                <div className="truncate text-sm text-zinc-200">{event.title}</div>
                {event.participants.length > 0 && (
                  <div className="mt-1 flex -space-x-1.5">
                    {event.participants.slice(0, 5).map((p) => (
                      <span key={p.characterId} title={p.name}>
                        {imageUrl(p.avatarId) ? (
                          <img
                            src={imageUrl(p.avatarId)!}
                            alt={p.name}
                            className="h-5 w-5 rounded-full border border-zinc-900 object-cover"
                          />
                        ) : (
                          <span className="flex h-5 w-5 items-center justify-center rounded-full border border-zinc-900 bg-zinc-700 text-[10px] text-zinc-200">
                            {p.name.charAt(0)}
                          </span>
                        )}
                      </span>
                    ))}
                  </div>
                )}
              </button>
            </li>
          ))}
        </ol>
      </div>

      {hover &&
        createPortal(
          <div
            className="fixed z-[100] w-60 rounded-lg border border-zinc-700 bg-zinc-900 p-3 shadow-xl"
            style={{
              left: Math.min(hover.clientX - 260, window.innerWidth - 260),
              top: Math.min(hover.clientY + 8, window.innerHeight - 160),
            }}
            onMouseEnter={keepHover}
            onMouseLeave={() => setHover(null)}
          >
            <div className="text-xs text-zinc-500">
              {hover.event.timeLabel}
              {hover.event.mapName && ` · ${hover.event.mapName}`}
            </div>
            <div className="mt-0.5 text-sm font-semibold text-zinc-100">{hover.event.title}</div>
            {hover.event.locationText && (
              <div className="mt-0.5 text-xs text-zinc-400">{hover.event.locationText}</div>
            )}
            {hover.event.participants.length > 0 && (
              <div className="mt-1 text-xs text-zinc-400">
                参与：{hover.event.participants.map((p) => p.name).join('、')}
              </div>
            )}
            <button
              className="mt-2 text-xs text-sky-400 hover:underline cursor-pointer"
              onClick={() => navigate(`/worlds/${worldId}/events/${hover.event.id}`)}
            >
              查看事件 →
            </button>
          </div>,
          document.body,
        )}
    </aside>
  );
}
