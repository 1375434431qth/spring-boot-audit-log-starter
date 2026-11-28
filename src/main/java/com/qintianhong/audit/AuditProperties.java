package com.qintianhong.audit;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qth.audit")
public class AuditProperties {

    /** Master switch. */
    private boolean enabled = true;

    /** Bounded queue capacity; when full, new events are dropped instead of blocking business threads. */
    private int queueCapacity = 10000;

    /** Max events written in one batch. */
    private int batchSize = 200;

    /** How long the worker waits for more events before flushing a partial batch. */
    private long flushIntervalMs = 1000;

    /** Sensitive field names masked before persistence. */
    private List<String> maskFields = List.of(
            "password", "passwd", "token", "accessToken", "refreshToken",
            "secret", "idCard", "idNumber", "phone", "mobile");

    /** Target table name for {@link JdbcAuditStore}. */
    private String table = "audit_log";

    /** MDC key used by the default {@link OperatorProvider}, falls back to {@code userId}. */
    private String operatorMdcKey = "userId";

    /** Max characters kept per column, protects the table from oversized payloads. */
    private int maxPayloadLength = 2000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public long getFlushIntervalMs() {
        return flushIntervalMs;
    }

    public void setFlushIntervalMs(long flushIntervalMs) {
        this.flushIntervalMs = flushIntervalMs;
    }

    public List<String> getMaskFields() {
        return maskFields;
    }

    public void setMaskFields(List<String> maskFields) {
        this.maskFields = maskFields;
    }

    public String getTable() {
        return table;
    }

    public void setTable(String table) {
        this.table = table;
    }

    public String getOperatorMdcKey() {
        return operatorMdcKey;
    }

    public void setOperatorMdcKey(String operatorMdcKey) {
        this.operatorMdcKey = operatorMdcKey;
    }

    public int getMaxPayloadLength() {
        return maxPayloadLength;
    }

    public void setMaxPayloadLength(int maxPayloadLength) {
        this.maxPayloadLength = maxPayloadLength;
    }
}
