package com.develoer.document_vault.storage;

/** Where encrypted file bytes live. Today: a local folder. Later: an S3 implementation. */
public interface FileStorage {

    void save(String key, byte[] data);

    byte[] load(String key);

    void delete(String key);
}
