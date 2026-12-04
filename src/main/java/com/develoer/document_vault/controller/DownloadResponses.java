package com.develoer.document_vault.controller;

import com.develoer.document_vault.service.FileService.DownloadedFile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

final class DownloadResponses {

    private DownloadResponses() {}

    // "attachment" makes the browser save the file instead of running it, even for HTML files.
    static ResponseEntity<byte[]> attachment(DownloadedFile file) {
        MediaType type;
        try {
            type = MediaType.parseMediaType(file.contentType());
        } catch (InvalidMediaTypeException e) {
            type = MediaType.APPLICATION_OCTET_STREAM;
        }
        String disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build().toString();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .contentType(type)
                .contentLength(file.bytes().length)
                .body(file.bytes());
    }
}
