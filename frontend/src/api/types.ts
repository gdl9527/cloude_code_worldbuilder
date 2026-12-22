/** Shared API types mirroring backend DTOs. */

export interface UserDto {
  id: number;
  email: string;
  displayName: string;
}

export interface WorldDto {
  id: number;
  name: string;
  description: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface MapDto {
  id: number;
  name: string;
  description: string | null;
  imageId: number | null;
  imageAspect: number | null;
  boardX: number;
  boardY: number;
  boardWidth: number;
  createdAt: string;
  updatedAt: string;
}

export interface PlacementDto {
  characterId: number;
  mapId: number;
  x: number;
  y: number;
}

export interface BoardCharacterDto {
  id: number;
  name: string;
  avatarId: number | null;
  summary: string | null;
  placement: PlacementDto | null;
  createdAt: string;
  updatedAt: string;
}

export interface BoardDto {
  world: WorldDto;
  maps: MapDto[];
  characters: BoardCharacterDto[];
}

export interface CharacterDto {
  id: number;
  name: string;
  avatarId: number | null;
  summary: string | null;
  detailsMd: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CharacterDetailDto extends CharacterDto {
  placement: PlacementDto | null;
}

export interface EventParticipantDto {
  characterId: number;
  name: string;
  avatarId: number | null;
  roleNote: string | null;
}

export interface EventDto {
  id: number;
  title: string;
  detailsMd: string | null;
  timeLabel: string;
  timeOrder: string;
  mapId: number | null;
  coverId: number | null;
  locationText: string | null;
  participants: EventParticipantDto[];
  createdAt: string;
  updatedAt: string;
}

export interface AiModelDto {
  id: string;
  name: string;
}

export interface AiModelsDto {
  models: AiModelDto[];
  defaultModel: string;
  enabled: boolean;
}

export interface TimelineEventDto {
  id: number;
  title: string;
  timeLabel: string;
  timeOrder: string;
  mapId: number | null;
  mapName: string | null;
  locationText: string | null;
  participants: { characterId: number; name: string; avatarId: number | null }[];
}

export interface EventSummaryDto {
  id: number;
  title: string;
  timeLabel: string;
  timeOrder: string;
}

export interface SearchResultDto {
  maps: MapDto[];
  characters: CharacterDto[];
  events: EventSummaryDto[];
}

export interface UploadDto {
  id: number;
  mime: string;
  byteSize: number;
  width: number | null;
  height: number | null;
}
