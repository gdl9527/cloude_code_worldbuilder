import { describe, expect, it } from 'vitest';
import {
  columnLabel,
  shouldHandleDeleteKey,
  eraseFromPath,
  gridCoordinateOf,
  hitTestStamp,
  toSvgMarkup,
  type SketchElement,
} from './sketchLogic';

describe('sketchLogic', () => {
  it('erases points near the eraser center and splits the path', () => {
    const points: [number, number][] = [
      [0, 0], [10, 0], [20, 0], [30, 0], [40, 0], [50, 0],
    ];
    const segments = eraseFromPath(points, 25, 0, 8);
    expect(segments).toHaveLength(2);
    expect(segments[0]).toEqual([[0, 0], [10, 0]]);
    expect(segments[1]).toEqual([[40, 0], [50, 0]]);
  });

  it('returns an empty list when the whole path is erased', () => {
    const points: [number, number][] = [[0, 0], [5, 0]];
    expect(eraseFromPath(points, 2, 0, 10)).toHaveLength(0);
  });

  it('keeps the path intact when the eraser is far away', () => {
    const points: [number, number][] = [[0, 0], [10, 0], [20, 0]];
    const segments = eraseFromPath(points, 100, 100, 8);
    expect(segments).toEqual([points]);
  });

  it('hit-tests stamps as circles around their center', () => {
    const stamp = { id: 's', type: 'stamp', terrain: 'mountain', x: 100, y: 100, scale: 1 } as const;
    expect(hitTestStamp(stamp, 110, 100)).toBe(true);
    expect(hitTestStamp(stamp, 200, 200)).toBe(false);
  });

  it('serializes the sketch to SVG markup with terrain shapes', () => {
    const elements: SketchElement[] = [
      { id: 's1', type: 'stamp', terrain: 'mountain', x: 120, y: 80, scale: 1 },
      { id: 'p1', type: 'path', terrain: 'forest', points: [[0, 0], [10, 10]], strokeWidth: 24 },
    ];
    const markup = toSvgMarkup({ width: 800, height: 533, elements });
    expect(markup).toContain('<svg');
    expect(markup).toContain('viewBox="0 0 800 533"');
    expect(markup).toContain('transform="translate(120 80) scale(1)"');
    expect(markup).toContain('stroke-width="24"');
  });

  it('includes the coordinate grid and terrain name labels for AI recognition', () => {
    const elements: SketchElement[] = [
      { id: 's1', type: 'stamp', terrain: 'mountain', x: 120, y: 80, scale: 1 },
    ];
    const markup = toSvgMarkup({ width: 800, height: 533, elements });
    expect(markup).toContain('>A</text>'); // grid column label
    expect(markup).toContain('>1</text>'); // grid row label
    expect(markup).toContain('山峰'); // terrain name label next to the icon
  });

  it('serializes custom place names on stamps (terrain type + name)', () => {
    const elements: SketchElement[] = [
      { id: 's1', type: 'stamp', terrain: 'town', x: 120, y: 80, scale: 1, label: '白漫城' },
    ];
    const markup = toSvgMarkup({ width: 800, height: 533, elements });
    expect(markup).toContain('城镇·白漫城');
  });

  it('escapes XML special characters in stamp labels', () => {
    const elements: SketchElement[] = [
      { id: 's1', type: 'stamp', terrain: 'town', x: 120, y: 80, scale: 1, label: 'a<b>&c' },
    ];
    const markup = toSvgMarkup({ width: 800, height: 533, elements });
    expect(markup).toContain('a&lt;b&gt;&amp;c');
  });

  describe('shouldHandleDeleteKey', () => {
    const fake = (tagName: string, isContentEditable = false) =>
      ({ tagName, isContentEditable }) as unknown as HTMLElement;

    it('allows delete when the focus is on the canvas (body or nothing)', () => {
      expect(shouldHandleDeleteKey(null)).toBe(true);
      expect(shouldHandleDeleteKey(fake('BODY'))).toBe(true);
      expect(shouldHandleDeleteKey(fake('svg'))).toBe(true);
    });

    it('ignores delete while typing in a text field', () => {
      expect(shouldHandleDeleteKey(fake('INPUT'))).toBe(false);
      expect(shouldHandleDeleteKey(fake('TEXTAREA'))).toBe(false);
      expect(shouldHandleDeleteKey(fake('SELECT'))).toBe(false);
      expect(shouldHandleDeleteKey(fake('DIV', true))).toBe(false);
    });
  });

  it('labels columns A-Z then AA, AB...', () => {
    expect(columnLabel(0)).toBe('A');
    expect(columnLabel(25)).toBe('Z');
    expect(columnLabel(26)).toBe('AA');
    expect(columnLabel(27)).toBe('AB');
    expect(columnLabel(51)).toBe('AZ');
  });

  it('computes grid coordinates from pixel positions', () => {
    expect(gridCoordinateOf(0, 0)).toBe('A1');
    expect(gridCoordinateOf(80, 0)).toBe('B1');
    expect(gridCoordinateOf(240, 160)).toBe('D3');
    expect(gridCoordinateOf(799, 532)).toBe('J7');
  });
});
