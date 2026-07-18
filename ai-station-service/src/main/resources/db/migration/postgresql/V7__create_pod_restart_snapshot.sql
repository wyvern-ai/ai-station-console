-- Pod 重启次数快照表，用于 RESTART_LIMIT 告警的滑动时间窗口计算
CREATE TABLE IF NOT EXISTS pod_restart_snapshot (
    id            BIGSERIAL PRIMARY KEY,
    pod_name      VARCHAR(255) NOT NULL,
    namespace     VARCHAR(255) NOT NULL,
    restart_count INTEGER      NOT NULL DEFAULT 0,
    recorded_at   TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_pod_restart_snapshot_lookup
    ON pod_restart_snapshot (pod_name, namespace, recorded_at);

COMMENT ON TABLE  pod_restart_snapshot                IS 'Pod 重启次数历史快照，供告警引擎计算滑动窗口内的增量重启次数';
COMMENT ON COLUMN pod_restart_snapshot.pod_name       IS 'Pod 名称';
COMMENT ON COLUMN pod_restart_snapshot.namespace      IS 'K8s 命名空间';
COMMENT ON COLUMN pod_restart_snapshot.restart_count  IS '采集时刻的累计重启次数（K8s containerStatuses 之和）';
COMMENT ON COLUMN pod_restart_snapshot.recorded_at    IS '快照采集时间';
