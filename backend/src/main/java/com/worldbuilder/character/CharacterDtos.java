package com.worldbuilder.character;

import java.time.Instant;

import com.worldbuilder.placement.PlacementDtos.PlacementDto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO records for character endpoints. */
public final class CharacterDtos {

    private CharacterDtos() {
    }

    public record CreateCharacterRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 1000) String summary,
            String detailsMd,
            Long avatarId) {
    }

    public record UpdateCharacterRequest(
            @Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*", message = "name 不能全为空白") String name,
            @Size(max = 1000) String summary,
            String detailsMd,
            Long avatarId,
            boolean clearAvatar) {
    }

    public record CharacterDto(Long id, String name, Long avatarId, String summary, String detailsMd,
                               Instant createdAt, Instant updatedAt) {
    }

    /** Character with its current placement (null when unplaced). */
    public record CharacterDetailDto(Long id, String name, Long avatarId, String summary, String detailsMd,
                                     PlacementDto placement,
                                     Instant createdAt, Instant updatedAt) {
    }
}
