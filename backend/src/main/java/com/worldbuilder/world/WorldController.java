package com.worldbuilder.world;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.world.WorldDtos.CreateWorldRequest;
import com.worldbuilder.world.WorldDtos.UpdateWorldRequest;
import com.worldbuilder.world.WorldDtos.WorldDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/worlds")
public class WorldController {

    private final WorldService worldService;

    public WorldController(WorldService worldService) {
        this.worldService = worldService;
    }

    @GetMapping
    public List<WorldDto> list(@AuthenticationPrincipal UserPrincipal principal) {
        return worldService.list(principal.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorldDto create(@AuthenticationPrincipal UserPrincipal principal,
                           @Valid @RequestBody CreateWorldRequest request) {
        return worldService.create(principal.getId(), request);
    }

    @GetMapping("/{worldId}")
    public WorldDto get(@AuthenticationPrincipal UserPrincipal principal,
                        @PathVariable long worldId) {
        return worldService.get(worldId, principal.getId());
    }

    @PatchMapping("/{worldId}")
    public WorldDto update(@AuthenticationPrincipal UserPrincipal principal,
                           @PathVariable long worldId,
                           @Valid @RequestBody UpdateWorldRequest request) {
        return worldService.update(worldId, principal.getId(), request);
    }

    @DeleteMapping("/{worldId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable long worldId) {
        worldService.delete(worldId, principal.getId());
    }
}
