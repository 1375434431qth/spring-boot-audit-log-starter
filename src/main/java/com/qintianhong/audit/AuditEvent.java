package com.qintianhong.audit;

import java.time.Instant;

/**
 * Immutable audit event handed to {@link AuditStore}.
 */
public record AuditEvent(
        String module,
        String action,
        String bizKey,
        String operator,
        String args,
        String result,
        String error,
        boolean success,
        long costMs,
        Instant createdAt) {
}
