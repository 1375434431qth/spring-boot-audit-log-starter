package com.qintianhong.audit;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Batch inserts audit events through {@link JdbcTemplate}. Works with MySQL / PostgreSQL / H2.
 */
public class JdbcAuditStore implements AuditStore {

    private final JdbcTemplate jdbcTemplate;
    private final String sql;
    private final int maxPayloadLength;

    public JdbcAuditStore(JdbcTemplate jdbcTemplate, String table, int maxPayloadLength) {
        this.jdbcTemplate = jdbcTemplate;
        this.maxPayloadLength = maxPayloadLength;
        this.sql = "INSERT INTO " + table + " (module, action, biz_key, operator, args, result, success,"
                + " error, cost_ms, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    }

    @Override
    public void save(List<AuditEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        List<Object[]> rows = new ArrayList<>(events.size());
        for (AuditEvent event : events) {
            rows.add(new Object[]{
                    cut(event.module()), cut(event.action()), cut(event.bizKey()), cut(event.operator()),
                    cut(event.args()), cut(event.result()), event.success() ? 1 : 0, cut(event.error()),
                    event.costMs(), Timestamp.from(event.createdAt())});
        }
        jdbcTemplate.batchUpdate(sql, rows);
    }

    private String cut(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxPayloadLength ? value : value.substring(0, maxPayloadLength);
    }
}
