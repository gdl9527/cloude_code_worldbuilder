import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { imageUrl, useRelationships } from '../../api/hooks';
import { layoutRelationships } from './relationshipLayout';

const WIDTH = 560;
const HEIGHT = 420;

/** SVG force-directed graph of character relationships (shared events). */
export function RelationshipGraph({ worldId }: { worldId: number }) {
  const navigate = useNavigate();
  const relationships = useRelationships(worldId);
  const [hovered, setHovered] = useState<number | null>(null);

  const layout = useMemo(() => {
    const data = relationships.data;
    if (!data || data.characters.length === 0) return null;
    return layoutRelationships(
      data.characters.map((c) => c.characterId),
      data.links.map((l) => ({ source: l.source, target: l.target, weight: l.weight })),
      WIDTH,
      HEIGHT,
      42,
    );
  }, [relationships.data]);

  if (relationships.isLoading) {
    return <p className="p-3 text-sm text-zinc-600">加载中…</p>;
  }
  const data = relationships.data;
  if (!data || data.characters.length === 0) {
    return <p className="p-3 text-sm text-zinc-600">还没有人物</p>;
  }
  if (data.links.length === 0) {
    return <p className="p-3 text-sm text-zinc-600">人物之间还没有共同参与的事件</p>;
  }

  return (
    <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} className="w-full">
      {data.links.map((link, i) => {
        const a = layout!.get(link.source);
        const b = layout!.get(link.target);
        if (!a || !b) return null;
        const active =
          hovered != null && (link.source === hovered || link.target === hovered);
        return (
          <line
            key={i}
            x1={a.x}
            y1={a.y}
            x2={b.x}
            y2={b.y}
            stroke={active ? '#7dd3fc' : '#52525b'}
            strokeOpacity={active ? 0.9 : 0.55}
            strokeWidth={Math.min(1 + link.weight, 4)}
          />
        );
      })}
      {data.characters.map((c) => {
        const pos = layout!.get(c.characterId);
        if (!pos) return null;
        const src = imageUrl(c.avatarId);
        const active = hovered === c.characterId;
        return (
          <g
            key={c.characterId}
            transform={`translate(${pos.x}, ${pos.y})`}
            className="cursor-pointer"
            onMouseEnter={() => setHovered(c.characterId)}
            onMouseLeave={() => setHovered(null)}
            onClick={() => navigate(`/worlds/${worldId}/characters/${c.characterId}`)}
          >
            <circle r={18} fill="#18181b" stroke={active ? '#7dd3fc' : '#71717a'} strokeWidth={active ? 2 : 1} />
            {src ? (
              <>
                <clipPath id={`clip-${c.characterId}`}>
                  <circle r={16} />
                </clipPath>
                <image
                  href={src}
                  x={-16}
                  y={-16}
                  width={32}
                  height={32}
                  clipPath={`url(#clip-${c.characterId})`}
                  preserveAspectRatio="xMidYMid slice"
                />
              </>
            ) : (
              <text textAnchor="middle" dominantBaseline="central" fontSize={13} fill="#d4d4d8">
                {c.name.charAt(0)}
              </text>
            )}
            <text y={32} textAnchor="middle" fontSize={10} fill={active ? '#e4e4e7' : '#a1a1aa'}>
              {c.name}
            </text>
          </g>
        );
      })}
    </svg>
  );
}
