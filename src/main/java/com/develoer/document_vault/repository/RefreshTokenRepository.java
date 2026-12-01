package com.develoer.document_vault.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class RefreshTokenRepository {

    public record RefreshToken(long id, long userId, LocalDateTime expiresAt, boolean revoked) {}

    private final JdbcTemplate jdbcTemplate;

    public RefreshTokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(long userId, String tokenHash, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "INSERT INTO refresh_tokens (user_id, token_hash, expires_at) VALUES (?, ?, ?)",
                userId, tokenHash, Timestamp.valueOf(expiresAt));
    }

    public Optional<RefreshToken> findByHash(String tokenHash) {
        return jdbcTemplate.query(
                "SELECT id, user_id, expires_at, revoked FROM refresh_tokens WHERE token_hash = ?",
                (rs, rowNum) -> new RefreshToken(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getTimestamp("expires_at").toLocalDateTime(),
                        rs.getBoolean("revoked")),
                tokenHash).stream().findFirst();
    }

    // Returns true only for the one caller that actually flipped it, so a token works once.
    public boolean revokeIfActive(long id) {
        return jdbcTemplate.update(
                "UPDATE refresh_tokens SET revoked = TRUE WHERE id = ? AND revoked = FALSE", id) == 1;
    }

    public void revokeAllForUser(long userId) {
        jdbcTemplate.update(
                "UPDATE refresh_tokens SET revoked = TRUE WHERE user_id = ? AND revoked = FALSE", userId);
    }

    public void revokeByHash(String tokenHash) {
        jdbcTemplate.update(
                "UPDATE refresh_tokens SET revoked = TRUE WHERE token_hash = ?", tokenHash);
    }
}
