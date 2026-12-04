package com.develoer.document_vault.dto;

import java.time.Instant;

public record PublicShareInfo(String fileName, long sizeBytes, boolean requiresPassword, Instant expiresAt) {}
