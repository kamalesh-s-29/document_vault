package com.develoer.document_vault.service;

import com.develoer.document_vault.dto.PublicShareInfo;
import com.develoer.document_vault.dto.ShareCreateRequest;
import com.develoer.document_vault.dto.ShareCreatedResponse;
import com.develoer.document_vault.dto.ShareSummary;
import com.develoer.document_vault.exception.ApiException;
import com.develoer.document_vault.repository.FileRepository;
import com.develoer.document_vault.repository.FileRepository.StoredFile;
import com.develoer.document_vault.repository.ShareLinkRepository;
import com.develoer.document_vault.repository.ShareLinkRepository.ShareLink;
import com.develoer.document_vault.service.FileService.DownloadedFile;
import com.develoer.document_vault.util.TimeUtil;
import com.develoer.document_vault.util.TokenUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ShareService {

    private final ShareLinkRepository shareRepository;
    private final FileRepository fileRepository;
    private final FileService fileService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public ShareService(ShareLinkRepository shareRepository, FileRepository fileRepository,
                        FileService fileService, PasswordEncoder passwordEncoder,
                        AuditService auditService) {
        this.shareRepository = shareRepository;
        this.fileRepository = fileRepository;
        this.fileService = fileService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public ShareCreatedResponse create(long ownerId, long fileId, ShareCreateRequest request) {
        fileRepository.findByIdAndOwner(fileId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found"));

        String rawToken = TokenUtil.generateToken();
        LocalDateTime now = TimeUtil.nowUtc();
        LocalDateTime expiresAt = now.plusMinutes(request.expiresInMinutes());
        String password = request.password();
        String passwordHash = (password == null || password.isBlank()) ? null : passwordEncoder.encode(password);

        long shareId = shareRepository.create(fileId, TokenUtil.sha256(rawToken), expiresAt,
                request.maxDownloads(), passwordHash, now);
        auditService.log(ownerId, "SHARE_CREATE", "SHARE", shareId);
        return new ShareCreatedResponse(shareId, rawToken, TimeUtil.toInstant(expiresAt),
                request.maxDownloads(), passwordHash != null);
    }

    public List<ShareSummary> list(long ownerId, long fileId) {
        fileRepository.findByIdAndOwner(fileId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found"));
        return shareRepository.listForFile(fileId, ownerId).stream().map(ShareSummary::from).toList();
    }

    public void revoke(long ownerId, long shareId) {
        if (shareRepository.revokeByIdAndOwner(shareId, ownerId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Share link not found");
        }
        auditService.log(ownerId, "SHARE_REVOKE", "SHARE", shareId);
    }

    // ---------- public side: no login, the secret token is the key ----------

    public PublicShareInfo publicInfo(String rawToken) {
        ShareLink share = requireUsable(rawToken);
        StoredFile file = fileRepository.findById(share.fileId()).orElseThrow(ShareService::invalid);
        return new PublicShareInfo(file.originalName(), file.sizeBytes(),
                share.passwordHash() != null, TimeUtil.toInstant(share.expiresAt()));
    }

    public DownloadedFile publicDownload(String rawToken, String password) {
        ShareLink share = requireUsable(rawToken);

        if (share.passwordHash() != null) {
            if (password == null || !passwordEncoder.matches(password, share.passwordHash())) {
                auditService.log(null, "SHARE_DENIED", "SHARE", share.id());
                throw new ApiException(HttpStatus.FORBIDDEN, "Incorrect password");
            }
        }

        StoredFile file = fileRepository.findById(share.fileId()).orElseThrow(ShareService::invalid);
        DownloadedFile result = fileService.open(file); // decrypt first so a failure never burns a download

        if (!shareRepository.consumeDownload(share.id(), TimeUtil.nowUtc())) {
            throw invalid();
        }
        auditService.log(null, "SHARE_DOWNLOAD", "SHARE", share.id());
        return result;
    }

    private ShareLink requireUsable(String rawToken) {
        ShareLink share = shareRepository.findByHash(TokenUtil.sha256(rawToken))
                .orElseThrow(ShareService::invalid);
        if (share.revoked()
                || share.expiresAt().isBefore(TimeUtil.nowUtc())
                || share.downloadCount() >= share.maxDownloads()) {
            throw invalid();
        }
        return share;
    }

    // One message for every failure, so nobody can tell "never existed" from "expired".
    private static ApiException invalid() {
        return new ApiException(HttpStatus.NOT_FOUND, "This link is invalid or has expired");
    }
}
