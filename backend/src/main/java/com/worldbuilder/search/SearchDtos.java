package com.worldbuilder.search;

import java.util.List;

import com.worldbuilder.character.CharacterDtos.CharacterDto;
import com.worldbuilder.event.EventDtos.EventSummaryDto;
import com.worldbuilder.map.MapDtos.MapDto;

/** DTO records for search endpoints. */
public final class SearchDtos {

    private SearchDtos() {
    }

    public record SearchResultDto(List<MapDto> maps, List<CharacterDto> characters, List<EventSummaryDto> events) {
    }
}
