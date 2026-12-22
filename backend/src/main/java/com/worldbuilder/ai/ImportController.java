package com.worldbuilder.ai;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.worldbuilder.ai.ImportDtos.ImportResultDto;
import com.worldbuilder.auth.UserPrincipal;

@RestController
@RequestMapping("/api/import")
public class ImportController {

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    /** file: txt/md/docx 设定文档; images: 可选多张图片; encryptedKey: 可选 RSA 加密的 Key。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResultDto importDocument(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestPart("file") MultipartFile file,
            @RequestPart(value = "images", required = false) List<MultipartFile> images,
            @RequestParam(value = "encryptedKey", required = false) String encryptedKey) {
        return importService.importDocument(principal.getId(), file, images, encryptedKey);
    }
}
