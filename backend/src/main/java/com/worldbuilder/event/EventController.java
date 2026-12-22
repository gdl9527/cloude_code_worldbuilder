package com.worldbuilder.event;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.event.EventDtos.CreateEventRequest;
import com.worldbuilder.event.EventDtos.EventDto;
import com.worldbuilder.event.EventDtos.NextTimeOrderDto;
import com.worldbuilder.event.EventDtos.TimelineEventDto;
import com.worldbuilder.event.EventDtos.UpdateEventRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/worlds/{worldId}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventDto create(@AuthenticationPrincipal UserPrincipal principal,
                           @PathVariable long worldId,
                           @Valid @RequestBody CreateEventRequest request) {
        return eventService.create(worldId, principal.getId(), request);
    }

    @GetMapping("/events/{id}")
    public EventDto get(@AuthenticationPrincipal UserPrincipal principal,
                        @PathVariable long id) {
        return eventService.get(id, principal.getId());
    }

    @PatchMapping("/events/{id}")
    public EventDto update(@AuthenticationPrincipal UserPrincipal principal,
                           @PathVariable long id,
                           @Valid @RequestBody UpdateEventRequest request) {
        return eventService.update(id, principal.getId(), request);
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable long id) {
        eventService.delete(id, principal.getId());
    }

    @GetMapping("/worlds/{worldId}/events/next-time-order")
    public NextTimeOrderDto nextTimeOrder(@AuthenticationPrincipal UserPrincipal principal,
                                          @PathVariable long worldId) {
        return eventService.nextTimeOrder(worldId, principal.getId());
    }

    @GetMapping("/worlds/{worldId}/timeline")
    public List<TimelineEventDto> timeline(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable long worldId,
                                           @RequestParam(required = false) Long characterId,
                                           @RequestParam(required = false) Long mapId) {
        return eventService.timeline(worldId, principal.getId(), characterId, mapId);
    }

    @GetMapping("/worlds/{worldId}/relationships")
    public com.worldbuilder.event.EventDtos.RelationshipsDto relationships(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable long worldId) {
        return eventService.relationships(worldId, principal.getId());
    }
}
