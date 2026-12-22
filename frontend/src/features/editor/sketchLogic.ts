/**
 * Pure logic for the map sketch system: terrain stamp/path elements with name
 * labels, erasing, hit testing, a coordinate grid, and SVG serialization.
 */

export type TerrainKind =
  | 'mountain' | 'forest' | 'lake' | 'town' | 'desert' | 'swamp' | 'hills'
  | 'river' | 'snow' | 'volcano' | 'grassland' | 'farmland' | 'cave' | 'coast' | 'road';

export interface TerrainDef {
  kind: TerrainKind;
  label: string;
  color: string;
  /** Path data of the icon, drawn in a 40x40 viewBox centered at (20,20). */
  paths: string[];
}

export const TERRAIN_DEFS: TerrainDef[] = [
  {
    kind: 'mountain',
    label: '山峰',
    color: '#8d8a7e',
    paths: ['M4 30 L14 12 L22 24 L26 18 L36 30 Z', 'M14 12 L19 18 L22 24 L14 12 Z'],
  },
  {
    kind: 'forest',
    label: '森林',
    color: '#6f9e58',
    paths: ['M10 30 L14 14 L18 30 Z', 'M18 30 L22 10 L26 30 Z', 'M26 30 L30 16 L34 30 Z'],
  },
  {
    kind: 'lake',
    label: '湖泊',
    color: '#5b9bd5',
    paths: ['M8 20 Q14 12 20 20 T32 20 Q36 26 28 28 T8 28 Q4 26 8 20 Z'],
  },
  {
    kind: 'town',
    label: '城镇',
    color: '#b08968',
    paths: [
      'M6 26 L6 18 L12 18 L12 26 Z',
      'M14 26 L14 16 L22 16 L22 26 Z',
      'M24 26 L24 18 L30 18 L30 26 Z',
      'M8 26 L6 30 L14 30 Z',
      'M16 26 L14 30 L24 30 Z',
    ],
  },
  {
    kind: 'desert',
    label: '沙漠',
    color: '#e0c37e',
    paths: ['M4 28 Q12 16 20 28 Q28 40 36 28', 'M4 32 Q12 24 20 32 Q28 40 36 32'],
  },
  {
    kind: 'swamp',
    label: '沼泽',
    color: '#8fa876',
    paths: ['M6 22 Q10 18 14 22 T22 22', 'M14 28 Q18 24 22 28 T30 28', 'M8 30 L30 30'],
  },
  {
    kind: 'hills',
    label: '丘陵',
    color: '#b5a86a',
    paths: ['M4 28 Q12 16 20 28 Q28 40 36 28'],
  },
  {
    kind: 'river',
    label: '河流',
    color: '#5b9bd5',
    paths: ['M4 12 Q14 22 12 30 T30 34', 'M4 12 Q12 8 20 14 T36 12'],
  },
  {
    kind: 'snow',
    label: '雪原',
    color: '#c9d6e2',
    paths: ['M4 20 Q12 12 20 20 T36 20', 'M8 28 Q14 22 20 28 T32 28', 'M10 14 L14 20 L10 20 Z'],
  },
  {
    kind: 'volcano',
    label: '火山',
    color: '#c05a3a',
    paths: ['M8 26 L16 10 L24 26 Z', 'M14 12 Q17 8 20 12', 'M18 14 Q21 10 24 13'],
  },
  {
    kind: 'grassland',
    label: '草原',
    color: '#a3c47a',
    paths: ['M8 30 Q10 20 12 30', 'M14 30 Q16 16 18 30', 'M20 30 Q22 20 24 30', 'M26 30 Q28 14 30 30'],
  },
  {
    kind: 'farmland',
    label: '农田',
    color: '#c8b26a',
    paths: ['M6 16 L34 16', 'M6 24 L34 24', 'M12 12 L12 28', 'M20 12 L20 28', 'M28 12 L28 28'],
  },
  {
    kind: 'cave',
    label: '洞穴',
    color: '#7d7468',
    paths: ['M8 28 Q20 12 32 28 Z', 'M14 28 Q20 20 26 28 Z'],
  },
  {
    kind: 'coast',
    label: '海岸',
    color: '#5b9bd5',
    paths: ['M4 18 Q12 24 20 18 T36 18', 'M4 22 Q12 28 20 22 T36 22', 'M10 30 Q18 34 26 30 T36 29'],
  },
  {
    kind: 'road',
    label: '道路',
    color: '#b8a888',
    paths: ['M6 34 L14 8 L22 34', 'M10 32 L30 32'],
  },
];

export const TERRAIN_BY_KIND: Record<TerrainKind, TerrainDef> = Object.fromEntries(
  TERRAIN_DEFS.map((def) => [def.kind, def]),
) as Record<TerrainKind, TerrainDef>;

export interface SketchStamp {
  id: string;
  type: 'stamp';
  terrain: TerrainKind;
  x: number;
  y: number;
  scale: number;
  /** Custom place name, e.g. 白漫城; shown next to the terrain type label. */
  label?: string;
}

export interface SketchPath {
  id: string;
  type: 'path';
  terrain: TerrainKind;
  points: [number, number][];
  strokeWidth: number;
}

export type SketchElement = SketchStamp | SketchPath;

export interface SketchData {
  width: number;
  height: number;
  elements: SketchElement[];
}

export const SKETCH_WIDTH = 800;
export const SKETCH_HEIGHT = 533;
export const STAMP_RADIUS = 20;

/** Coordinate grid (battle-map style): letters across, numbers down. */
export const GRID_CELL = 80;

export const GRID_COLS = SKETCH_WIDTH / GRID_CELL; // 10 columns A-J
export const GRID_ROWS = Math.ceil(SKETCH_HEIGHT / GRID_CELL); // 7 rows

/** Column label: 0 -> A, 25 -> Z, 26 -> AA ... */
export function columnLabel(index: number): string {
  let value = index;
  let label = '';
  do {
    label = String.fromCharCode(65 + (value % 26)) + label;
    value = Math.floor(value / 26) - 1;
  } while (value >= 0);
  return label;
}

/** Display text of a stamp: terrain type + optional custom name, e.g. "城镇·白漫城". */
export function stampLabelText(stamp: SketchStamp): string {
  const def = TERRAIN_BY_KIND[stamp.terrain];
  return stamp.label ? `${def.label}·${stamp.label}` : def.label;
}

/** Grid coordinate of a point, e.g. "D3" (col 3, row 2). */
export function gridCoordinateOf(x: number, y: number, cellSize: number = GRID_CELL): string {
  const col = Math.max(0, Math.floor(x / cellSize));
  const row = Math.max(0, Math.floor(y / cellSize));
  return `${columnLabel(col)}${row + 1}`;
}

/** Removes points within the eraser radius, splitting the path into segments. */
export function eraseFromPath(
  points: [number, number][],
  eraserX: number,
  eraserY: number,
  radius: number,
): [number, number][][] {
  const segments: [number, number][][] = [];
  let current: [number, number][] = [];
  for (const point of points) {
    const dx = point[0] - eraserX;
    const dy = point[1] - eraserY;
    if (dx * dx + dy * dy <= radius * radius) {
      if (current.length >= 2) {
        segments.push(current);
      }
      current = [];
    } else {
      current.push(point);
    }
  }
  if (current.length >= 2) {
    segments.push(current);
  }
  return segments;
}

/** Circular hit test for stamps. */
export function hitTestStamp(stamp: SketchStamp, x: number, y: number): boolean {
  const r = STAMP_RADIUS * stamp.scale;
  const dx = x - stamp.x;
  const dy = y - stamp.y;
  return dx * dx + dy * dy <= r * r;
}

/** SVG path markup for a terrain icon inside its 40x40 viewBox. */
export function terrainIconMarkup(def: TerrainDef): string {
  return def.paths.map((d) => `<path d="${d}" fill="${def.color}" stroke="rgba(0,0,0,0.25)" stroke-width="1"/>`).join('');
}

/** SVG markup for the coordinate grid. */
export function gridMarkup(width: number, height: number, cellSize: number = GRID_CELL): string {
  const parts: string[] = [];
  const cols = Math.ceil(width / cellSize);
  const rows = Math.ceil(height / cellSize);
  parts.push('<g font-size="10" fill="#8b8878" font-family="sans-serif">');
  for (let c = 0; c < cols; c++) {
    const x = c * cellSize;
    parts.push(`<line x1="${x}" y1="0" x2="${x}" y2="${height}" stroke="#cfcabb" stroke-width="0.5"/>`);
    parts.push(`<text x="${x + 3}" y="11">${columnLabel(c)}</text>`);
  }
  for (let r = 0; r < rows; r++) {
    const y = r * cellSize;
    parts.push(`<line x1="0" y1="${y}" x2="${width}" y2="${y}" stroke="#cfcabb" stroke-width="0.5"/>`);
    parts.push(`<text x="2" y="${y + 12}">${r + 1}</text>`);
  }
  parts.push('</g>');
  return parts.join('');
}

/** Serializes the sketch to standalone SVG markup (used for PNG export & AI rendering). */
export function toSvgMarkup(sketch: SketchData): string {
  const body = sketch.elements
    .map((element) => {
      if (element.type === 'stamp') {
        const def = TERRAIN_BY_KIND[element.terrain];
        // The label (terrain type + custom name) lets the AI recognize terrain types
        // and place names when rendering.
        const text = stampLabelText(element).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
        const label = `<text x="${STAMP_RADIUS + 4}" y="6" font-size="12" fill="#5a574a" font-family="sans-serif">${text}</text>`;
        return `<g transform="translate(${element.x} ${element.y}) scale(${element.scale})">${terrainIconMarkup(def)}${label}</g>`;
      }
      const def = TERRAIN_BY_KIND[element.terrain];
      const d = element.points
        .map((p, i) => `${i === 0 ? 'M' : 'L'}${p[0]} ${p[1]}`)
        .join(' ');
      return `<path d="${d}" fill="none" stroke="${def.color}" stroke-width="${element.strokeWidth}" stroke-linecap="round" stroke-linejoin="round" opacity="0.85"/>`;
    })
    .join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${sketch.width} ${sketch.height}" width="${sketch.width}" height="${sketch.height}"><rect width="${sketch.width}" height="${sketch.height}" fill="#f5f2e8"/>${gridMarkup(sketch.width, sketch.height)}${body}</svg>`;
}

/**
 * Whether a Delete/Backspace keypress should delete the selected stamp:
 * false while the user is typing in a text field or editing content.
 */
export function shouldHandleDeleteKey(target: EventTarget | null): boolean {
  if (!target) return true;
  const el = target as HTMLElement | null;
  if (!el || typeof el.tagName !== 'string') return true;
  if (el.isContentEditable) return false;
  const tag = el.tagName.toUpperCase();
  return tag !== 'INPUT' && tag !== 'TEXTAREA' && tag !== 'SELECT';
}
