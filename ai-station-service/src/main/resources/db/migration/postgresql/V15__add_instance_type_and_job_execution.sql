-- 为 deployment_record 新增实例类型字段
-- SERVICE = 常驻服务（Deployment / StatefulSet），JOB_TASK = Job 任务（注册后按需触发）
ALTER TABLE deployment_record
    ADD COLUMN instance_type VARCHAR(20) NOT NULL DEFAULT 'SERVICE'
        CHECK (instance_type IN ('SERVICE', 'JOB_TASK'));

COMMENT ON COLUMN deployment_record.instance_type IS '实例类型：SERVICE=常驻服务 / JOB_TASK=Job任务';

CREATE INDEX idx_deployment_record_instance_type ON deployment_record (instance_type);

-- Job 任务每次触发执行的记录表
CREATE TABLE IF NOT EXISTS job_execution_record (
    id            BIGSERIAL    PRIMARY KEY,
    job_task_id   BIGINT       NOT NULL,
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

COMMENT ON TABLE  job_execution_record                IS 'Job任务执行记录表';
COMMENT ON COLUMN job_execution_record.id             IS '主键';
COMMENT ON COLUMN job_execution_record.job_task_id    IS '关联的 deployment_record.id（Job任务定义）';
COMMENT ON COLUMN job_execution_record.instance_name  IS '任务实例名（来自 deployment_record）';
COMMENT ON COLUMN job_execution_record.job_name       IS '本次触发创建的 k3s Job 名称（含唯一后缀）';
COMMENT ON COLUMN job_execution_record.namespace      IS 'Kubernetes 命名空间';
COMMENT ON COLUMN job_execution_record.status         IS '执行状态：Running/Completed/Failed/Unknown';
COMMENT ON COLUMN job_execution_record.params_json    IS '本次触发的运行时参数覆盖（JSON）';
COMMENT ON COLUMN job_execution_record.started_at     IS '开始执行时间';
COMMENT ON COLUMN job_execution_record.completed_at   IS '执行结束时间';
COMMENT ON COLUMN job_execution_record.created_at     IS '记录创建时间';
COMMENT ON COLUMN job_execution_record.updated_at     IS '记录更新时间';
COMMENT ON COLUMN job_execution_record.created_by     IS '触发人';
COMMENT ON COLUMN job_execution_record.updated_by     IS '最后更新人';
