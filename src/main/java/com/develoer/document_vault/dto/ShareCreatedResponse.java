package com.develoer.document_vault.dto;

import java.time.Instant;

/** The raw token is returned exactly once. Only its hash is stored. */
public record ShareCreatedResponse(long shareId, String token, Instant expiresAt,
                                   int maxDownloads, boolean passwordProtected) {}
