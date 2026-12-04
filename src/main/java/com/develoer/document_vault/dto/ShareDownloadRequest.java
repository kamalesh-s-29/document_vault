package com.develoer.document_vault.dto;

import jakarta.validation.constraints.Size;

public record ShareDownloadRequest(
        @Size(max = 64, message = "Password is too long")
        String password
) {}
