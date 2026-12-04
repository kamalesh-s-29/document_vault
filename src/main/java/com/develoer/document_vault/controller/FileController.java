package com.develoer.document_vault.controller;

import com.develoer.document_vault.dto.FileResponse;
import com.develoer.document_vault.dto.ShareCreateRequest;
import com.develoer.document_vault.dto.ShareCreatedResponse;
import com.develoer.document_vault.dto.ShareSummary;
import com.develoer.document_vault.security.AuthUser;
import com.develoer.document_vault.service.FileService;
import com.develoer.document_vault.service.ShareService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;
    private final ShareService shareService;

    public FileController(FileService fileService, ShareService shareService) {
        this.fileService = fileService;
        this.shareService = shareService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FileResponse> upload(@AuthenticationPrincipal AuthUser user,
                                               @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fileService.upload(user.id(), file));
    }

    @GetMapping
    public List<FileResponse> list(@AuthenticationPrincipal AuthUser user) {
        return fileService.list(user.id());
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthUser user, @PathVariable("id") long id) {
        return DownloadResponses.attachment(fileService.download(user.id(), id));
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@AuthenticationPrincipal AuthUser user, @PathVariable("id") long id) {
        fileService.delete(user.id(), id);
        return Map.of("message", "File deleted");
    }

    @PostMapping("/{id}/shares")
    public ResponseEntity<ShareCreatedResponse> createShare(@AuthenticationPrincipal AuthUser user,
                                                            @PathVariable("id") long id,
                                                            @Valid @RequestBody ShareCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(shareService.create(user.id(), id, request));
    }

    @GetMapping("/{id}/shares")
    public List<ShareSummary> listShares(@AuthenticationPrincipal AuthUser user, @PathVariable("id") long id) {
        return shareService.list(user.id(), id);
    }
}
