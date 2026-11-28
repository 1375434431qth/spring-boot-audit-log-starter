package com.qintianhong.audit;

/**
 * Resolves the current operator (user id / account) at the moment the audited method runs.
 */
@FunctionalInterface
public interface OperatorProvider {

    String currentOperator();
}
