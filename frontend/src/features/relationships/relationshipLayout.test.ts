import { describe, expect, it } from 'vitest';
import { layoutRelationships } from './relationshipLayout';

describe('relationshipLayout', () => {
  const nodes = [1, 2, 3, 4];
  const links = [
    { source: 1, target: 2, weight: 2 },
    { source: 2, target: 3, weight: 1 },
  ];

  it('is deterministic for the same seed and inputs', () => {
    const a = layoutRelationships(nodes, links, 600, 400, 7);
    const b = layoutRelationships(nodes, links, 600, 400, 7);
    expect([...a.entries()]).toEqual([...b.entries()]);
  });

  it('places every node within the canvas bounds', () => {
    const layout = layoutRelationships(nodes, links, 600, 400, 7);
    for (const { x, y } of layout.values()) {
      expect(x).toBeGreaterThan(20);
      expect(x).toBeLessThan(580);
      expect(y).toBeGreaterThan(20);
      expect(y).toBeLessThan(380);
    }
  });

  it('produces finite, distinct positions', () => {
    const layout = layoutRelationships(nodes, links, 600, 400, 7);
    const positions = [...layout.values()];
    for (const { x, y } of positions) {
      expect(Number.isFinite(x)).toBe(true);
      expect(Number.isFinite(y)).toBe(true);
    }
    const keys = positions.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`);
    expect(new Set(keys).size).toBe(nodes.length);
  });

  it('places isolated characters in a bottom row', () => {
    const layout = layoutRelationships(nodes, links, 600, 400, 7);
    const p4 = layout.get(4)!;
    expect(p4.y).toBeGreaterThan(340);
    expect(p4.x).toBeGreaterThan(20);
    expect(p4.x).toBeLessThan(580);
  });

  it('pulls linked characters closer than unlinked pairs on average', () => {
    const layout = layoutRelationships(nodes, links, 600, 400, 7);
    const linked = new Set(['1-2', '2-3']);
    const linkedDistances: number[] = [];
    const unlinkedDistances: number[] = [];
    for (let i = 0; i < nodes.length; i++) {
      for (let j = i + 1; j < nodes.length; j++) {
        const d = distance(layout.get(nodes[i])!, layout.get(nodes[j])!);
        if (linked.has(`${nodes[i]}-${nodes[j]}`)) {
          linkedDistances.push(d);
        } else {
          unlinkedDistances.push(d);
        }
      }
    }
    const mean = (values: number[]) =>
      values.reduce((sum, v) => sum + v, 0) / values.length;
    expect(mean(linkedDistances)).toBeLessThan(mean(unlinkedDistances));
  });
});

function distance(a: { x: number; y: number }, b: { x: number; y: number }): number {
  return Math.hypot(a.x - b.x, a.y - b.y);
}
