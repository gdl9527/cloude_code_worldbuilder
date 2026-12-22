package com.worldbuilder.placement;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.character.CharacterMapper;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.placement.PlacementDtos.PlacementDto;
import com.worldbuilder.placement.PlacementDtos.PutPlacementRequest;
import com.worldbuilder.world.WorldMapper;

@Service
@Transactional
public class PlacementService {

    private final PlacementMapper placementMapper;
    private final CharacterMapper characterMapper;
    private final MapMapper mapMapper;
    private final WorldMapper worldMapper;
    private final Clock clock;

    public PlacementService(PlacementMapper placementMapper, CharacterMapper characterMapper,
                            MapMapper mapMapper, WorldMapper worldMapper, Clock clock) {
        this.placementMapper = placementMapper;
        this.characterMapper = characterMapper;
        this.mapMapper = mapMapper;
        this.worldMapper = worldMapper;
        this.clock = clock;
    }

    /** Places a character on a map; re-placing moves the single placement. */
    public PlacementDto put(long worldId, long userId, long characterId, PutPlacementRequest request) {
        requireWorld(worldId, userId);
        characterMapper.findByIdAndWorldId(characterId, worldId)
                .orElseThrow(() -> new NotFoundException("人物不存在"));
        mapMapper.findByIdAndWorldId(request.mapId(), worldId)
                .orElseThrow(() -> new NotFoundException("地图不存在"));

        Placement placement = new Placement();
        placement.setCharacterId(characterId);
        placement.setMapId(request.mapId());
        placement.setX(request.x());
        placement.setY(request.y());
        LocalDateTime now = LocalDateTime.now(clock);
        placement.setCreatedAt(now);
        placement.setUpdatedAt(now);
        placementMapper.upsert(placement);
        return new PlacementDto(characterId, request.mapId(), request.x(), request.y());
    }

    /** Removes the placement; idempotent. */
    public void delete(long worldId, long userId, long characterId) {
        requireWorld(worldId, userId);
        characterMapper.findByIdAndWorldId(characterId, worldId)
                .orElseThrow(() -> new NotFoundException("人物不存在"));
        placementMapper.deleteByCharacterId(characterId);
    }

    private void requireWorld(long worldId, long userId) {
        if (!worldMapper.existsByIdAndUserId(worldId, userId)) {
            throw new NotFoundException("世界不存在");
        }
    }
}
