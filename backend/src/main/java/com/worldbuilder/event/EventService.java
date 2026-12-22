package com.worldbuilder.event;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.worldbuilder.character.Character;
import com.worldbuilder.character.CharacterMapper;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.event.EventDtos.CreateEventRequest;
import com.worldbuilder.event.EventDtos.EventDto;
import com.worldbuilder.event.EventDtos.EventParticipantDto;
import com.worldbuilder.event.EventDtos.NextTimeOrderDto;
import com.worldbuilder.event.EventDtos.ParticipantRequest;
import com.worldbuilder.event.EventDtos.RelationshipCharacterDto;
import com.worldbuilder.event.EventDtos.RelationshipLinkDto;
import com.worldbuilder.event.EventDtos.RelationshipsDto;
import com.worldbuilder.event.EventDtos.TimelineEventDto;
import com.worldbuilder.event.EventDtos.TimelineParticipantDto;
import com.worldbuilder.event.EventDtos.UpdateEventRequest;
import com.worldbuilder.map.MapMapper;
import com.worldbuilder.upload.UploadMapper;
import com.worldbuilder.world.WorldMapper;

@Service
@Transactional
public class EventService {

    private final EventMapper eventMapper;
    private final EventParticipantMapper participantMapper;
    private final CharacterMapper characterMapper;
    private final MapMapper mapMapper;
    private final UploadMapper uploadMapper;
    private final WorldMapper worldMapper;
    private final Clock clock;

    public EventService(EventMapper eventMapper, EventParticipantMapper participantMapper,
                        CharacterMapper characterMapper, MapMapper mapMapper,
                        UploadMapper uploadMapper, WorldMapper worldMapper, Clock clock) {
        this.eventMapper = eventMapper;
        this.participantMapper = participantMapper;
        this.characterMapper = characterMapper;
        this.mapMapper = mapMapper;
        this.uploadMapper = uploadMapper;
        this.worldMapper = worldMapper;
        this.clock = clock;
    }

    public EventDto create(long worldId, long userId, CreateEventRequest request) {
        requireWorld(worldId, userId);
        Event event = new Event();
        event.setWorldId(worldId);
        event.setTitle(request.title().trim());
        event.setDetailsMd(request.detailsMd());
        event.setTimeLabel(request.timeLabel().trim());
        event.setTimeOrder(request.timeOrder());
        event.setMapId(requireMapInWorld(request.mapId(), worldId));
        event.setCoverId(requireOwnImage(request.coverId(), userId));
        event.setLocationText(request.locationText());
        LocalDateTime now = LocalDateTime.now(clock);
        event.setCreatedAt(now);
        event.setUpdatedAt(now);
        eventMapper.insert(event);

        List<Character> characters = resolveParticipants(worldId, request.participants());
        insertParticipants(event.getId(), request.participants());
        return toDto(event, characters);
    }

    public EventDto get(long id, long userId) {
        Event event = requireEvent(id, userId);
        return toDto(event, participantsWithCharacters(event.getId(), event.getWorldId()));
    }

    public EventDto update(long id, long userId, UpdateEventRequest request) {
        Event event = requireEvent(id, userId);
        if (request.title() != null) {
            event.setTitle(request.title().trim());
        }
        if (request.detailsMd() != null) {
            event.setDetailsMd(request.detailsMd());
        }
        if (request.timeLabel() != null) {
            event.setTimeLabel(request.timeLabel().trim());
        }
        if (request.timeOrder() != null) {
            event.setTimeOrder(request.timeOrder());
        }
        if (request.clearMap()) {
            event.setMapId(null);
        } else if (request.mapId() != null) {
            event.setMapId(requireMapInWorld(request.mapId(), event.getWorldId()));
        }
        if (request.clearCover()) {
            event.setCoverId(null);
        } else if (request.coverId() != null) {
            event.setCoverId(requireOwnImage(request.coverId(), userId));
        }
        if (request.locationText() != null) {
            event.setLocationText(request.locationText());
        }
        event.setUpdatedAt(LocalDateTime.now(clock));
        eventMapper.update(event);

        List<Character> characters;
        if (request.participants() != null) {
            participantMapper.deleteByEventId(id);
            insertParticipants(id, request.participants());
            characters = resolveParticipants(event.getWorldId(), request.participants());
        } else {
            characters = participantsWithCharacters(id, event.getWorldId());
        }
        return toDto(event, characters);
    }

    public void delete(long id, long userId) {
        requireEvent(id, userId);
        eventMapper.deleteById(id);
    }

    public NextTimeOrderDto nextTimeOrder(long worldId, long userId) {
        requireWorld(worldId, userId);
        BigDecimal next = eventMapper.nextTimeOrder(worldId);
        return new NextTimeOrderDto(plain(next));
    }

    @Transactional(readOnly = true)
    public List<TimelineEventDto> timeline(long worldId, long userId, Long characterId, Long mapId) {
        requireWorld(worldId, userId);
        List<Event> events = eventMapper.findTimeline(worldId, characterId, mapId);
        if (events.isEmpty()) {
            return List.of();
        }
        Map<Long, String> mapNames = mapMapper.findAllByWorldId(worldId).stream()
                .collect(Collectors.toMap(com.worldbuilder.map.Map::getId, com.worldbuilder.map.Map::getName));

        List<Long> eventIds = events.stream().map(Event::getId).toList();
        List<EventParticipant> rows = participantMapper.findByEventIdIn(eventIds);
        Map<Long, Character> characters = characterMapper.findAllByIdInAndWorldId(
                        rows.stream().map(EventParticipant::getCharacterId).distinct().toList(), worldId).stream()
                .collect(Collectors.toMap(Character::getId, Function.identity(), (a, b) -> a));
        Map<Long, List<EventParticipant>> byEvent = rows.stream()
                .collect(Collectors.groupingBy(EventParticipant::getEventId));

        return events.stream()
                .map(event -> {
                    List<TimelineParticipantDto> participants = byEvent.getOrDefault(event.getId(), List.of()).stream()
                            .map(p -> {
                                Character c = characters.get(p.getCharacterId());
                                return c != null
                                        ? new TimelineParticipantDto(c.getId(), c.getName(), c.getAvatarId())
                                        : null;
                            })
                            .filter(p -> p != null)
                            .toList();
                    return new TimelineEventDto(event.getId(), event.getTitle(), event.getTimeLabel(),
                            plain(event.getTimeOrder()), event.getMapId(),
                            event.getMapId() != null ? mapNames.get(event.getMapId()) : null,
                            event.getLocationText(), participants);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public RelationshipsDto relationships(long worldId, long userId) {
        requireWorld(worldId, userId);
        List<RelationshipCharacterDto> characters = characterMapper.findAllByWorldId(worldId).stream()
                .map(c -> new RelationshipCharacterDto(c.getId(), c.getName(), c.getAvatarId()))
                .toList();
        List<RelationshipLinkDto> links = participantMapper.findCooccurrencePairs(worldId).stream()
                .map(row -> new RelationshipLinkDto(row.getSource(), row.getTarget(), row.getWeight()))
                .toList();
        return new RelationshipsDto(characters, links);
    }

    private Event requireEvent(long id, long userId) {
        Event event = eventMapper.findById(id)
                .orElseThrow(() -> new NotFoundException("事件不存在"));
        requireWorld(event.getWorldId(), userId);
        return event;
    }

    private Long requireOwnImage(Long imageId, long userId) {
        if (imageId == null) {
            return null;
        }
        return uploadMapper.findByIdAndUserId(imageId, userId)
                .map(upload -> upload.getId())
                .orElseThrow(() -> new NotFoundException("图片不存在"));
    }

    private Long requireMapInWorld(Long mapId, long worldId) {
        if (mapId == null) {
            return null;
        }
        return mapMapper.findByIdAndWorldId(mapId, worldId)
                .map(com.worldbuilder.map.Map::getId)
                .orElseThrow(() -> new NotFoundException("地图不存在"));
    }

    private void requireWorld(long worldId, long userId) {
        if (!worldMapper.existsByIdAndUserId(worldId, userId)) {
            throw new NotFoundException("世界不存在");
        }
    }

    /** Validates that every participant character belongs to the world; returns them in id order. */
    private List<Character> resolveParticipants(long worldId, List<ParticipantRequest> participants) {
        if (participants == null || participants.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = participants.stream()
                .map(ParticipantRequest::characterId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<Character> characters = characterMapper.findAllByIdInAndWorldId(new ArrayList<>(ids), worldId);
        if (characters.size() != ids.size()) {
            throw new NotFoundException("参与人物不存在");
        }
        return characters;
    }

    private void insertParticipants(long eventId, List<ParticipantRequest> participants) {
        if (participants == null || participants.isEmpty()) {
            return;
        }
        List<EventParticipant> rows = participants.stream()
                .map(p -> new EventParticipant(eventId, p.characterId(), p.roleNote()))
                .toList();
        participantMapper.insertBatch(rows);
    }

    private List<Character> participantsWithCharacters(long eventId, long worldId) {
        List<EventParticipant> rows = participantMapper.findByEventId(eventId);
        if (rows.isEmpty()) {
            return List.of();
        }
        return characterMapper.findAllByIdInAndWorldId(
                        rows.stream().map(EventParticipant::getCharacterId).toList(), worldId);
    }

    private EventDto toDto(Event event, List<Character> characters) {
        // Preserve the request's participant order by matching against the request order's
        // character id list; characters are ordered by id, so rebuild by the row order.
        Map<Long, Character> byId = characters.stream()
                .collect(Collectors.toMap(Character::getId, Function.identity(), (a, b) -> a));
        List<EventParticipant> rows = participantMapper.findByEventId(event.getId());
        List<EventParticipantDto> participants = rows.stream()
                .map(row -> {
                    Character c = byId.get(row.getCharacterId());
                    return c != null
                            ? new EventParticipantDto(c.getId(), c.getName(), c.getAvatarId(), row.getRoleNote())
                            : null;
                })
                .filter(p -> p != null)
                .toList();
        return new EventDto(event.getId(), event.getTitle(), event.getDetailsMd(), event.getTimeLabel(),
                event.getTimeOrder(), event.getMapId(), event.getCoverId(), event.getLocationText(), participants,
                event.getCreatedAt().toInstant(ZoneOffset.UTC), event.getUpdatedAt().toInstant(ZoneOffset.UTC));
    }

    /** Strips trailing zeros so "2.000000" becomes "2"; used for display and sorting keys. */
    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
