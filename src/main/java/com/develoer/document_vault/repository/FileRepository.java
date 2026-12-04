package com.develoer.document_vault.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class FileRepository {

    // storageKey is stored in the s3_key column: it is the S3 object key later, a file name today.
    public record StoredFile(long id, long ownerId, String originalName, String contentType,
                             long sizeBytes, String storageKey, String wrappedKey, String iv,
                             String checksum, LocalDateTime createdAt) {}

    private static final String SELECT =
            "SELECT id, owner_id, original_name, content_type, size_bytes, s3_key, "
                    + "encrypted_file_key, iv, checksum, created_at FROM files";

    private static final RowMapper<StoredFile> MAPPER = (rs, rowNum) -> new StoredFile(
            rs.getLong("id"),
            rs.getLong("owner_id"),
            rs.getString("original_name"),
            rs.getString("content_type"),
            rs.getLong("size_bytes"),
            rs.getString("s3_key"),
            rs.getString("encrypted_file_key"),
            rs.getString("iv"),
            rs.getString("checksum"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final JdbcTemplate jdbcTemplate;

    public FileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long create(long ownerId, String originalName, String contentType, long sizeBytes,
                       String storageKey, String wrappedKey, String iv, String checksum,
                       LocalDateTime createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO files (owner_id, original_name, content_type, size_bytes, s3_key, "
                            + "encrypted_file_key, iv, checksum, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, ownerId);
            ps.setString(2, originalName);
            ps.setString(3, contentType);
            ps.setLong(4, sizeBytes);
            ps.setString(5, storageKey);
            ps.setString(6, wrappedKey);
            ps.setString(7, iv);
            ps.setString(8, checksum);
            ps.setTimestamp(9, Timestamp.valueOf(createdAt));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("File insert returned no id");
        }
        return key.longValue();
    }

    public Optional<StoredFile> findByIdAndOwner(long id, long ownerId) {
        return jdbcTemplate.query(SELECT + " WHERE id = ? AND owner_id = ?", MAPPER, id, ownerId)
                .stream().findFirst();
    }

    public Optional<StoredFile> findById(long id) {
        return jdbcTemplate.query(SELECT + " WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public List<StoredFile> listByOwner(long ownerId) {
        return jdbcTemplate.query(SELECT + " WHERE owner_id = ? ORDER BY id DESC", MAPPER, ownerId);
    }

    public int deleteByIdAndOwner(long id, long ownerId) {
        return jdbcTemplate.update("DELETE FROM files WHERE id = ? AND owner_id = ?", id, ownerId);
    }
}
