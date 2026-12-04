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
import java.util.Optional;

@Repository
public class UserRepository {

    public record UserAccount(long id, String name, String email, String passwordHash,
                              String role, boolean emailVerified, int failedAttempts,
                              LocalDateTime lockedUntil) {}

    private static final String SELECT_USER =
            "SELECT id, name, email, password_hash, role, email_verified, failed_attempts, locked_until FROM users";

    private static final RowMapper<UserAccount> USER_MAPPER = (rs, rowNum) -> {
        Timestamp lockedUntil = rs.getTimestamp("locked_until");
        return new UserAccount(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("role"),
                rs.getBoolean("email_verified"),
                rs.getInt("failed_attempts"),
                lockedUntil == null ? null : lockedUntil.toLocalDateTime());
    };

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean existsByEmail(String email) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, email);
        return count != null && count > 0;
    }

    public long create(String name, String email, String passwordHash) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, passwordHash);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("User insert returned no id");
        }
        return key.longValue();
    }

    public void markEmailVerified(long userId) {
        jdbcTemplate.update("UPDATE users SET email_verified = TRUE WHERE id = ?", userId);
    }

    public java.util.List<UserAccount> listAll() {
        return jdbcTemplate.query(SELECT_USER + " ORDER BY id", USER_MAPPER);
    }

    public Optional<UserAccount> findByEmail(String email) {
        return jdbcTemplate.query(SELECT_USER + " WHERE email = ?", USER_MAPPER, email)
                .stream().findFirst();
    }

    public Optional<UserAccount> findById(long id) {
        return jdbcTemplate.query(SELECT_USER + " WHERE id = ?", USER_MAPPER, id)
                .stream().findFirst();
    }

    // One atomic statement. locked_until must stay FIRST: MySQL applies SET left to right,
    // so it still sees the old counter. When the limit is reached we lock and restart the counter.
    public void recordFailedLogin(long userId, int maxAttempts, LocalDateTime lockUntil) {
        jdbcTemplate.update(
                "UPDATE users SET "
                        + "locked_until = CASE WHEN failed_attempts + 1 >= ? THEN ? ELSE locked_until END, "
                        + "failed_attempts = CASE WHEN failed_attempts + 1 >= ? THEN 0 ELSE failed_attempts + 1 END "
                        + "WHERE id = ?",
                maxAttempts, Timestamp.valueOf(lockUntil), maxAttempts, userId);
    }

    public void resetFailedLogins(long userId) {
        jdbcTemplate.update(
                "UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE id = ?", userId);
    }
}
