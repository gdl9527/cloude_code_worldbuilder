import {
  Background,
  Controls,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
  type Node,
  type NodeChange,
  type NodeMouseHandler,
  type NodeTypes,
} from '@xyflow/react';
import {
  forwardRef,
  useEffect,
  useImperativeHandle,
  useMemo,
  useRef,
  useState,
  type DragEvent as ReactDragEvent,
} from 'react';
import { createPortal } from 'react-dom';
import { useNavigate } from 'react-router-dom';
import type { BoardCharacterDto, BoardDto, PlacementDto } from '../../api/types';
import { gridCoordinateOf } from '../editor/sketchLogic';
import {
  centerToNodePosition,
  clampNormalized,
  findMapAtPoint,
  flowPointToNormalized,
  mapHeight,
  nodePositionToCenter,
  PIN_RADIUS,
} from './boardGeometry';
import { CharacterPin } from './CharacterPin';
import { MapNode } from './MapNode';

const nodeTypes: NodeTypes = { map: MapNode, character: CharacterPin };

const CHARACTER_DRAG_MIME = 'application/x-worldbuilder-character';

export interface CanvasHandle {
  focusMap: (mapId: number) => void;
  focusCharacter: (characterId: number) => void;
}

interface HoverState {
  character: BoardCharacterDto;
  clientX: number;
  clientY: number;
}

interface WorldCanvasProps {
  board: BoardDto;
  onMoveMap: (mapId: number, boardX: number, boardY: number) => Promise<void>;
  onResizeMap: (mapId: number, boardWidth: number) => Promise<void>;
  onPlaceCharacter: (
    characterId: number,
    mapId: number,
    x: number,
    y: number,
    previous: PlacementDto | null,
  ) => Promise<void>;
  onDropError: (message: string) => void;
  onToast: (message: string, undo?: () => void) => void;
}

interface NodeDatum {
  [key: string]: unknown;
  mapId?: number;
  name?: string;
  terrainSeed?: number;
  terrainTags?: string[];
  width?: number;
  height?: number;
  character?: BoardCharacterDto;
  mapStyle?: 'terrain' | 'custom';
  sketchJson?: string | null;
  imageId?: number | null;
  onResize?: (width: number) => void;
  onResizeEnd?: (width: number) => void;
}

function buildNodes(
  board: BoardDto,
  overrides: Record<string, { x: number; y: number }>,
  widthOverrides: Record<string, number>,
  resizeHandlers: {
    onResize: (mapId: number, width: number) => void;
    onResizeEnd: (mapId: number, width: number) => void;
  },
): Node[] {
  const mapNodes: Node[] = board.maps.map((m) => {
    const mapWidth = widthOverrides[`map-${m.id}`] ?? m.boardWidth;
    const height = mapHeight(mapWidth, null);
    const position = overrides[`map-${m.id}`] ?? { x: m.boardX, y: m.boardY };
    const data: NodeDatum = {
      mapId: m.id,
      name: m.name,
      mapStyle: m.mapStyle,
      sketchJson: m.sketchJson,
      imageId: m.imageId,
      terrainSeed: m.terrainSeed,
      terrainTags: m.terrainTags,
      width: mapWidth,
      height,
      onResize: (width: number) => resizeHandlers.onResize(m.id, width),
      onResizeEnd: (width: number) => resizeHandlers.onResizeEnd(m.id, width),
    };
    return {
      id: `map-${m.id}`,
      type: 'map',
      position,
      dragHandle: '.map-drag-handle',
      data,
      style: { width: mapWidth, height },
      zIndex: 0,
    };
  });

  const pinNodes: Node[] = board.characters
    .filter((c) => c.placement != null)
    .map((c): Node | null => {
      const map = board.maps.find((m) => m.id === c.placement!.mapId);
      if (!map) return null;
      const mapWidth = widthOverrides[`map-${map.id}`] ?? map.boardWidth;
      const height = mapHeight(mapWidth, null);
      const position =
        overrides[`pin-${c.id}`] ??
        centerToNodePosition(c.placement!.x, c.placement!.y, mapWidth, height);
      const data: NodeDatum = { character: c };
      return {
        id: `pin-${c.id}`,
        type: 'character',
        parentId: `map-${map.id}`,
        extent: 'parent' as const,
        position,
        data,
        style: { width: PIN_RADIUS * 2, height: PIN_RADIUS * 2 },
        zIndex: 10,
      };
    })
    .filter((n): n is Node => n != null);

  return [...mapNodes, ...pinNodes];
}

const CanvasInner = forwardRef<CanvasHandle, WorldCanvasProps>(function CanvasInner(props, ref) {
  const { board, onMoveMap, onResizeMap, onPlaceCharacter, onDropError, onToast } = props;
  const navigate = useNavigate();
  const { screenToFlowPosition, getNode, setCenter, getZoom, fitView } = useReactFlow();
  const [overrides, setOverrides] = useState<Record<string, { x: number; y: number }>>({});
  const [widthOverrides, setWidthOverrides] = useState<Record<string, number>>({});
  const [hover, setHover] = useState<HoverState | null>(null);
  const draggingId = useRef<string | null>(null);
  const resizingId = useRef<string | null>(null);
  const dragEndedAt = useRef(0);
  const hoverTimer = useRef<number | null>(null);
  const worldId = board.world.id;

  const resizeHandlers = {
    onResize: (mapId: number, width: number) => {
      resizingId.current = `map-${mapId}`;
      setWidthOverrides((prev) => ({ ...prev, [`map-${mapId}`]: width }));
    },
    onResizeEnd: (mapId: number, width: number) => {
      resizingId.current = null;
      void onResizeMap(mapId, width).catch(() => {
        setWidthOverrides((prev) => {
          const next = { ...prev };
          delete next[`map-${mapId}`];
          return next;
        });
        onToast('保存地图大小失败');
      });
    },
  };

  const nodes = useMemo(
    () => buildNodes(board, overrides, widthOverrides, resizeHandlers),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [board, overrides, widthOverrides],
  );

  // When board data refreshes, drop stale overrides (but never while dragging).
  useEffect(() => {
    setOverrides((prev) => {
      const next: Record<string, { x: number; y: number }> = {};
      for (const [id, pos] of Object.entries(prev)) {
        if (id === draggingId.current) next[id] = pos;
      }
      return next;
    });
    setWidthOverrides((prev) => {
      const next: Record<string, number> = {};
      for (const [id, width] of Object.entries(prev)) {
        if (id === resizingId.current) next[id] = width;
      }
      return next;
    });
  }, [board]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void fitView({ padding: 0.15, duration: 300 });
    }, 50);
    return () => window.clearTimeout(timer);
    // Fit once per world id, not on every board refresh.
    // The board object is intentionally excluded; worldId identifies the world.
  }, [worldId, fitView]);

  // When a map is created or deleted, re-fit so the new tile is actually visible
  // (new maps cascade to the right of the rightmost tile and could be off-screen).
  const mapCountRef = useRef(board.maps.length);
  useEffect(() => {
    if (board.maps.length !== mapCountRef.current) {
      mapCountRef.current = board.maps.length;
      const timer = window.setTimeout(() => {
        void fitView({ padding: 0.15, duration: 300 });
      }, 80);
      return () => window.clearTimeout(timer);
    }
  }, [board.maps.length, fitView]);

  useImperativeHandle(ref, () => ({
    focusMap(mapId: number) {
      const node = getNode(`map-${mapId}`);
      if (!node) return;
      const width = (node.style?.width as number | undefined) ?? 800;
      const height = (node.style?.height as number | undefined) ?? 400;
      void setCenter(node.position.x + width / 2, node.position.y + height / 2, {
        zoom: getZoom(),
        duration: 400,
      });
    },
    focusCharacter(characterId: number) {
      const node = getNode(`pin-${characterId}`);
      if (!node) return;
      void setCenter(node.position.x, node.position.y, { zoom: Math.max(getZoom(), 1), duration: 400 });
    },
  }));

  function onNodesChange(changes: NodeChange[]) {
    for (const change of changes) {
      if (change.type === 'position' && change.position) {
        setOverrides((prev) => ({ ...prev, [change.id]: change.position! }));
      }
    }
  }

  function clearHoverSoon() {
    if (hoverTimer.current != null) window.clearTimeout(hoverTimer.current);
    hoverTimer.current = window.setTimeout(() => setHover(null), 150);
  }

  function keepHover() {
    if (hoverTimer.current != null) window.clearTimeout(hoverTimer.current);
  }

  function onNodeDragStart(_event: MouseEvent | TouchEvent, node: Node) {
    draggingId.current = node.id;
    setHover(null);
  }

  function onNodeDragStop(_event: MouseEvent | TouchEvent, node: Node) {
    draggingId.current = null;
    dragEndedAt.current = Date.now();
    const position = node.position;
    void (async () => {
      if (node.type === 'map' && node.data.mapId != null) {
        try {
          await onMoveMap(node.data.mapId as number, position.x, position.y);
        } catch {
          setOverrides((prev) => {
            const next = { ...prev };
            delete next[node.id];
            return next;
          });
          onToast('保存地图位置失败');
        }
        return;
      }
      if (node.type === 'character') {
        const character = (node.data as NodeDatum).character!;
        const map = board.maps.find((m) => m.id === character.placement?.mapId);
        if (!map) return;
        const height = mapHeight(map.boardWidth, null);
        const { nx, ny } = clampNormalized(
          nodePositionToCenter(position.x, position.y, map.boardWidth, height),
        );
        try {
          await onPlaceCharacter(character.id, map.id, nx, ny, character.placement);
        } catch {
          setOverrides((prev) => {
            const next = { ...prev };
            delete next[node.id];
            return next;
          });
          onToast('保存位置失败');
        }
      }
    })();
  }

  const onNodeClick: NodeMouseHandler = (_event, node) => {
    if (Date.now() - dragEndedAt.current < 250) return; // drag just ended; skip navigation
    if (node.type === 'character') {
      const character = (node.data as NodeDatum).character!;
      navigate(`/worlds/${worldId}/characters/${character.id}`);
    }
  };

  const onNodeMouseEnter: NodeMouseHandler = (event, node) => {
    if (node.type !== 'character') return;
    keepHover();
    const character = (node.data as NodeDatum).character!;
    setHover({ character, clientX: event.clientX, clientY: event.clientY });
  };

  function onDrop(event: ReactDragEvent<HTMLDivElement>) {
    event.preventDefault();
    const raw = event.dataTransfer.getData(CHARACTER_DRAG_MIME);
    if (!raw) return;
    const { id: characterId, name } = JSON.parse(raw) as { id: number; name: string };
    const character = board.characters.find((c) => c.id === characterId);
    if (!character) return;

    const flowPoint = screenToFlowPosition({ x: event.clientX, y: event.clientY });
    const rects = board.maps.map((m) => {
      const position = overrides[`map-${m.id}`] ?? { x: m.boardX, y: m.boardY };
      return {
        x: position.x,
        y: position.y,
        width: m.boardWidth,
        height: mapHeight(m.boardWidth, null),
      };
    });
    const index = findMapAtPoint(flowPoint, rects);
    if (index == null) {
      onDropError('请拖到地图板块上');
      return;
    }
    const map = board.maps[index];
    const normalized = flowPointToNormalized(flowPoint, rects[index]);
    if (!normalized) return;
    const { nx, ny } = clampNormalized(normalized);
    const previous = character.placement;
    void onPlaceCharacter(characterId, map.id, nx, ny, previous)
      .then(() => {
        if (previous == null) {
          onToast(`已把 ${name} 放到「${map.name}」`);
        } else if (previous.mapId !== map.id) {
          const fromMap = board.maps.find((m) => m.id === previous.mapId)?.name ?? '原地图';
          onToast(`已把 ${name} 从「${fromMap}」移到「${map.name}」`, () => {
            void onPlaceCharacter(characterId, previous.mapId, previous.x, previous.y, previous);
          });
        }
      })
      .catch(() => onToast('放置失败'));
  }

  const mapName = hover
    ? (board.maps.find((m) => m.id === hover.character.placement?.mapId)?.name ?? null)
    : null;
  const hoverCoord = hover?.character.placement
    ? (() => {
        const m = board.maps.find((map) => map.id === hover.character.placement!.mapId);
        if (!m) return null;
        const x = hover.character.placement!.x * m.boardWidth;
        const y = hover.character.placement!.y * mapHeight(m.boardWidth, null);
        return gridCoordinateOf(x, y);
      })()
    : null;

  return (
    <div
      className="h-full w-full"
      onDragOver={(event) => {
        event.preventDefault();
        event.dataTransfer.dropEffect = 'move';
      }}
      onDrop={onDrop}
    >
      <ReactFlow
        nodes={nodes}
        edges={[]}
        nodeTypes={nodeTypes}
        onNodesChange={onNodesChange}
        onNodeDragStart={onNodeDragStart}
        onNodeDragStop={onNodeDragStop}
        onNodeClick={onNodeClick}
        onNodeMouseEnter={onNodeMouseEnter}
        onNodeMouseLeave={clearHoverSoon}
        minZoom={0.1}
        maxZoom={4}
        fitView
      >
        <Background gap={24} color="#27272a" />
        <Controls position="bottom-left" />
      </ReactFlow>

      {hover &&
        createPortal(
          <div
            className="fixed z-[100] w-56 rounded-lg border border-zinc-700 bg-zinc-900 p-3 shadow-xl"
            style={{
              left: Math.min(hover.clientX + 16, window.innerWidth - 240),
              top: Math.min(hover.clientY + 16, window.innerHeight - 140),
            }}
            onMouseEnter={keepHover}
            onMouseLeave={() => setHover(null)}
          >
            <div className="flex items-center gap-2">
              <span className="text-sm font-semibold text-zinc-100">{hover.character.name}</span>
              {mapName && (
                <span className="text-xs text-zinc-500">
                  @ {mapName}
                  {hoverCoord ? ` · ${hoverCoord}` : ''}
                </span>
              )}
            </div>
            {hover.character.summary && (
              <p className="mt-1 line-clamp-2 text-xs text-zinc-400">{hover.character.summary}</p>
            )}
            <button
              className="mt-2 text-xs text-sky-400 hover:underline cursor-pointer"
              onClick={() => navigate(`/worlds/${worldId}/characters/${hover.character.id}`)}
            >
              编辑人物 →
            </button>
          </div>,
          document.body,
        )}
    </div>
  );
});

export const WorldCanvas = forwardRef<CanvasHandle, WorldCanvasProps>(function WorldCanvas(
  props,
  ref,
) {
  return (
    <ReactFlowProvider>
      <CanvasInner {...props} ref={ref} />
    </ReactFlowProvider>
  );
});
