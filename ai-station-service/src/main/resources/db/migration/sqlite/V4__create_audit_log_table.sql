CREATE TABLE IF NOT EXISTS audit_log (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    operation     VARCHAR(50)  NOT NULL,
    target_type   VARCHAR(50)  NOT NULL,
    target_id     VARCHAR(200),
    target_name   VARCHAR(200),
    operator      VARCHAR(100),
    operator_ip   VARCHAR(50),
    detail        TEXT,
    result        VARCHAR(20)  NOT NULL DEFAULT 'success',
    error_message TEXT,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE INDEX idx_audit_log_operation   ON audit_log (operation);
CREATE INDEX idx_audit_log_target_type ON audit_log (target_type);
CREATE INDEX idx_audit_log_operator    ON audit_log (operator);
CREATE INDEX idx_audit_log_created_at  ON audit_log (created_at DESC);
