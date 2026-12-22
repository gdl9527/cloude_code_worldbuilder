package com.worldbuilder.placement;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.placement.PlacementDtos.PlacementDto;
import com.worldbuilder.placement.PlacementDtos.PutPlacementRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/worlds/{worldId}/characters/{characterId}/placement")
public class PlacementController {

    private final PlacementService placementService;

    public PlacementController(PlacementService placementService) {
        this.placementService = placementService;
    }

    @PutMapping
    public PlacementDto put(@AuthenticationPrincipal UserPrincipal principal,
                            @PathVariable long worldId,
                            @PathVariable long characterId,
                            @Valid @RequestBody PutPlacementRequest request) {
        return placementService.put(worldId, principal.getId(), characterId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable long worldId,
                       @PathVariable long characterId) {
        placementService.delete(worldId, principal.getId(), characterId);
    }
}
