package com.worldbuilder.upload;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.worldbuilder.auth.UserPrincipal;
import com.worldbuilder.upload.UploadDtos.UploadDto;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {

    private final UploadService uploadService;

    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UploadDto upload(@AuthenticationPrincipal UserPrincipal principal,
                            @RequestParam("file") MultipartFile file) {
        return uploadService.store(principal.getId(), file);
    }

    @GetMapping("/{id}")
    public ResponseEntity<org.springframework.core.io.Resource> get(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable long id) {
        UploadService.ResourceWithType result = uploadService.load(id, principal.getId());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(result.mime()))
                .body(result.resource());
    }
}
