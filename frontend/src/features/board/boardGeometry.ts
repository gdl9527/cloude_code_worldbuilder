/**
 * Pure coordinate math for the world board.
 *
 * All math runs in React Flow "flow coordinates" (zoom-independent). Character pin
 * positions are stored server-side as normalized 0-1 coordinates relative to the
 * map tile's top-left corner, so resizing or zooming never moves a pin.
 */

export const PIN_RADIUS = 20; // pin diameter 40px, center at node position + radius
export const MIN_NORMALIZED = 0.03;
export const MAX_NORMALIZED = 0.97;
const PLACEHOLDER_ASPECT = 2 / 3; // 3:2 for maps without an image

export const MIN_MAP_WIDTH = 200;
export const MAX_MAP_WIDTH = 2000;

/** Clamps a map tile width during corner-drag resizing. */
export function clampMapWidth(width: number): number {
  return Math.min(MAX_MAP_WIDTH, Math.max(MIN_MAP_WIDTH, Math.round(width)));
}

export interface MapRect {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface FlowPoint {
  x: number;
  y: number;
}

export interface NormalizedPoint {
  nx: number;
  ny: number;
}

/** Tile height derives from board width times the image aspect ratio. */
export function mapHeight(boardWidth: number, imageAspect: number | null): number {
  return boardWidth * (imageAspect ?? PLACEHOLDER_ASPECT);
}

/** Node position (top-left) that puts the pin center at the normalized point. */
export function centerToNodePosition(
  nx: number,
  ny: number,
  width: number,
  height: number,
  radius: number = PIN_RADIUS,
): FlowPoint {
  return { x: nx * width - radius, y: ny * height - radius };
}

/** Inverse of centerToNodePosition: node position back to normalized center. */
export function nodePositionToCenter(
  x: number,
  y: number,
  width: number,
  height: number,
  radius: number = PIN_RADIUS,
): NormalizedPoint {
  return { nx: (x + radius) / width, ny: (y + radius) / height };
}

/** Keeps pins away from the tile edges so avatars are not clipped. */
export function clampNormalized(
  point: NormalizedPoint,
  min: number = MIN_NORMALIZED,
  max: number = MAX_NORMALIZED,
): NormalizedPoint {
  const clamp = (v: number) => Math.min(max, Math.max(min, v));
  return { nx: clamp(point.nx), ny: clamp(point.ny) };
}

/** Flow point to normalized coordinates when it lies inside the map rect. */
export function flowPointToNormalized(point: FlowPoint, map: MapRect): NormalizedPoint | null {
  if (point.x < map.x || point.x > map.x + map.width || point.y < map.y || point.y > map.y + map.height) {
    return null;
  }
  return { nx: (point.x - map.x) / map.width, ny: (point.y - map.y) / map.height };
}

/**
 * Picks the map under a flow point from the board's maps in render order.
 * Later tiles render on top, so among overlapping candidates the last wins.
 */
export function findMapAtPoint(point: FlowPoint, maps: MapRect[]): number | null {
  let found: number | null = null;
  maps.forEach((map, index) => {
    const inside =
      point.x >= map.x &&
      point.x <= map.x + map.width &&
      point.y >= map.y &&
      point.y <= map.y + map.height;
    if (inside) {
      found = index;
    }
  });
  return found;
}
