package com.develoer.document_vault.controller;

import com.develoer.document_vault.dto.PublicShareInfo;
import com.develoer.document_vault.dto.ShareDownloadRequest;
import com.develoer.document_vault.security.AuthUser;
import com.develoer.document_vault.service.ShareService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class ShareController {

    private final ShareService shareService;

    public ShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    @DeleteMapping("/api/shares/{id}")
    public Map<String, String> revoke(@AuthenticationPrincipal AuthUser user, @PathVariable("id") long id) {
        shareService.revoke(user.id(), id);
        return Map.of("message", "Share link revoked");
    }

    @GetMapping("/api/public/shares/{token}")
    public PublicShareInfo info(@PathVariable("token") String token) {
        return shareService.publicInfo(token);
    }

    @PostMapping("/api/public/shares/{token}/download")
    public ResponseEntity<byte[]> download(@PathVariable("token") String token,
                                           @Valid @RequestBody(required = false) ShareDownloadRequest request) {
        String password = request == null ? null : request.password();
        return DownloadResponses.attachment(shareService.publicDownload(token, password));
    }
}
