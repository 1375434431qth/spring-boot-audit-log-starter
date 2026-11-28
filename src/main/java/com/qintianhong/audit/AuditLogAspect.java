package com.qintianhong.audit;

import java.time.Instant;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

/**
 * Turns {@link AuditLog} annotated calls into {@link AuditEvent}s and hands them to the dispatcher.
 * Never breaks the business call: any audit failure is swallowed.
 */
@Aspect
public class AuditLogAspect {

    private final AuditDispatcher dispatcher;
    private final AuditMasker masker;
    private final OperatorProvider operatorProvider;
    private final AuditArgumentFormatter formatter;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final ParameterNameDiscoverer discoverer = new DefaultParameterNameDiscoverer();

    public AuditLogAspect(AuditDispatcher dispatcher, AuditMasker masker,
                          OperatorProvider operatorProvider, AuditArgumentFormatter formatter) {
        this.dispatcher = dispatcher;
        this.masker = masker;
        this.operatorProvider = operatorProvider;
        this.formatter = formatter;
    }

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        long startNanos = System.nanoTime();
        Object result = null;
        boolean success = true;
        String error = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable throwable) {
            success = false;
            error = throwable.getClass().getSimpleName() + ": " + throwable.getMessage();
            throw throwable;
        } finally {
            long costMs = (System.nanoTime() - startNanos) / 1_000_000L;
            String args = auditLog.recordArgs() ? formatSafely(joinPoint.getArgs()) : null;
            String returned = auditLog.recordResult() && success ? formatSafely(new Object[]{result}) : null;
            String operator;
            try {
                operator = operatorProvider.currentOperator();
            } catch (Exception ignored) {
                operator = "anonymous";
            }
            dispatcher.offer(new AuditEvent(auditLog.module(), auditLog.action(), resolveKey(joinPoint, auditLog),
                    operator, args, returned, error, success, costMs, Instant.now()));
        }
    }

    private String formatSafely(Object[] values) {
        try {
            return masker.mask(formatter.format(values));
        } catch (Exception exception) {
            return null;
        }
    }

    private String resolveKey(ProceedingJoinPoint joinPoint, AuditLog auditLog) {
        if (auditLog.key().isBlank()) {
            return null;
        }
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            StandardEvaluationContext context = new MethodBasedEvaluationContext(
                    joinPoint.getTarget(), signature.getMethod(), joinPoint.getArgs(), discoverer);
            context.setVariable("args", joinPoint.getArgs());
            Object value = parser.parseExpression(auditLog.key()).getValue(context);
            return value == null ? null : String.valueOf(value);
        } catch (Exception ignored) {
            return null;
        }
    }
}
