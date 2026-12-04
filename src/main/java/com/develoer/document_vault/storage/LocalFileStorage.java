package com.develoer.document_vault.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.regex.Pattern;

@Service
public class LocalFileStorage implements FileStorage {

    private static final Pattern SAFE_KEY = Pattern.compile("[A-Za-z0-9-]{1,100}");

    private final Path baseDir;

    public LocalFileStorage(@Value("${app.storage.local-dir}") String dir) {
        this.baseDir = Path.of(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new StorageException("Cannot create storage folder " + baseDir, e);
        }
    }

    @Override
    public void save(String key, byte[] data) {
        try {
            Files.write(resolve(key), data, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new StorageException("Could not store the file", e);
        }
    }

    @Override
    public byte[] load(String key) {
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) {
            throw new StorageException("Stored file data is missing");
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new StorageException("Could not read the stored file", e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new StorageException("Could not delete the stored file", e);
        }
    }

    // Keys are server-generated UUIDs, but we still refuse anything that could escape the folder.
    private Path resolve(String key) {
        if (key == null || !SAFE_KEY.matcher(key).matches()) {
            throw new StorageException("Invalid storage key");
        }
        Path path = baseDir.resolve(key).normalize();
        if (!path.startsWith(baseDir)) {
            throw new StorageException("Invalid storage key");
        }
        return path;
    }
}
