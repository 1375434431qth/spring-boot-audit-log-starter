package com.qintianhong.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method whose invocation should be recorded as an audit event.
 *
 * <pre>
 * &#64;AuditLog(module = "order", action = "create", key = "#request.orderNo")
 * public void create(OrderRequest request) { ... }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    /** Business module, e.g. order / user / refund. */
    String module() default "";

    /** Business action, e.g. create / cancel / approve. */
    String action();

    /** SpEL expression resolving the business key, e.g. {@code #request.orderNo}. */
    String key() default "";

    /** Whether to record method arguments (masked). */
    boolean recordArgs() default true;

    /** Whether to record the return value on success (masked). */
    boolean recordResult() default false;
}
