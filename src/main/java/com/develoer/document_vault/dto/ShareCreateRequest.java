package com.develoer.document_vault.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ShareCreateRequest(
        @NotNull(message = "Expiry is required")
        @Min(value = 1, message = "Expiry must be at least 1 minute")
        @Max(value = 10080, message = "Expiry can be at most 7 days")
        Integer expiresInMinutes,

        @NotNull(message = "Download limit is required")
        @Min(value = 1, message = "Download limit must be at least 1")
        @Max(value = 100, message = "Download limit can be at most 100")
        Integer maxDownloads,

        @Size(min = 4, max = 64, message = "Link password must be 4 to 64 characters")
        String password
) {}
