package com.worldbuilder.world;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO records for world endpoints. */
public final class WorldDtos {

    private WorldDtos() {
    }

    public record CreateWorldRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 10000) String description) {
    }

    public record UpdateWorldRequest(
            @Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*", message = "name 不能全为空白") String name,
            @Size(max = 10000) String description) {
    }

    public record WorldDto(Long id, String name, String description, Instant createdAt, Instant updatedAt) {
    }
}
