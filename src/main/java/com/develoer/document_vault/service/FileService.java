package com.develoer.document_vault.service;

import com.develoer.document_vault.crypto.CryptoService;
import com.develoer.document_vault.crypto.CryptoService.EncryptedFile;
import com.develoer.document_vault.dto.FileResponse;
import com.develoer.document_vault.exception.ApiException;
import com.develoer.document_vault.repository.FileRepository;
import com.develoer.document_vault.repository.FileRepository.StoredFile;
import com.develoer.document_vault.storage.FileStorage;
import com.develoer.document_vault.util.TimeUtil;
import com.develoer.document_vault.util.TokenUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
public class FileService {

    public record DownloadedFile(String fileName, String contentType, byte[] bytes) {}

    private static final Logger log = LoggerFactory.getLogger(FileService.class);
    private static final String DEFAULT_TYPE = "application/octet-stream";

    private final FileRepository fileRepository;
    private final CryptoService cryptoService;
    private final FileStorage storage;
    private final AuditService auditService;

    public FileService(FileRepository fileRepository, CryptoService cryptoService,
                       FileStorage storage, AuditService auditService) {
        this.fileRepository = fileRepository;
        this.cryptoService = cryptoService;
        this.storage = storage;
        this.auditService = auditService;
    }

    public FileResponse upload(long ownerId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a file");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read the uploaded file");
        }

        String name = sanitizeName(file.getOriginalFilename());
        String contentType = cleanContentType(file.getContentType());
        String checksum = TokenUtil.sha256(data);

        EncryptedFile encrypted = cryptoService.encrypt(data);
        String storageKey = UUID.randomUUID().toString();
        storage.save(storageKey, encrypted.cipherText());

        long id;
        try {
            id = fileRepository.create(ownerId, name, contentType, data.length, storageKey,
                    encrypted.wrappedKeyBase64(), encrypted.ivBase64(), checksum, TimeUtil.nowUtc());
        } catch (RuntimeException e) {
            deleteQuietly(storageKey); // do not leave an orphan encrypted file behind
            throw e;
        }

        auditService.log(ownerId, "FILE_UPLOAD", "FILE", id);
        StoredFile saved = fileRepository.findByIdAndOwner(id, ownerId)
                .orElseThrow(() -> new IllegalStateException("Saved file not found"));
        return FileResponse.from(saved);
    }

    public List<FileResponse> list(long ownerId) {
        return fileRepository.listByOwner(ownerId).stream().map(FileResponse::from).toList();
    }

    public DownloadedFile download(long ownerId, long fileId) {
        // Someone else's file looks exactly like a missing file, so ids cannot be probed.
        StoredFile stored = fileRepository.findByIdAndOwner(fileId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found"));
        DownloadedFile result = open(stored);
        auditService.log(ownerId, "FILE_DOWNLOAD", "FILE", fileId);
        return result;
    }

    public void delete(long ownerId, long fileId) {
        StoredFile stored = fileRepository.findByIdAndOwner(fileId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "File not found"));
        if (fileRepository.deleteByIdAndOwner(fileId, ownerId) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "File not found");
        }
        deleteQuietly(stored.storageKey());
        auditService.log(ownerId, "FILE_DELETE", "FILE", fileId);
    }

    /** Reads the encrypted bytes, decrypts them and verifies the checksum. */
    public DownloadedFile open(StoredFile stored) {
        byte[] cipherText = storage.load(stored.storageKey());
        byte[] plain = cryptoService.decrypt(cipherText, stored.iv(), stored.wrappedKey());
        if (stored.checksum() == null || !stored.checksum().equals(TokenUtil.sha256(plain))) {
            throw new IllegalStateException("File integrity check failed");
        }
        return new DownloadedFile(stored.originalName(), stored.contentType(), plain);
    }

    private void deleteQuietly(String storageKey) {
        try {
            storage.delete(storageKey);
        } catch (RuntimeException e) {
            log.warn("Could not delete stored file {}", storageKey, e);
        }
    }

    // Never trust the file name from the browser: drop any folder part and control characters.
    static String sanitizeName(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            name = "file";
        }
        return name.length() > 200 ? name.substring(0, 200) : name;
    }

    static String cleanContentType(String contentType) {
        if (contentType == null || contentType.isBlank() || contentType.length() > 100) {
            return DEFAULT_TYPE;
        }
        return contentType.trim();
    }
}
