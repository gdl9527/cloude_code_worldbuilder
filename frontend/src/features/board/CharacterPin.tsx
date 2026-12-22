import { memo } from 'react';
import type { NodeProps } from '@xyflow/react';
import { imageUrl } from '../../api/hooks';
import type { BoardCharacterDto } from '../../api/types';

export interface CharacterPinData extends Record<string, unknown> {
  character: BoardCharacterDto;
}

const PALETTE = [
  'bg-sky-700',
  'bg-rose-700',
  'bg-amber-600',
  'bg-emerald-700',
  'bg-violet-700',
  'bg-cyan-700',
  'bg-orange-700',
  'bg-fuchsia-700',
];

function colorFor(id: number): string {
  return PALETTE[id % PALETTE.length];
}

/** A 40px avatar pin; the drag-handle is the whole pin. */
export const CharacterPin = memo(function CharacterPin({ data }: NodeProps) {
  const { character } = data as CharacterPinData;
  const src = imageUrl(character.avatarId);
  return (
    <div
      className="flex h-10 w-10 cursor-grab items-center justify-center overflow-hidden rounded-full border-2 border-zinc-900 ring-2 ring-zinc-200/80 shadow-md active:cursor-grabbing"
      title={character.name}
    >
      {src ? (
        <img src={src} alt={character.name} className="h-full w-full object-cover" draggable={false} />
      ) : (
        <span className={`flex h-full w-full items-center justify-center text-sm font-bold text-white ${colorFor(character.id)}`}>
          {character.name.charAt(0)}
        </span>
      )}
    </div>
  );
});
