CREATE TABLE IF NOT EXISTS alert_rule (
    id            BIGSERIAL    PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    rule_type     VARCHAR(50)  NOT NULL,
    level         VARCHAR(20)  NOT NULL DEFAULT 'medium',
    threshold     NUMERIC(10,2),
    duration_sec  INTEGER      NOT NULL DEFAULT 300,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    description   TEXT,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE INDEX idx_alert_rule_rule_type ON alert_rule (rule_type);
CREATE INDEX idx_alert_rule_enabled   ON alert_rule (enabled);

COMMENT ON TABLE  alert_rule              IS '告警规则表';
COMMENT ON COLUMN alert_rule.id           IS '主键';
COMMENT ON COLUMN alert_rule.name         IS '规则名称';
COMMENT ON COLUMN alert_rule.rule_type    IS '规则类型：OOM_KILLED/RESTART_LIMIT/MEMORY_HIGH/POD_PENDING/NODE_NOT_READY/GPU_TEMP_HIGH/JOB_FAILED';
COMMENT ON COLUMN alert_rule.level        IS '告警级别：high/medium/low';
COMMENT ON COLUMN alert_rule.threshold    IS '触发阈值（百分比或次数）';
COMMENT ON COLUMN alert_rule.duration_sec IS '持续触发秒数才告警';
COMMENT ON COLUMN alert_rule.enabled      IS '是否启用';
COMMENT ON COLUMN alert_rule.description  IS '规则描述';
COMMENT ON COLUMN alert_rule.created_at   IS '创建时间';
COMMENT ON COLUMN alert_rule.updated_at   IS '更新时间';
COMMENT ON COLUMN alert_rule.created_by   IS '创建人';
COMMENT ON COLUMN alert_rule.updated_by   IS '更新人';

CREATE TABLE IF NOT EXISTS alert_event (
    id              BIGSERIAL    PRIMARY KEY,
    rule_id         BIGINT       NOT NULL,
    rule_name       VARCHAR(100) NOT NULL,
    level           VARCHAR(20)  NOT NULL,
    target_name     VARCHAR(200) NOT NULL,
    target_type     VARCHAR(50)  NOT NULL,
    namespace       VARCHAR(100),
    message         TEXT         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'firing',
    fired_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at     TIMESTAMP,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by      VARCHAR(50),
    updated_by      VARCHAR(50)
);

CREATE INDEX idx_alert_event_rule_id  ON alert_event (rule_id);
CREATE INDEX idx_alert_event_status   ON alert_event (status);
CREATE INDEX idx_alert_event_fired_at ON alert_event (fired_at DESC);

COMMENT ON TABLE  alert_event              IS '告警事件表';
COMMENT ON COLUMN alert_event.id           IS '主键';
COMMENT ON COLUMN alert_event.rule_id      IS '触发的规则 ID';
COMMENT ON COLUMN alert_event.rule_name    IS '规则名称快照';
COMMENT ON COLUMN alert_event.level        IS '告警级别';
COMMENT ON COLUMN alert_event.target_name  IS '告警目标名称（Pod名/节点名等）';
COMMENT ON COLUMN alert_event.target_type  IS '告警目标类型：Pod/Node/Job';
COMMENT ON COLUMN alert_event.namespace    IS '命名空间';
COMMENT ON COLUMN alert_event.message      IS '告警内容';
COMMENT ON COLUMN alert_event.status       IS '状态：firing=告警中 / resolved=已恢复';
COMMENT ON COLUMN alert_event.fired_at     IS '告警触发时间';
COMMENT ON COLUMN alert_event.resolved_at  IS '告警恢复时间';
COMMENT ON COLUMN alert_event.created_at   IS '创建时间';
COMMENT ON COLUMN alert_event.updated_at   IS '更新时间';
COMMENT ON COLUMN alert_event.created_by   IS '创建人';
COMMENT ON COLUMN alert_event.updated_by   IS '更新人';
