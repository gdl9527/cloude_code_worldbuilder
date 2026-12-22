package com.worldbuilder.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO records for event and timeline endpoints. */
public final class EventDtos {

    private EventDtos() {
    }

    public record ParticipantRequest(
            @NotNull Long characterId,
            @Size(max = 500) String roleNote) {
    }

    public record CreateEventRequest(
            @NotBlank @Size(max = 200) String title,
            String detailsMd,
            @NotBlank @Size(max = 200) String timeLabel,
            @NotNull @Digits(integer = 14, fraction = 6) BigDecimal timeOrder,
            Long mapId,
            Long coverId,
            @Size(max = 500) String locationText,
            List<@Valid ParticipantRequest> participants) {
    }

    public record UpdateEventRequest(
            @Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*", message = "title 不能全为空白") String title,
            String detailsMd,
            @Size(min = 1, max = 200) String timeLabel,
            @Digits(integer = 14, fraction = 6) BigDecimal timeOrder,
            Long mapId,
            boolean clearMap,
            Long coverId,
            boolean clearCover,
            @Size(max = 500) String locationText,
            List<@Valid ParticipantRequest> participants) {
    }

    public record EventParticipantDto(Long characterId, String name, Long avatarId, String roleNote) {
    }

    /** timeOrder serializes as a plain string to avoid any floating-point precision loss. */
    public record EventDto(Long id, String title, String detailsMd, String timeLabel,
                           @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal timeOrder,
                           Long mapId, Long coverId, String locationText,
                           List<EventParticipantDto> participants,
                           Instant createdAt, Instant updatedAt) {
    }

    public record TimelineParticipantDto(Long characterId, String name, Long avatarId) {
    }

    public record TimelineEventDto(Long id, String title, String timeLabel, String timeOrder,
                                   Long mapId, String mapName, String locationText,
                                   List<TimelineParticipantDto> participants) {
    }

    public record EventSummaryDto(Long id, String title, String timeLabel, String timeOrder) {
    }

    public record NextTimeOrderDto(String timeOrder) {
    }

    /** Character relationship network derived from shared events. */
    public record RelationshipCharacterDto(Long characterId, String name, Long avatarId) {
    }

    public record RelationshipLinkDto(Long source, Long target, long weight) {
    }

    public record RelationshipsDto(List<RelationshipCharacterDto> characters,
                                   List<RelationshipLinkDto> links) {
    }
}
