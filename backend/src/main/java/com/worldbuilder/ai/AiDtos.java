package com.worldbuilder.ai;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** DTO records for AI image endpoints. */
public final class AiDtos {

    private AiDtos() {
    }

    public record GenerateImageRequest(
            @NotBlank @Size(max = 1000) String prompt,
            @Size(max = 200) String model,
            @Size(max = 1024) String encryptedKey) {
    }

    public record AiModelDto(String id, String name) {
    }

    public record AiModelsDto(List<AiModelDto> models, String defaultModel, boolean enabled) {
    }

    /** Whether this account has an encrypted key file in the local keystore. */
    public record AiSettingsDto(boolean hasSavedKey) {
    }

    /** RSA-OAEP encrypted (base64) API key produced with the public key from /api/ai/public-key. */
    public record UpdateAiSettingsRequest(
            @NotBlank @Size(max = 1024) String encryptedKey) {
    }

    public record AiPublicKeyDto(String publicKey) {
    }

    public record RenderMapRequest(
            @NotNull Long mapId,
            @Size(max = 1000) String prompt,
            @Size(max = 1024) String encryptedKey) {
    }
}
