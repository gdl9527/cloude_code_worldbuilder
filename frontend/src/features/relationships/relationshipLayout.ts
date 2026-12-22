import { mulberry32 } from '../board/boardTerrain';

export interface RelationshipLink {
  source: number;
  target: number;
  weight: number;
}

/**
 * Layout for the character relationship graph:
 * - Characters WITH relationships run a minimal force-directed simulation
 *   (repulsion between all pairs, springs along links, centering, bounds clamp).
 * - Characters WITHOUT relationships are placed in a neat row along the bottom.
 * Deterministic per seed so the graph is stable across renders.
 */
export function layoutRelationships(
  nodeIds: number[],
  links: RelationshipLink[],
  width: number,
  height: number,
  seed: number = 42,
): Map<number, { x: number; y: number }> {
  const rand = mulberry32(seed);
  const positions = new Map<number, { x: number; y: number }>();

  const related = new Set<number>();
  for (const link of links) {
    related.add(link.source);
    related.add(link.target);
  }
  const connectedIds = nodeIds.filter((id) => related.has(id));
  const isolatedIds = nodeIds.filter((id) => !related.has(id));

  // Isolated characters: spaced row at the bottom.
  const isolatedY = height - 44;
  const spacing = Math.min(64, (width - 80) / Math.max(1, isolatedIds.length));
  isolatedIds.forEach((id, i) => {
    positions.set(id, {
      x: 40 + spacing * (i + 0.5) + (rand() - 0.5) * 8,
      y: isolatedY,
    });
  });

  if (connectedIds.length === 0) {
    return positions;
  }

  // Initial placement on a circle with jitter.
  const cx = width / 2;
  const cy = (height - 60) / 2;
  const radius = Math.min(width, height - 60) / 2.6;
  connectedIds.forEach((id, i) => {
    const angle = (i / Math.max(1, connectedIds.length)) * Math.PI * 2;
    positions.set(id, {
      x: cx + Math.cos(angle) * radius + (rand() - 0.5) * 40,
      y: cy + Math.sin(angle) * radius + (rand() - 0.5) * 40,
    });
  });

  const iterations = 220;
  const repulsion = 3_500;
  const springRest = 120;
  const springK = 0.18;
  const centering = 0.02;
  const margin = 24;

  for (let step = 0; step < iterations; step++) {
    const forces = new Map<number, { x: number; y: number }>();
    for (const id of connectedIds) {
      forces.set(id, { x: 0, y: 0 });
    }

    // Repulsion.
    for (let i = 0; i < connectedIds.length; i++) {
      for (let j = i + 1; j < connectedIds.length; j++) {
        const a = positions.get(connectedIds[i])!;
        const b = positions.get(connectedIds[j])!;
        const dx = a.x - b.x;
        const dy = a.y - b.y;
        const distSq = Math.max(dx * dx + dy * dy, 100);
        const dist = Math.sqrt(distSq);
        const force = repulsion / distSq;
        const fx = (dx / dist) * force;
        const fy = (dy / dist) * force;
        forces.get(connectedIds[i])!.x += fx;
        forces.get(connectedIds[i])!.y += fy;
        forces.get(connectedIds[j])!.x -= fx;
        forces.get(connectedIds[j])!.y -= fy;
      }
    }

    // Springs along links (stronger for higher weights).
    for (const link of links) {
      const a = positions.get(link.source);
      const b = positions.get(link.target);
      if (!a || !b || !related.has(link.source) || !related.has(link.target)) continue;
      const dx = b.x - a.x;
      const dy = b.y - a.y;
      const dist = Math.max(Math.hypot(dx, dy), 1);
      const force = (dist - springRest) * springK * Math.min(link.weight, 3);
      const fx = (dx / dist) * force;
      const fy = (dy / dist) * force;
      forces.get(link.source)!.x += fx;
      forces.get(link.source)!.y += fy;
      forces.get(link.target)!.x -= fx;
      forces.get(link.target)!.y -= fy;
    }

    // Centering + apply + clamp.
    for (const id of connectedIds) {
      const pos = positions.get(id)!;
      const force = forces.get(id)!;
      force.x += (cx - pos.x) * centering;
      force.y += (cy - pos.y) * centering;
      pos.x = Math.min(width - margin, Math.max(margin, pos.x + force.x * 0.6));
      pos.y = Math.min(height - margin, Math.max(margin, pos.y + force.y * 0.6));
    }
  }

  return positions;
}
