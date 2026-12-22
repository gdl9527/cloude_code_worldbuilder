/**
 * Deterministic sketch generation for terrain maps: the same seed + tags always
 * produce the same stamp arrangement on the paper canvas. Terrain maps now use
 * the exact same sketch style as hand-drawn maps.
 */

import {
  SKETCH_HEIGHT,
  SKETCH_WIDTH,
  type SketchElement,
  type TerrainKind,
} from '../editor/sketchLogic';

export const TERRAIN_TAGS = ['多山', '干旱', '多沼泽', '多森林', '多水'] as const;

/** Seeded PRNG (mulberry32); deterministic per seed. */
export function mulberry32(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** Balanced base composition covering most terrain types. */
const BASE_STAMPS: TerrainKind[] = [
  'forest', 'forest', 'grassland', 'mountain', 'hills', 'lake',
  'grassland', 'forest', 'hills', 'coast', 'grassland', 'road', 'town',
];

const MIN_DISTANCE = 70;
const MARGIN = 45;

/**
 * Generates the sketch (stamp elements) for a terrain map. Tag composition:
 * 多山 adds mountains/hills/snow, 干旱 adds desert, 多沼泽 adds swamp,
 * 多森林 adds forest, 多水 adds lake/river/coast.
 */
export function generateTerrainSketch(
  seed: number,
  tags: string[],
  width: number = SKETCH_WIDTH,
  height: number = SKETCH_HEIGHT,
): SketchElement[] {
  const rand = mulberry32(seed);
  const kinds: TerrainKind[] = [...BASE_STAMPS];
  if (tags.includes('多山')) kinds.push('mountain', 'mountain', 'hills', 'snow');
  if (tags.includes('干旱')) kinds.push('desert', 'desert', 'desert', 'hills');
  if (tags.includes('多沼泽')) kinds.push('swamp', 'swamp', 'swamp');
  if (tags.includes('多森林')) kinds.push('forest', 'forest', 'forest');
  if (tags.includes('多水')) kinds.push('lake', 'lake', 'river', 'coast');

  const placed: SketchElement[] = [];
  for (const kind of kinds) {
    for (let attempt = 0; attempt < 40; attempt++) {
      const x = MARGIN + rand() * (width - MARGIN * 2);
      const y = MARGIN + rand() * (height - MARGIN * 2);
      const tooClose = placed.some(
        (el) => el.type === 'stamp' && Math.hypot(el.x - x, el.y - y) < MIN_DISTANCE,
      );
      if (!tooClose) {
        placed.push({
          id: `t-${placed.length}`,
          type: 'stamp',
          terrain: kind,
          x,
          y,
          scale: 0.7 + rand() * 0.5,
        });
        break;
      }
    }
  }
  return placed;
}
