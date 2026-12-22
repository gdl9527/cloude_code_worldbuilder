package com.worldbuilder.event;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EventMapper {

    int insert(Event event);

    Optional<Event> findById(@Param("id") long id);

    int update(Event event);

    int deleteById(@Param("id") long id);

    /** Timeline events ordered by (time_order, id), optionally filtered. */
    List<Event> findTimeline(@Param("worldId") long worldId,
                             @Param("characterId") Long characterId,
                             @Param("mapId") Long mapId);

    BigDecimal nextTimeOrder(@Param("worldId") long worldId);

    List<Event> searchByWorldId(@Param("worldId") long worldId, @Param("pattern") String pattern);
}
