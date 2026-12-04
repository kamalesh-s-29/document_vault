package com.develoer.document_vault.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class AuditRepository {

    public record AuditEntry(long id, Long userId, String action, String targetType, Long targetId,
                             String ipAddress, String userAgent, LocalDateTime createdAt) {}

    public record AuditPage(List<AuditEntry> items, long total) {}

    private static final RowMapper<AuditEntry> MAPPER = (rs, rowNum) -> {
        long userId = rs.getLong("user_id");
        boolean noUser = rs.wasNull();
        long targetId = rs.getLong("target_id");
        boolean noTarget = rs.wasNull();
        return new AuditEntry(
                rs.getLong("id"),
                noUser ? null : userId,
                rs.getString("action"),
                rs.getString("target_type"),
                noTarget ? null : targetId,
                rs.getString("ip_address"),
                rs.getString("user_agent"),
                rs.getTimestamp("created_at").toLocalDateTime());
    };

    private final JdbcTemplate jdbcTemplate;

    public AuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(Long userId, String action, String targetType, Long targetId,
                       String ipAddress, String userAgent, LocalDateTime createdAt) {
        jdbcTemplate.update(
                "INSERT INTO audit_logs (user_id, action, target_type, target_id, ip_address, user_agent, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId, action, targetType, targetId, ipAddress, userAgent, Timestamp.valueOf(createdAt));
    }

    public AuditPage search(Long userId, String action, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (userId != null) {
            where.append(" AND user_id = ?");
            params.add(userId);
        }
        if (action != null && !action.isBlank()) {
            where.append(" AND action = ?");
            params.add(action.trim());
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs" + where, Long.class, params.toArray());

        List<Object> pageParams = new ArrayList<>(params);
        pageParams.add(size);
        pageParams.add((long) page * size);
        List<AuditEntry> items = jdbcTemplate.query(
                "SELECT id, user_id, action, target_type, target_id, ip_address, user_agent, created_at "
                        + "FROM audit_logs" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                MAPPER, pageParams.toArray());
        return new AuditPage(items, total == null ? 0 : total);
    }
}
