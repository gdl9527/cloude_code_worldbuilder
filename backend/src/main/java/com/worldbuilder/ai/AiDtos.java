package com.worldbuilder.ai;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** DTO records for AI image endpoints. */
public final class AiDtos {

    private AiDtos() {
    }

    public record GenerateImageRequest(
            @NotBlank @Size(max = 1000) String prompt,
            @Size(max = 200) String model) {
    }

    public record AiModelDto(String id, String name) {
    }

    public record AiModelsDto(List<AiModelDto> models, String defaultModel, boolean enabled) {
    }
}
