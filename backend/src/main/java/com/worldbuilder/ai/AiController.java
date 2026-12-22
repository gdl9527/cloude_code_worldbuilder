package com.worldbuilder.ai;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.ai.AiDtos.AiModelsDto;
import com.worldbuilder.ai.AiDtos.AiPublicKeyDto;
import com.worldbuilder.ai.AiDtos.AiSettingsDto;
import com.worldbuilder.ai.AiDtos.GenerateImageRequest;
import com.worldbuilder.ai.AiDtos.UpdateAiSettingsRequest;
import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.upload.UploadDtos.UploadDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiImageService aiImageService;
    private final MapRenderService mapRenderService;

    public AiController(AiImageService aiImageService, MapRenderService mapRenderService) {
        this.aiImageService = aiImageService;
        this.mapRenderService = mapRenderService;
    }

    /** RSA public key the SPA uses to encrypt API keys before sending them. */
    @GetMapping("/public-key")
    public AiPublicKeyDto publicKey() {
        return new AiPublicKeyDto(aiImageService.publicKeyBase64());
    }

    @GetMapping("/models")
    public AiModelsDto models(@AuthenticationPrincipal UserPrincipal principal) {
        return aiImageService.models(principal.getId());
    }

    @GetMapping("/settings")
    public AiSettingsDto settings(@AuthenticationPrincipal UserPrincipal principal) {
        return aiImageService.settings(principal.getId());
    }

    @PutMapping("/settings")
    public AiSettingsDto updateSettings(@AuthenticationPrincipal UserPrincipal principal,
                                        @Valid @RequestBody UpdateAiSettingsRequest request) {
        return aiImageService.updateSettings(principal.getId(), request.encryptedKey());
    }

    @DeleteMapping("/settings")
    public AiSettingsDto clearSettings(@AuthenticationPrincipal UserPrincipal principal) {
        return aiImageService.clearSettings(principal.getId());
    }

    @PostMapping("/images")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadDto generate(@AuthenticationPrincipal UserPrincipal principal,
                              @Valid @RequestBody GenerateImageRequest request) {
        return aiImageService.generate(principal.getId(), request);
    }

    @PostMapping("/render-map")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadDto renderMap(@AuthenticationPrincipal UserPrincipal principal,
                               @Valid @RequestBody com.worldbuilder.ai.AiDtos.RenderMapRequest request) {
        return mapRenderService.render(principal.getId(), request.mapId(), request.prompt(),
                request.encryptedKey());
    }
}
