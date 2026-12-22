package com.worldbuilder.placement;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PlacementMapper {

    /** Insert or (on duplicate character_id) move to a new map/position. */
    int upsert(Placement placement);

    int deleteByCharacterId(@Param("characterId") long characterId);

    Optional<Placement> findByCharacterId(@Param("characterId") long characterId);

    List<Placement> findByCharacterIdIn(@Param("characterIds") List<Long> characterIds);
}
