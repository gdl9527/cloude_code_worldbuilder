package com.worldbuilder.event;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EventParticipantMapper {

    int insertBatch(@Param("participants") List<EventParticipant> participants);

    int deleteByEventId(@Param("eventId") long eventId);

    List<EventParticipant> findByEventId(@Param("eventId") long eventId);

    List<EventParticipant> findByEventIdIn(@Param("eventIds") List<Long> eventIds);

    /** All character pairs that appear together in events of the world, with counts. */
    List<CooccurrenceRow> findCooccurrencePairs(@Param("worldId") long worldId);
}
