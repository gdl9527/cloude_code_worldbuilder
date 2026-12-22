package com.worldbuilder.upload;

/** DTO records for upload endpoints. */
public final class UploadDtos {

    private UploadDtos() {
    }

    public record UploadDto(Long id, String mime, long byteSize, Integer width, Integer height) {
    }
}
