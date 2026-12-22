package com.worldbuilder.world;

import java.time.Instant;
import java.util.List;

import com.worldbuilder.map.MapDtos.MapDto;
import com.worldbuilder.placement.PlacementDtos.PlacementDto;
import com.worldbuilder.world.WorldDtos.WorldDto;

/** DTO records for the world board endpoint. */
public final class BoardDtos {

    private BoardDtos() {
    }

    public record BoardCharacterDto(Long id, String name, Long avatarId, String summary,
                                    PlacementDto placement,
                                    Instant createdAt, Instant updatedAt) {
    }

    public record BoardDto(WorldDto world, List<MapDto> maps, List<BoardCharacterDto> characters) {
    }
}
