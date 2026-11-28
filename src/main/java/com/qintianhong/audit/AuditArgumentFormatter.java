package com.qintianhong.audit;

/**
 * Serializes method arguments (and optionally the return value) into a string.
 * Replace it with your own bean, e.g. one that skips file streams or blobs.
 */
@FunctionalInterface
public interface AuditArgumentFormatter {

    String format(Object[] values);
}
