package com.develoer.document_vault.dto;

import com.develoer.document_vault.repository.ShareLinkRepository.ShareLink;
import com.develoer.document_vault.util.TimeUtil;

import java.time.Instant;

public record ShareSummary(long id, Instant expiresAt, int maxDownloads, int downloadCount,
                           boolean passwordProtected, boolean revoked, Instant createdAt) {

    public static ShareSummary from(ShareLink s) {
        return new ShareSummary(s.id(), TimeUtil.toInstant(s.expiresAt()), s.maxDownloads(),
                s.downloadCount(), s.passwordHash() != null, s.revoked(),
                TimeUtil.toInstant(s.createdAt()));
    }
}
