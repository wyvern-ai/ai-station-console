CREATE TABLE IF NOT EXISTS app_template (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    template_key  VARCHAR(100) NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    category      VARCHAR(50)  NOT NULL,
    description   TEXT,
    icon          VARCHAR(200),
    version       VARCHAR(50)  NOT NULL DEFAULT '1.0.0',
    schema_json   TEXT         NOT NULL,
    metadata_json TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'active',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE INDEX idx_app_template_category ON app_template (category);
CREATE INDEX idx_app_template_status   ON app_template (status);
