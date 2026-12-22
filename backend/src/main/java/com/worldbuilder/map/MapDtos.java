package com.worldbuilder.map;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO records for map endpoints. */
public final class MapDtos {

    private MapDtos() {
    }

    public static final int MAX_TAGS = 10;

    public record CreateMapRequest(
            @NotBlank @Size(max = 200) String name,
            @Pattern(regexp = "terrain|custom") String mapStyle,
            @Size(max = 10000) String description,
            Long terrainSeed,
            @Size(max = MAX_TAGS) List<@Size(max = 50) String> terrainTags,
            @Size(max = 200000) String sketchJson,
            Long imageId,
            Double boardX,
            Double boardY,
            @DecimalMin("1") Double boardWidth) {
    }

    public record UpdateMapRequest(
            @Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*", message = "name 不能全为空白") String name,
            @Pattern(regexp = "terrain|custom") String mapStyle,
            @Size(max = 10000) String description,
            Long terrainSeed,
            @Size(max = MAX_TAGS) List<@Size(max = 50) String> terrainTags,
            @Size(max = 200000) String sketchJson,
            Long imageId,
            boolean clearImage,
            Double boardX,
            Double boardY,
            @DecimalMin("1") Double boardWidth) {
    }

    public record MapDto(Long id, String name, String mapStyle, String description,
                         Long terrainSeed, List<String> terrainTags,
                         String sketchJson, Long imageId, Double imageAspect,
                         double boardX, double boardY, double boardWidth,
                         Instant createdAt, Instant updatedAt) {
    }
}
