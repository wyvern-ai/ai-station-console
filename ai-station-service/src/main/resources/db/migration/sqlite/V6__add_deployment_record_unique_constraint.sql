-- 清理潜在重复记录（保留每组 instance_name+namespace 中 id 最大的记录）
-- SQLite 不支持 DELETE ... USING 语法，改用子查询等价实现
DELETE FROM deployment_record
WHERE id NOT IN (
    SELECT MAX(id)
    FROM deployment_record
    GROUP BY instance_name, namespace
);

-- SQLite 不支持 ALTER TABLE ADD CONSTRAINT，用唯一索引实现等价的唯一约束
CREATE UNIQUE INDEX IF NOT EXISTS uq_deployment_instance_namespace
    ON deployment_record (instance_name, namespace);
