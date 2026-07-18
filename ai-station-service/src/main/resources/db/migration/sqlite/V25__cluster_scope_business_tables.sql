-- 多集群数据隔离：为受 K8s 影响的业务表加 cluster_id，避免切换集群后数据串扰
-- 涉及表：deployment_record / job_execution_record / alert_event / pod_restart_snapshot / build_run
-- alert_rule 属于跨集群通用的策略配置，不加 cluster_id
--
-- 迁移约束：升级前必须存在一个活跃集群（k8s_cluster.active = 1）用于回填历史数据；
-- 若未检测到活跃集群且任一业务表存在数据，迁移将主动失败，提示手动处理后重跑，
-- 避免 "静默删除历史数据" 的升级风险。

-- ─────────────────────── 前置校验：无活跃集群 + 有业务数据 → 终止升级 ───────────────────────
-- SQLite 的 RAISE() 只能在 TRIGGER 中使用，这里借助 CHECK 约束实现：
--   guard.ok 必须为 1，否则 CHECK 失败，迁移整体回滚；
--   INSERT 时用 CASE 把"无活跃集群 + 有历史业务数据"映射为 0（触发 CHECK），其余映射为 1。
CREATE TEMP TABLE _v25_migration_guard (
    ok INTEGER NOT NULL CHECK (ok = 1)
);
INSERT INTO _v25_migration_guard (ok)
SELECT CASE
    WHEN (SELECT COUNT(*) FROM k8s_cluster WHERE active = 1) = 0
     AND ((SELECT COUNT(*) FROM deployment_record)     > 0
       OR (SELECT COUNT(*) FROM job_execution_record)  > 0
       OR (SELECT COUNT(*) FROM alert_event)           > 0
       OR (SELECT COUNT(*) FROM pod_restart_snapshot)  > 0
       OR (SELECT COUNT(*) FROM build_run)             > 0)
    THEN 0  -- V25 migration aborted: no active k8s_cluster but business tables have rows
    ELSE 1
END;
DROP TABLE _v25_migration_guard;

-- ─────────────────────── deployment_record ───────────────────────
ALTER TABLE deployment_record ADD COLUMN cluster_id INTEGER;
UPDATE deployment_record
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = 1 LIMIT 1)
 WHERE cluster_id IS NULL;
CREATE INDEX idx_deployment_record_cluster_id ON deployment_record (cluster_id);

-- V6 建立的 (instance_name, namespace) 唯一索引在多集群下会错误阻止两个集群部署同名实例，
-- 这里升级为 (cluster_id, instance_name, namespace)。
DROP INDEX IF EXISTS uq_deployment_instance_namespace;
CREATE UNIQUE INDEX IF NOT EXISTS uq_deployment_cluster_instance_namespace
    ON deployment_record (cluster_id, instance_name, namespace);

-- ─────────────────────── job_execution_record ───────────────────────
ALTER TABLE job_execution_record ADD COLUMN cluster_id INTEGER;
UPDATE job_execution_record
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = 1 LIMIT 1)
 WHERE cluster_id IS NULL;
CREATE INDEX idx_job_execution_record_cluster_id ON job_execution_record (cluster_id);

-- ─────────────────────── alert_event ───────────────────────
ALTER TABLE alert_event ADD COLUMN cluster_id INTEGER;
UPDATE alert_event
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = 1 LIMIT 1)
 WHERE cluster_id IS NULL;
CREATE INDEX idx_alert_event_cluster_id ON alert_event (cluster_id);

-- ─────────────────────── pod_restart_snapshot ───────────────────────
ALTER TABLE pod_restart_snapshot ADD COLUMN cluster_id INTEGER;
UPDATE pod_restart_snapshot
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = 1 LIMIT 1)
 WHERE cluster_id IS NULL;
CREATE INDEX idx_pod_restart_snapshot_cluster_id ON pod_restart_snapshot (cluster_id);

-- ─────────────────────── build_run ───────────────────────
-- build_pipeline 作为模板/定义可跨集群选择目标执行，不加 cluster_id
-- build_run 每次执行都落到具体某集群的 Kaniko Job，必须隔离
ALTER TABLE build_run ADD COLUMN cluster_id INTEGER;
UPDATE build_run
   SET cluster_id = (SELECT id FROM k8s_cluster WHERE active = 1 LIMIT 1)
 WHERE cluster_id IS NULL;
CREATE INDEX idx_build_run_cluster_id ON build_run (cluster_id);
