import { useMemo } from 'react';
import { generateTerrainSketch } from '../board/boardTerrain';
import { SketchSvg } from '../editor/SketchSvg';

interface TerrainPreviewProps {
  seed: number;
  tags: string[];
  width?: number;
  height?: number;
}

/** Small live preview of a generated terrain sketch (used in the create dialog). */
export function TerrainPreview({ seed, tags, width = 320, height = 213 }: TerrainPreviewProps) {
  const elements = useMemo(() => generateTerrainSketch(seed, tags), [seed, tags]);
  return (
    <div className="rounded border border-zinc-700" style={{ width, height }}>
      <SketchSvg elements={elements} width={800} height={533} />
    </div>
  );
}
