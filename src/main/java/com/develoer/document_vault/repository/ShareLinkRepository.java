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
public class ShareLinkRepository {

    public record ShareLink(long id, long fileId, LocalDateTime expiresAt, int maxDownloads,
                            int downloadCount, String passwordHash, boolean revoked,
                            LocalDateTime createdAt) {}

    private static final String COLUMNS =
            "id, file_id, expires_at, max_downloads, download_count, password_hash, revoked, created_at";

    private static final RowMapper<ShareLink> MAPPER = (rs, rowNum) -> new ShareLink(
            rs.getLong("id"),
            rs.getLong("file_id"),
            rs.getTimestamp("expires_at").toLocalDateTime(),
            rs.getInt("max_downloads"),
            rs.getInt("download_count"),
            rs.getString("password_hash"),
            rs.getBoolean("revoked"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final JdbcTemplate jdbcTemplate;

    public ShareLinkRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long create(long fileId, String tokenHash, LocalDateTime expiresAt, int maxDownloads,
                       String passwordHash, LocalDateTime createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO share_links (file_id, token_hash, expires_at, max_downloads, "
                            + "password_hash, created_at) VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, fileId);
            ps.setString(2, tokenHash);
            ps.setTimestamp(3, Timestamp.valueOf(expiresAt));
            ps.setInt(4, maxDownloads);
            ps.setString(5, passwordHash);
            ps.setTimestamp(6, Timestamp.valueOf(createdAt));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Share insert returned no id");
        }
        return key.longValue();
    }

    public Optional<ShareLink> findByHash(String tokenHash) {
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM share_links WHERE token_hash = ?", MAPPER, tokenHash)
                .stream().findFirst();
    }

    // The join makes sure the file belongs to this owner.
    public List<ShareLink> listForFile(long fileId, long ownerId) {
        return jdbcTemplate.query(
                "SELECT s.id, s.file_id, s.expires_at, s.max_downloads, s.download_count, "
                        + "s.password_hash, s.revoked, s.created_at "
                        + "FROM share_links s JOIN files f ON f.id = s.file_id "
                        + "WHERE s.file_id = ? AND f.owner_id = ? ORDER BY s.id DESC",
                MAPPER, fileId, ownerId);
    }

    public int revokeByIdAndOwner(long shareId, long ownerId) {
        return jdbcTemplate.update(
                "UPDATE share_links s JOIN files f ON f.id = s.file_id "
                        + "SET s.revoked = TRUE WHERE s.id = ? AND f.owner_id = ?",
                shareId, ownerId);
    }

    // One atomic statement: only succeeds if the link is still valid, so two people racing
    // for the last download cannot both win.
    public boolean consumeDownload(long shareId, LocalDateTime now) {
        return jdbcTemplate.update(
                "UPDATE share_links SET download_count = download_count + 1 "
                        + "WHERE id = ? AND revoked = FALSE AND expires_at > ? AND download_count < max_downloads",
                shareId, Timestamp.valueOf(now)) == 1;
    }
}
