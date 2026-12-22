import { memo, useMemo } from 'react';
import type { NodeProps } from '@xyflow/react';
import { imageUrl } from '../../api/hooks';
import { SketchSvg } from '../editor/SketchSvg';
import { type SketchData, type SketchElement } from '../editor/sketchLogic';
import { clampMapWidth } from './boardGeometry';
import { generateTerrainSketch } from './boardTerrain';

export interface MapNodeData extends Record<string, unknown> {
  mapId: number;
  name: string;
  mapStyle?: 'terrain' | 'custom';
  sketchJson?: string | null;
  imageId?: number | null;
  terrainSeed: number;
  terrainTags: string[];
  width: number;
  height: number;
  /** Live resize feedback (updates the node width while dragging the corner). */
  onResize?: (width: number) => void;
  /** Persist the final width after the resize drag ends. */
  onResizeEnd?: (width: number) => void;
}

/** Parses sketchJson defensively; null when absent/invalid. */
function parseSketch(sketchJson: string | null | undefined): SketchElement[] | null {
  if (!sketchJson) return null;
  try {
    return (JSON.parse(sketchJson) as SketchData).elements ?? [];
  } catch {
    return null;
  }
}

/**
 * A map tile. Display priority: base image (sketch PNG or AI render) > stored
 * sketch (hand-edited) > deterministic generated sketch (seed + tags).
 */
export const MapNode = memo(function MapNode({ data }: NodeProps) {
  const {
    name,
    sketchJson,
    imageId,
    terrainSeed,
    terrainTags,
    width,
    height,
    onResize,
    onResizeEnd,
  } = data as MapNodeData;

  const titleBarHeight = 34;
  const bodyHeight = height - titleBarHeight;
  const src = imageUrl(imageId);

  const sketchElements = useMemo(() => {
    const stored = parseSketch(sketchJson);
    if (stored) return stored;
    return generateTerrainSketch(terrainSeed, terrainTags, width, bodyHeight);
  }, [sketchJson, terrainSeed, terrainTags, width, bodyHeight]);

  function startResize(event: React.PointerEvent) {
    event.stopPropagation();
    event.preventDefault();
    const startX = event.clientX;
    const startWidth = width;
    const move = (ev: PointerEvent) => {
      onResize?.(clampMapWidth(startWidth + ev.clientX - startX));
    };
    const up = (ev: PointerEvent) => {
      window.removeEventListener('pointermove', move);
      window.removeEventListener('pointerup', up);
      onResizeEnd?.(clampMapWidth(startWidth + ev.clientX - startX));
    };
    window.addEventListener('pointermove', move);
    window.addEventListener('pointerup', up);
  }

  return (
    <div
      className="relative overflow-hidden rounded-md border border-zinc-700 bg-zinc-900 shadow-lg"
      style={{ width, height }}
    >
      <div className="map-drag-handle flex items-center gap-2 border-b border-zinc-800 bg-zinc-900/95 px-3 py-1.5 cursor-grab active:cursor-grabbing">
        <span className="h-2 w-2 rounded-full bg-emerald-500" />
        <span className="truncate text-sm font-medium text-zinc-200">{name}</span>
        {terrainTags.length > 0 && (
          <span className="ml-auto flex gap-1">
            {terrainTags.slice(0, 3).map((tag) => (
              <span
                key={tag}
                className="rounded bg-zinc-800 px-1.5 py-0.5 text-[10px] text-zinc-400"
              >
                {tag}
              </span>
            ))}
          </span>
        )}
      </div>
      <div className="pointer-events-none">
        {src ? (
          <img
            src={src}
            alt={name}
            className="block object-cover"
            style={{ width, height: bodyHeight }}
            draggable={false}
          />
        ) : (
          <div style={{ width, height: bodyHeight }}>
            <SketchSvg elements={sketchElements} width={width} height={bodyHeight} />
          </div>
        )}
      </div>
      {/* Corner resize handle */}
      <div
        className="absolute bottom-0 right-0 z-10 h-4 w-4 cursor-nwse-resize"
        style={{
          pointerEvents: 'auto',
          background:
            'linear-gradient(135deg, transparent 50%, rgba(160,180,200,0.9) 50%)',
        }}
        onPointerDown={startResize}
        title="拖拽调整地图大小"
      />
    </div>
  );
});
