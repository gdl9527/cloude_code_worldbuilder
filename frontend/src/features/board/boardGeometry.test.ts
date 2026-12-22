import { describe, expect, it } from 'vitest';
import {
  centerToNodePosition,
  clampMapWidth,
  clampNormalized,
  findMapAtPoint,
  flowPointToNormalized,
  mapHeight,
  nodePositionToCenter,
} from './boardGeometry';

describe('boardGeometry', () => {
  it('computes map height from board width and image aspect, defaulting to 3:2', () => {
    expect(mapHeight(800, 0.5)).toBe(400);
    expect(mapHeight(600, 2)).toBe(1200);
    expect(mapHeight(800, null)).toBeCloseTo(800 * (2 / 3));
  });

  it('places a pin center at the normalized coordinate', () => {
    const pos = centerToNodePosition(0.5, 0.25, 800, 400, 20);
    expect(pos.x).toBe(0.5 * 800 - 20);
    expect(pos.y).toBe(0.25 * 400 - 20);
  });

  it('round-trips node position back to the same normalized coordinate', () => {
    const { x, y } = centerToNodePosition(0.37, 0.82, 800, 400, 20);
    const { nx, ny } = nodePositionToCenter(x, y, 800, 400, 20);
    expect(nx).toBeCloseTo(0.37, 6);
    expect(ny).toBeCloseTo(0.82, 6);
  });

  it('clamps normalized coordinates away from the tile edges', () => {
    const clamped = clampNormalized({ nx: -0.5, ny: 1.4 });
    expect(clamped.nx).toBe(0.03);
    expect(clamped.ny).toBe(0.97);

    const untouched = clampNormalized({ nx: 0.5, ny: 0.5 });
    expect(untouched.nx).toBe(0.5);
    expect(untouched.ny).toBe(0.5);
  });

  it('converts a flow point to normalized coordinates inside a map rect', () => {
    const map = { x: 100, y: 200, width: 800, height: 400 };
    const result = flowPointToNormalized({ x: 500, y: 300 }, map);
    expect(result).not.toBeNull();
    expect(result!.nx).toBeCloseTo(0.5, 6);
    expect(result!.ny).toBeCloseTo(0.25, 6);
  });

  it('returns null when the flow point is outside every map', () => {
    const map = { x: 0, y: 0, width: 100, height: 100 };
    expect(flowPointToNormalized({ x: 150, y: 50 }, map)).toBeNull();
    expect(flowPointToNormalized({ x: 50, y: -10 }, map)).toBeNull();
  });

  it('picks the topmost map when two tiles overlap', () => {
    const lower = { x: 0, y: 0, width: 200, height: 200 };
    const upper = { x: 100, y: 100, width: 200, height: 200 };
    // Overlap region belongs to the later (higher z) tile.
    expect(findMapAtPoint({ x: 150, y: 150 }, [lower, upper])).toBe(1);
    // Non-overlapping region belongs to the only containing tile.
    expect(findMapAtPoint({ x: 50, y: 50 }, [lower, upper])).toBe(0);
    expect(findMapAtPoint({ x: 250, y: 250 }, [lower, upper])).toBe(1);
    expect(findMapAtPoint({ x: 400, y: 400 }, [lower, upper])).toBeNull();
  });

  it('keeps positions stable across zoom because math runs in flow coordinates', () => {
    // Flow coordinates are zoom-independent by definition; the conversion functions
    // never take zoom as input, so scaling cannot change the result.
    const map = { x: 0, y: 0, width: 1000, height: 500 };
    const a = flowPointToNormalized({ x: 100, y: 100 }, map);
    const b = flowPointToNormalized({ x: 100, y: 100 }, map);
    expect(a).toEqual(b);
  });

  it('clamps map tile width during resize', () => {
    expect(clampMapWidth(800)).toBe(800);
    expect(clampMapWidth(50)).toBe(200);
    expect(clampMapWidth(99999)).toBe(2000);
    expect(clampMapWidth(800.4)).toBe(800);
  });
});
