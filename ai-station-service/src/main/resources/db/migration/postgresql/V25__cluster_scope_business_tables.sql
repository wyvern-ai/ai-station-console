-- 多集群数据隔离：为受 K8s 影响的业务表加 cluster_id，避免切换集群后数据串扰
-- 涉及表：deployment_record / job_execution_record / alert_event / pod_restart_snapshot / build_run
-- alert_rule 属于跨集群通用的策略配置，不加 cluster_id
--
-- 迁移约束：升级前必须存在一个活跃集群（k8s_cluster.active = TRUE）用于回填历史数据；
-- 若未检测到活跃集群且任一业务表存在数据，迁移将主动 RAISE EXCEPTION 终止，避免静默丢数据。

-- ─────────────────────── 前置校验：无活跃集群 + 有业务数据 → 终止升级 ───────────────────────
DO $$
DECLARE
    active_cnt  BIGINT;
    legacy_cnt  BIGINT;
BEGIN
    SELECT COUNT(*) INTO active_cnt FROM k8s_cluster WHERE active = TRUE;
    SELECT (SELECT COUNT(*) FROM deployment_record)
         + (SELECT COUNT(*) FROM job_execution_record)
         + (SELECT COUNT(*) FROM alert_event)
         + (SELECT COUNT(*) FROM pod_restart_snapshot)
         + (SELECT COUNT(*) FROM build_run)
    INTO legacy_cnt;

    IF active_cnt = 0 AND legacy_cnt > 0 THEN
        RAISE EXCEPTION 'V25 migration aborted: no active k8s_cluster found but business tables have % rows. '
                        'Please configure and activate one cluster in k8s_cluster before re-running the migration.',
                        legacy_cnt;
    END IF;
END $$;

-- ─────────────────────── deployment_record ───────────────────────
ALTER TABLE deployment_record ADD COLUMN cluster_id BIGINT;
UPDATE deployment_record
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = TRUE LIMIT 1)
 WHERE cluster_id IS NULL;
ALTER TABLE deployment_record ALTER COLUMN cluster_id SET NOT NULL;
CREATE INDEX idx_deployment_record_cluster_id ON deployment_record (cluster_id);

-- V6 建立的 (instance_name, namespace) 唯一约束在多集群下会错误阻止两个集群部署同名实例，
-- 升级为 (cluster_id, instance_name, namespace)。
ALTER TABLE deployment_record DROP CONSTRAINT IF EXISTS uq_deployment_instance_namespace;
ALTER TABLE deployment_record
    ADD CONSTRAINT uq_deployment_cluster_instance_namespace UNIQUE (cluster_id, instance_name, namespace);
COMMENT ON CONSTRAINT uq_deployment_cluster_instance_namespace ON deployment_record
    IS '同一集群下同一命名空间内实例名称唯一';

-- ─────────────────────── job_execution_record ───────────────────────
ALTER TABLE job_execution_record ADD COLUMN cluster_id BIGINT;
UPDATE job_execution_record
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = TRUE LIMIT 1)
 WHERE cluster_id IS NULL;
ALTER TABLE job_execution_record ALTER COLUMN cluster_id SET NOT NULL;
CREATE INDEX idx_job_execution_record_cluster_id ON job_execution_record (cluster_id);

-- ─────────────────────── alert_event ───────────────────────
ALTER TABLE alert_event ADD COLUMN cluster_id BIGINT;
UPDATE alert_event
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = TRUE LIMIT 1)
 WHERE cluster_id IS NULL;
ALTER TABLE alert_event ALTER COLUMN cluster_id SET NOT NULL;
CREATE INDEX idx_alert_event_cluster_id ON alert_event (cluster_id);

-- ─────────────────────── pod_restart_snapshot ───────────────────────
ALTER TABLE pod_restart_snapshot ADD COLUMN cluster_id BIGINT;
UPDATE pod_restart_snapshot
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = TRUE LIMIT 1)
 WHERE cluster_id IS NULL;
ALTER TABLE pod_restart_snapshot ALTER COLUMN cluster_id SET NOT NULL;
CREATE INDEX idx_pod_restart_snapshot_cluster_id ON pod_restart_snapshot (cluster_id);

-- ─────────────────────── build_run ───────────────────────
-- build_pipeline 作为模板/定义可跨集群选择目标执行，不加 cluster_id
-- build_run 每次执行都落到具体某集群的 Kaniko Job，必须隔离
ALTER TABLE build_run ADD COLUMN cluster_id BIGINT;
UPDATE build_run
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = TRUE LIMIT 1)
 WHERE cluster_id IS NULL;
ALTER TABLE build_run ALTER COLUMN cluster_id SET NOT NULL;
CREATE INDEX idx_build_run_cluster_id ON build_run (cluster_id);
