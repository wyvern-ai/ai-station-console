CREATE TABLE IF NOT EXISTS deployment_record (
    id             INTEGER      PRIMARY KEY AUTOINCREMENT,
    instance_name  VARCHAR(100) NOT NULL,
    namespace      VARCHAR(100) NOT NULL DEFAULT 'default',
    template_key   VARCHAR(100) NOT NULL,
    template_name  VARCHAR(100) NOT NULL,
    status         VARCHAR(30)  NOT NULL DEFAULT 'Deploying',
    config_json    TEXT         NOT NULL,
    resource_json  TEXT,
    cpu_limit      VARCHAR(20),
    memory_limit   VARCHAR(20),
    gpu_count      INTEGER      NOT NULL DEFAULT 0,
    replicas       INTEGER      NOT NULL DEFAULT 1,
    node_name      VARCHAR(100),
    remark         TEXT,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(50),
    updated_by     VARCHAR(50)
);

CREATE INDEX idx_deployment_record_status       ON deployment_record (status);
CREATE INDEX idx_deployment_record_template_key ON deployment_record (template_key);
CREATE INDEX idx_deployment_record_namespace    ON deployment_record (namespace);
CREATE INDEX idx_deployment_record_created_at   ON deployment_record (created_at DESC);
