package com.qintianhong.audit;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fallback store used when no {@code DataSource} is present: audit events go to the log file.
 */
public class LoggingAuditStore implements AuditStore {

    private static final Logger log = LoggerFactory.getLogger(LoggingAuditStore.class);

    @Override
    public void save(List<AuditEvent> events) {
        for (AuditEvent event : events) {
            log.info("audit module={} action={} key={} operator={} success={} cost={}ms args={} error={}",
                    event.module(), event.action(), event.bizKey(), event.operator(),
                    event.success(), event.costMs(), event.args(), event.error());
        }
    }
}
