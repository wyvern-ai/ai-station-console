CREATE TABLE IF NOT EXISTS system_config (
    id           BIGSERIAL    PRIMARY KEY,
    config_key   VARCHAR(100) NOT NULL,
    config_value TEXT         NOT NULL,
    description  VARCHAR(255),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(50),
    updated_by   VARCHAR(50),
    CONSTRAINT uq_system_config_key UNIQUE (config_key)
);

INSERT INTO system_config (config_key, config_value, description) VALUES
    ('alert.oom_kill.enabled',    'true',        'OOMKilled 告警开关'),
    ('alert.restart_threshold',   '3',           '容器重启告警阈值（次/小时）'),
    ('alert.memory_threshold',    '85',          '节点内存使用率告警阈值（%）'),
    ('alert.pending_timeout_min', '5',           'Pod 长时间 Pending 超时分钟数'),
    ('alert.gpu_temp_threshold',  '85',          'GPU 温度告警阈值（°C）'),
    ('k8s.default_namespace',     'ai-station',  '默认部署命名空间'),
    ('system.log_retention_days', '7',           '操作日志保留天数')
ON CONFLICT (config_key) DO NOTHING;

CREATE INDEX idx_system_config_key ON system_config (config_key);

COMMENT ON TABLE  system_config               IS '系统配置表';
COMMENT ON COLUMN system_config.config_key    IS '配置键，全局唯一';
COMMENT ON COLUMN system_config.config_value  IS '配置值';
COMMENT ON COLUMN system_config.description   IS '配置说明';
