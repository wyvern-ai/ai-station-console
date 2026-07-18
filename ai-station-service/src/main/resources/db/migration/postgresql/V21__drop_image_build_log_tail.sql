-- 删除不再使用的 log_tail 列（构建日志改为直接从 K8s Pod 实时拉取）
ALTER TABLE image_build_task DROP COLUMN IF EXISTS log_tail;
