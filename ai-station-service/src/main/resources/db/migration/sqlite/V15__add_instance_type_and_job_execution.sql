-- 为 deployment_record 新增实例类型字段
-- SERVICE = 常驻服务（Deployment / StatefulSet），JOB_TASK = Job 任务（注册后按需触发）
-- SQLite 的 ALTER TABLE ADD COLUMN 不支持内联 CHECK，CHECK 约束由应用层保障
ALTER TABLE deployment_record
    ADD COLUMN instance_type VARCHAR(20) NOT NULL DEFAULT 'SERVICE';

CREATE INDEX idx_deployment_record_instance_type ON deployment_record (instance_type);

-- Job 任务每次触发执行的记录表
CREATE TABLE IF NOT EXISTS job_execution_record (
    id            INTEGER      PRIMARY KEY AUTOINCREMENT,
    job_task_id   INTEGER      NOT NULL,
    instance_name VARCHAR(100) NOT NULL,
    job_name      VARCHAR(200) NOT NULL,
    namespace     VARCHAR(100) NOT NULL,
    status        VARCHAR(30)  NOT NULL DEFAULT 'Running',
    params_json   TEXT,
    started_at    TIMESTAMP,
    completed_at  TIMESTAMP,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by    VARCHAR(50),
    updated_by    VARCHAR(50)
);

CREATE INDEX idx_job_execution_job_task_id  ON job_execution_record (job_task_id);
CREATE INDEX idx_job_execution_status       ON job_execution_record (status);
CREATE INDEX idx_job_execution_created_at   ON job_execution_record (created_at DESC);
