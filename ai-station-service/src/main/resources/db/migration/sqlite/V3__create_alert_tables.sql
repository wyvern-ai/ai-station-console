CREATE TABLE IF NOT EXISTS alert_rule (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    name          VARCHAR(100) NOT NULL,
    rule_type     VARCHAR(50)  NOT NULL,
    level         VARCHAR(20)  NOT NULL DEFAULT 'medium',
    threshold     NUMERIC(10,2),
    duration_sec  INTEGER      NOT NULL DEFAULT 300,
    enabled       INTEGER      NOT NULL DEFAULT 1,
    description   TEXT,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE INDEX idx_alert_rule_rule_type ON alert_rule (rule_type);
CREATE INDEX idx_alert_rule_enabled   ON alert_rule (enabled);

CREATE TABLE IF NOT EXISTS alert_event (
    id              INTEGER      PRIMARY KEY AUTOINCREMENT,
    rule_id         INTEGER      NOT NULL,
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
