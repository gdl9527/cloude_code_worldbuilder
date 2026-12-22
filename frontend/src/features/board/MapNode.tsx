import { memo } from 'react';
import type { NodeProps } from '@xyflow/react';
import { imageUrl } from '../../api/hooks';

export interface MapNodeData extends Record<string, unknown> {
  mapId: number;
  name: string;
  imageId: number | null;
  width: number;
  height: number;
}

/** A map tile: drag by the title bar only; the rest of the pane pans the canvas. */
export const MapNode = memo(function MapNode({ data }: NodeProps) {
  const { name, imageId, width, height } = data as MapNodeData;
  const src = imageUrl(imageId);
  return (
    <div
      className="overflow-hidden rounded-md border border-zinc-700 bg-zinc-900 shadow-lg"
      style={{ width, height }}
    >
      <div className="map-drag-handle flex items-center gap-2 border-b border-zinc-800 bg-zinc-900/95 px-3 py-1.5 cursor-grab active:cursor-grabbing">
        <span className="h-2 w-2 rounded-full bg-emerald-500" />
        <span className="truncate text-sm font-medium text-zinc-200">{name}</span>
      </div>
      {src ? (
        <img
          src={src}
          alt={name}
          className="pointer-events-none h-full w-full object-cover"
          style={{ height: height - 33 }}
          draggable={false}
        />
      ) : (
        <div
          className="flex items-center justify-center bg-zinc-800/60 text-sm text-zinc-500"
          style={{ height: height - 33 }}
        >
          <span className="rounded border border-dashed border-zinc-600 px-3 py-1">无地图图片</span>
        </div>
      )}
    </div>
  );
});
