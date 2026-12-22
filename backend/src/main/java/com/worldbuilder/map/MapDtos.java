package com.worldbuilder.map;

import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTO records for map endpoints. */
public final class MapDtos {

    private MapDtos() {
    }

    public record CreateMapRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 10000) String description,
            Long imageId,
            Double boardX,
            Double boardY,
            @DecimalMin("1") Double boardWidth) {
    }

    public record UpdateMapRequest(
            @Size(min = 1, max = 200) @jakarta.validation.constraints.Pattern(regexp = ".*\\S.*", message = "name 不能全为空白") String name,
            @Size(max = 10000) String description,
            Long imageId,
            boolean clearImage,
            Double boardX,
            Double boardY,
            @DecimalMin("1") Double boardWidth) {
    }

    /** imageAspect = imageHeight / imageWidth, null when the map has no image. */
    public record MapDto(Long id, String name, String description, Long imageId, Double imageAspect,
                         double boardX, double boardY, double boardWidth,
                         Instant createdAt, Instant updatedAt) {
    }
}
