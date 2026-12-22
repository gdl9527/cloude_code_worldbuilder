package com.worldbuilder.map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.map.MapDtos.CreateMapRequest;
import com.worldbuilder.map.MapDtos.MapDto;
import com.worldbuilder.map.MapDtos.UpdateMapRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class MapController {

    private final MapService mapService;

    public MapController(MapService mapService) {
        this.mapService = mapService;
    }

    @PostMapping("/worlds/{worldId}/maps")
    @ResponseStatus(HttpStatus.CREATED)
    public MapDto create(@AuthenticationPrincipal UserPrincipal principal,
                         @PathVariable long worldId,
                         @Valid @RequestBody CreateMapRequest request) {
        return mapService.create(worldId, principal.getId(), request);
    }

    @PatchMapping("/maps/{id}")
    public MapDto update(@AuthenticationPrincipal UserPrincipal principal,
                         @PathVariable long id,
                         @Valid @RequestBody UpdateMapRequest request) {
        return mapService.update(id, principal.getId(), request);
    }

    @DeleteMapping("/maps/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable long id) {
        mapService.delete(id, principal.getId());
    }
}
