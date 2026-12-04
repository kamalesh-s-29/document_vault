package com.develoer.document_vault.dto;

import com.develoer.document_vault.repository.FileRepository.StoredFile;
import com.develoer.document_vault.util.TimeUtil;

import java.time.Instant;

public record FileResponse(long id, String name, String contentType, long sizeBytes, Instant createdAt) {

    public static FileResponse from(StoredFile f) {
        return new FileResponse(f.id(), f.originalName(), f.contentType(), f.sizeBytes(),
                TimeUtil.toInstant(f.createdAt()));
    }
}
