package com.worldbuilder.ai;

/** DTO records for the document import endpoint. */
public final class ImportDtos {

    private ImportDtos() {
    }

    public record ImportResultDto(Long worldId, String worldName,
                                  int maps, int characters, int events) {
    }
}
