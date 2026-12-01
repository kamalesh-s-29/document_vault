package com.develoer.document_vault.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class VerificationTokenRepository {

    public record VerificationToken(long id, long userId, LocalDateTime expiresAt, boolean used) {}

    private final JdbcTemplate jdbcTemplate;

    public VerificationTokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(long userId, String tokenHash, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "INSERT INTO email_verification_tokens (user_id, token_hash, expires_at) VALUES (?, ?, ?)",
                userId, tokenHash, Timestamp.valueOf(expiresAt));
    }

    public Optional<VerificationToken> findByHash(String tokenHash) {
        return jdbcTemplate.query(
                "SELECT id, user_id, expires_at, used FROM email_verification_tokens WHERE token_hash = ?",
                (rs, rowNum) -> new VerificationToken(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getTimestamp("expires_at").toLocalDateTime(),
                        rs.getBoolean("used")),
                tokenHash).stream().findFirst();
    }

    public void markUsed(long id) {
        jdbcTemplate.update("UPDATE email_verification_tokens SET used = TRUE WHERE id = ?", id);
    }
}
