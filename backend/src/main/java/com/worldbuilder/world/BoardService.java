package com.worldbuilder.world;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.character.Character;
import com.worldbuilder.character.CharacterMapper;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.map.MapDtos.MapDto;
import com.worldbuilder.map.MapService;
import com.worldbuilder.placement.Placement;
import com.worldbuilder.placement.PlacementDtos.PlacementDto;
import com.worldbuilder.placement.PlacementMapper;
import com.worldbuilder.world.BoardDtos.BoardCharacterDto;
import com.worldbuilder.world.BoardDtos.BoardDto;
import com.worldbuilder.world.WorldDtos.WorldDto;

@Service
@Transactional(readOnly = true)
public class BoardService {

    private final WorldMapper worldMapper;
    private final MapMapper mapMapper;
    private final CharacterMapper characterMapper;
    private final PlacementMapper placementMapper;

    public BoardService(WorldMapper worldMapper, MapMapper mapMapper,
                        CharacterMapper characterMapper, PlacementMapper placementMapper) {
        this.worldMapper = worldMapper;
        this.mapMapper = mapMapper;
        this.characterMapper = characterMapper;
        this.placementMapper = placementMapper;
    }

    public BoardDto board(long worldId, long userId) {
        World world = worldMapper.findByIdAndUserId(worldId, userId)
                .orElseThrow(() -> new NotFoundException("世界不存在"));

        List<MapDto> maps = mapMapper.findAllByWorldId(worldId).stream()
                .map(m -> new MapDto(m.getId(), m.getName(), m.getMapStyle(), m.getDescription(),
                        m.getTerrainSeed(), MapService.splitTags(m.getTerrainTags()),
                        m.getSketchJson(), m.getImageId(), MapService.aspectOf(m),
                        m.getBoardX(), m.getBoardY(), m.getBoardWidth(),
                        m.getCreatedAt().toInstant(ZoneOffset.UTC), m.getUpdatedAt().toInstant(ZoneOffset.UTC)))
                .toList();

        List<Character> characters = characterMapper.findAllByWorldId(worldId);
        Map<Long, Placement> placementsByCharacter = placementMapper.findByCharacterIdIn(
                        characters.stream().map(Character::getId).toList()).stream()
                .collect(Collectors.toMap(Placement::getCharacterId, Function.identity()));

        List<BoardCharacterDto> characterDtos = characters.stream()
                .map(c -> {
                    Placement p = placementsByCharacter.get(c.getId());
                    PlacementDto placement = p != null
                            ? new PlacementDto(p.getCharacterId(), p.getMapId(), p.getX(), p.getY())
                            : null;
                    return new BoardCharacterDto(c.getId(), c.getName(), c.getAvatarId(), c.getSummary(),
                            placement,
                            c.getCreatedAt().toInstant(ZoneOffset.UTC), c.getUpdatedAt().toInstant(ZoneOffset.UTC));
                })
                .toList();

        return new BoardDto(new WorldDto(world.getId(), world.getName(), world.getDescription(),
                world.getCreatedAt().toInstant(ZoneOffset.UTC), world.getUpdatedAt().toInstant(ZoneOffset.UTC)),
                maps, characterDtos);
    }
}
