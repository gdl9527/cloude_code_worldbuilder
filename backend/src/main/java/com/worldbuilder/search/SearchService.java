package com.worldbuilder.search;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.character.CharacterDtos.CharacterDto;
import com.worldbuilder.character.CharacterMapper;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.event.EventDtos.EventSummaryDto;
import com.worldbuilder.event.EventMapper;
import com.worldbuilder.map.MapDtos.MapDto;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.search.SearchDtos.SearchResultDto;
import com.worldbuilder.world.WorldMapper;

@Service
@Transactional(readOnly = true)
public class SearchService {

    private final WorldMapper worldMapper;
    private final MapMapper mapMapper;
    private final CharacterMapper characterMapper;
    private final EventMapper eventMapper;

    public SearchService(WorldMapper worldMapper, MapMapper mapMapper,
                         CharacterMapper characterMapper, EventMapper eventMapper) {
        this.worldMapper = worldMapper;
        this.mapMapper = mapMapper;
        this.characterMapper = characterMapper;
        this.eventMapper = eventMapper;
    }

    public SearchResultDto search(long worldId, long userId, String q) {
        if (!worldMapper.existsByIdAndUserId(worldId, userId)) {
            throw new NotFoundException("世界不存在");
        }
        String query = q == null ? "" : q.trim();
        if (query.isEmpty()) {
            return new SearchResultDto(List.of(), List.of(), List.of());
        }
        String pattern = "%" + escapeLike(query) + "%";

        List<MapDto> maps = mapMapper.searchByWorldId(worldId, pattern).stream()
                .map(m -> new MapDto(m.getId(), m.getName(), m.getMapStyle(), m.getDescription(),
                        m.getTerrainSeed(), com.worldbuilder.map.MapService.splitTags(m.getTerrainTags()),
                        m.getSketchJson(), m.getImageId(), null,
                        m.getBoardX(), m.getBoardY(), m.getBoardWidth(),
                        m.getCreatedAt().toInstant(ZoneOffset.UTC), m.getUpdatedAt().toInstant(ZoneOffset.UTC)))
                .toList();
        List<CharacterDto> characters = characterMapper.searchByWorldId(worldId, pattern).stream()
                .map(c -> new CharacterDto(c.getId(), c.getName(), c.getAvatarId(), c.getSummary(), c.getDetailsMd(),
                        c.getCreatedAt().toInstant(ZoneOffset.UTC), c.getUpdatedAt().toInstant(ZoneOffset.UTC)))
                .toList();
        List<EventSummaryDto> events = eventMapper.searchByWorldId(worldId, pattern).stream()
                .map(e -> new EventSummaryDto(e.getId(), e.getTitle(), e.getTimeLabel(), plain(e.getTimeOrder())))
                .toList();
        return new SearchResultDto(maps, characters, events);
    }

    /** Escapes LIKE wildcards so user input matches literally. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
