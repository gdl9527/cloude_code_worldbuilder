import { describe, expect, it } from 'vitest';
import { generateTerrainSketch, mulberry32, TERRAIN_TAGS } from './boardTerrain';
import { SKETCH_HEIGHT, SKETCH_WIDTH } from '../editor/sketchLogic';

function stampKinds(seed: number, tags: string[]) {
  return generateTerrainSketch(seed, tags)
    .filter((el) => el.type === 'stamp')
    .map((el) => (el.type === 'stamp' ? el.terrain : ''));
}

function count(kinds: string[], target: string): number {
  return kinds.filter((k) => k === target).length;
}

describe('boardTerrain sketch generation', () => {
  it('is deterministic for the same seed and tags', () => {
    const a = generateTerrainSketch(42, ['多山']);
    const b = generateTerrainSketch(42, ['多山']);
    expect(a).toEqual(b);
  });

  it('produces different sketches for different seeds', () => {
    const a = generateTerrainSketch(1, []);
    const b = generateTerrainSketch(2, []);
    expect(a).not.toEqual(b);
  });

  it('places all stamps inside the canvas bounds', () => {
    for (const el of generateTerrainSketch(7, ['多山', '干旱', '多沼泽', '多森林', '多水'])) {
      if (el.type !== 'stamp') continue;
      expect(el.x).toBeGreaterThan(0);
      expect(el.x).toBeLessThan(SKETCH_WIDTH);
      expect(el.y).toBeGreaterThan(0);
      expect(el.y).toBeLessThan(SKETCH_HEIGHT);
    }
  });

  it('balanced default sketch covers most terrain types', () => {
    const kinds = stampKinds(3, []);
    expect(new Set(kinds).size).toBeGreaterThanOrEqual(7);
  });

  it('多山 adds more mountains and snow', () => {
    const balanced = stampKinds(5, []);
    const mountain = stampKinds(5, ['多山']);
    expect(count(mountain, 'mountain')).toBeGreaterThan(count(balanced, 'mountain'));
    expect(mountain).toContain('snow');
  });

  it('干旱 adds more desert', () => {
    const balanced = stampKinds(5, []);
    const dry = stampKinds(5, ['干旱']);
    expect(count(dry, 'desert')).toBeGreaterThan(count(balanced, 'desert'));
  });

  it('多沼泽 adds more swamp', () => {
    const balanced = stampKinds(5, []);
    const swamp = stampKinds(5, ['多沼泽']);
    expect(count(swamp, 'swamp')).toBeGreaterThan(count(balanced, 'swamp'));
  });

  it('多森林 adds more forest', () => {
    const balanced = stampKinds(5, []);
    const forest = stampKinds(5, ['多森林']);
    expect(count(forest, 'forest')).toBeGreaterThan(count(balanced, 'forest'));
  });

  it('多水 adds more lakes and rivers', () => {
    const balanced = stampKinds(5, []);
    const wet = stampKinds(5, ['多水']);
    expect(count(wet, 'lake')).toBeGreaterThan(count(balanced, 'lake'));
    expect(wet).toContain('river');
  });

  it('supports all documented tags', () => {
    for (const tag of TERRAIN_TAGS) {
      expect(generateTerrainSketch(9, [tag]).length).toBeGreaterThan(0);
    }
  });

  it('prng is deterministic', () => {
    const a = mulberry32(123);
    const b = mulberry32(123);
    expect(a()).toBe(b());
    expect(a()).toBe(b());
  });
});
