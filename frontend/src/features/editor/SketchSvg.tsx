import { memo } from 'react';
import {
  GRID_CELL,
  columnLabel,
  SKETCH_HEIGHT,
  SKETCH_WIDTH,
  stampLabelText,
  TERRAIN_BY_KIND,
  type SketchElement,
} from './sketchLogic';

interface SketchSvgProps {
  elements: SketchElement[];
  width?: number;
  height?: number;
  /** Selection ring id (editor only). */
  selectedId?: string | null;
  /** Renders the resize handle for the selected stamp (editor only). */
  onResizeHandlePointerDown?: (event: React.PointerEvent, stampId: string) => void;
  /** Renders a delete handle on the selected stamp (editor only). */
  onDeleteStamp?: (stampId: string) => void;
  onPointerDown?: (event: React.PointerEvent) => void;
  onPointerMove?: (event: React.PointerEvent) => void;
  onPointerUp?: () => void;
  onPointerLeave?: () => void;
}

/**
 * Shared renderer for the paper-style map sketch: coordinate grid, terrain
 * stamps with name labels, and freehand paths. Used by terrain map tiles, the
 * editor canvas, and previews, so every map looks identical in style.
 */
export const SketchSvg = memo(function SketchSvg({
  elements,
  width = SKETCH_WIDTH,
  height = SKETCH_HEIGHT,
  selectedId,
  onResizeHandlePointerDown,
  onDeleteStamp,
  onPointerDown,
  onPointerMove,
  onPointerUp,
  onPointerLeave,
}: SketchSvgProps) {
  const cols = Math.ceil(width / GRID_CELL);
  const rows = Math.ceil(height / GRID_CELL);
  const selectedStamp = selectedId
    ? elements.find(
        (el): el is Extract<SketchElement, { type: 'stamp' }> =>
          el.id === selectedId && el.type === 'stamp',
      )
    : null;

  return (
    <svg
      viewBox={`0 0 ${width} ${height}`}
      className="block h-full w-full"
      preserveAspectRatio="none"
      style={{ touchAction: 'none', background: '#f5f2e8' }}
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={onPointerUp}
      onPointerLeave={onPointerLeave}
    >
      {/* Coordinate grid */}
      <g fontFamily="sans-serif">
        {Array.from({ length: cols }, (_, c) => (
          <g key={`c${c}`}>
            <line
              x1={c * GRID_CELL}
              y1={0}
              x2={c * GRID_CELL}
              y2={height}
              stroke="#cfcabb"
              strokeWidth={0.5}
            />
            <text x={c * GRID_CELL + 3} y={11} fontSize={10} fill="#8b8878">
              {columnLabel(c)}
            </text>
          </g>
        ))}
        {Array.from({ length: rows }, (_, r) => (
          <g key={`r${r}`}>
            <line
              x1={0}
              y1={r * GRID_CELL}
              x2={width}
              y2={r * GRID_CELL}
              stroke="#cfcabb"
              strokeWidth={0.5}
            />
            <text x={2} y={r * GRID_CELL + 12} fontSize={10} fill="#8b8878">
              {r + 1}
            </text>
          </g>
        ))}
      </g>

      {elements.map((element) =>
        element.type === 'stamp' ? (
          <g
            key={element.id}
            transform={`translate(${element.x} ${element.y}) scale(${element.scale})`}
            className={onPointerDown ? 'cursor-move' : undefined}
          >
            {TERRAIN_BY_KIND[element.terrain].paths.map((d, i) => (
              <path
                key={i}
                d={d}
                fill={TERRAIN_BY_KIND[element.terrain].color}
                stroke="rgba(0,0,0,0.25)"
                strokeWidth={1}
              />
            ))}
            {/* Label: terrain type + custom place name (also visible in AI renders). */}
            <text
              x={22}
              y={7}
              fontSize={13}
              fill="#5a574a"
              fontFamily="sans-serif"
              stroke="#f5f2e8"
              strokeWidth={3}
              paintOrder="stroke"
            >
              {stampLabelText(element)}
            </text>
          </g>
        ) : (
          <path
            key={element.id}
            d={element.points.map((p, i) => `${i === 0 ? 'M' : 'L'}${p[0]} ${p[1]}`).join(' ')}
            fill="none"
            stroke={TERRAIN_BY_KIND[element.terrain].color}
            strokeWidth={element.strokeWidth}
            strokeLinecap="round"
            strokeLinejoin="round"
            opacity={0.85}
          />
        ),
      )}

      {selectedStamp && (
        <g>
          <rect
            x={selectedStamp.x - 20 * selectedStamp.scale}
            y={selectedStamp.y - 20 * selectedStamp.scale}
            width={40 * selectedStamp.scale}
            height={40 * selectedStamp.scale}
            fill="none"
            stroke="#0ea5e9"
            strokeWidth={1.5}
            strokeDasharray="4 3"
          />
          {onResizeHandlePointerDown && (
            <circle
              cx={selectedStamp.x}
              cy={selectedStamp.y}
              r={5}
              fill="#0ea5e9"
              className="cursor-pointer"
              onPointerDown={(e) => {
                e.stopPropagation();
                onResizeHandlePointerDown(e, selectedStamp.id);
              }}
            />
          )}
        </g>
      )}

      {selectedStamp && onDeleteStamp && (
        <g
          data-testid="stamp-delete"
          className="cursor-pointer"
          onPointerDown={(e) => {
            e.stopPropagation();
            onDeleteStamp(selectedStamp.id);
          }}
        >
          <circle
            cx={selectedStamp.x + 20 * selectedStamp.scale}
            cy={selectedStamp.y - 20 * selectedStamp.scale}
            r={9}
            fill="#ef4444"
            stroke="#f5f2e8"
            strokeWidth={1.5}
          />
          <path
            d={`M${selectedStamp.x + 20 * selectedStamp.scale - 4} ${selectedStamp.y - 20 * selectedStamp.scale - 4} L${selectedStamp.x + 20 * selectedStamp.scale + 4} ${selectedStamp.y - 20 * selectedStamp.scale + 4} M${selectedStamp.x + 20 * selectedStamp.scale + 4} ${selectedStamp.y - 20 * selectedStamp.scale - 4} L${selectedStamp.x + 20 * selectedStamp.scale - 4} ${selectedStamp.y - 20 * selectedStamp.scale + 4}`}
            stroke="#fff"
            strokeWidth={2}
            strokeLinecap="round"
          />
        </g>
      )}
    </svg>
  );
});
