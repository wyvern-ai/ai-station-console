CREATE TABLE IF NOT EXISTS audit_log (
    id            BIGSERIAL    PRIMARY KEY,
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

COMMENT ON TABLE  audit_log              IS '操作审计日志表';
COMMENT ON COLUMN audit_log.id           IS '主键';
COMMENT ON COLUMN audit_log.operation    IS '操作类型：DEPLOY/DELETE/RESTART/SCALE/UPDATE_CONFIG';
COMMENT ON COLUMN audit_log.target_type  IS '操作对象类型：Deployment/AppTemplate/AlertRule/SystemConfig';
COMMENT ON COLUMN audit_log.target_id    IS '操作对象 ID';
COMMENT ON COLUMN audit_log.target_name  IS '操作对象名称';
COMMENT ON COLUMN audit_log.operator     IS '操作人';
COMMENT ON COLUMN audit_log.operator_ip  IS '操作人 IP';
COMMENT ON COLUMN audit_log.detail       IS '操作详情 JSON';
COMMENT ON COLUMN audit_log.result       IS '执行结果：success/failed';
COMMENT ON COLUMN audit_log.error_message IS '失败时的错误信息';
COMMENT ON COLUMN audit_log.created_at   IS '创建时间';
COMMENT ON COLUMN audit_log.updated_at   IS '更新时间';
COMMENT ON COLUMN audit_log.created_by   IS '创建人';
COMMENT ON COLUMN audit_log.updated_by   IS '更新人';
