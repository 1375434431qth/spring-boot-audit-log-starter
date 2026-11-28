package com.qintianhong.audit;

import java.util.List;

/**
 * Persistence SPI. Implement it to write audit events to MySQL, ES, Kafka, OSS ...
 */
public interface AuditStore {

    /** Persists a batch of events; called from the dispatcher worker thread only. */
    void save(List<AuditEvent> events);
}
