package com.worldbuilder.ai;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.worldbuilder.ai.AiDtos.AiModelsDto;
import com.worldbuilder.ai.AiDtos.GenerateImageRequest;
import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.upload.UploadDtos.UploadDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiImageService aiImageService;

    public AiController(AiImageService aiImageService) {
        this.aiImageService = aiImageService;
    }

    @GetMapping("/models")
    public AiModelsDto models() {
        return aiImageService.models();
    }

    @PostMapping("/images")
    @ResponseStatus(HttpStatus.CREATED)
    public UploadDto generate(@AuthenticationPrincipal UserPrincipal principal,
                              @Valid @RequestBody GenerateImageRequest request) {
        return aiImageService.generate(principal.getId(), request);
    }
}
