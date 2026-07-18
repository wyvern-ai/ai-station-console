-- 清理潜在重复记录（保留每组 instance_name+namespace 中 id 最大的记录）
DELETE FROM deployment_record a
USING deployment_record b
WHERE a.id < b.id
  AND a.instance_name = b.instance_name
  AND a.namespace = b.namespace;

-- 添加 (instance_name, namespace) 联合唯一约束
ALTER TABLE deployment_record
    ADD CONSTRAINT uq_deployment_instance_namespace UNIQUE (instance_name, namespace);

COMMENT ON CONSTRAINT uq_deployment_instance_namespace ON deployment_record
    IS '同一命名空间内实例名称唯一';
