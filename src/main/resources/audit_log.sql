-- MySQL 8 / PostgreSQL 均可使用，按实际库微调
CREATE TABLE IF NOT EXISTS audit_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    module      VARCHAR(64)   NOT NULL,
    action      VARCHAR(128)  NOT NULL,
    biz_key     VARCHAR(256),
    operator    VARCHAR(128),
    args        TEXT,
    result      TEXT,
    success     TINYINT(1)    NOT NULL DEFAULT 1,
    error       VARCHAR(512),
    cost_ms     BIGINT        NOT NULL DEFAULT 0,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_audit_module_time (module, created_at),
    KEY idx_audit_operator (operator, created_at)
);
