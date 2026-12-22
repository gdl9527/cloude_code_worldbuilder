package com.worldbuilder.placement;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** DTO records for placement endpoints. */
public final class PlacementDtos {

    private PlacementDtos() {
    }

    public record PutPlacementRequest(
            @NotNull Long mapId,
            @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal x,
            @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal y) {
    }

    public record PlacementDto(long characterId, long mapId, BigDecimal x, BigDecimal y) {
    }
}
