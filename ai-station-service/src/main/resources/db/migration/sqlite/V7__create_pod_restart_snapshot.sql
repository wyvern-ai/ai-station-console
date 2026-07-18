-- Pod 重启次数快照表，用于 RESTART_LIMIT 告警的滑动时间窗口计算
CREATE TABLE IF NOT EXISTS pod_restart_snapshot (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    pod_name      VARCHAR(255) NOT NULL,
    namespace     VARCHAR(255) NOT NULL,
    restart_count INTEGER      NOT NULL DEFAULT 0,
    recorded_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_pod_restart_snapshot_lookup
    ON pod_restart_snapshot (pod_name, namespace, recorded_at);
