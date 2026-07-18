CREATE TABLE IF NOT EXISTS deployment_record (
    id             BIGSERIAL    PRIMARY KEY,
    instance_name  VARCHAR(100) NOT NULL,
    namespace      VARCHAR(100) NOT NULL DEFAULT 'default',
    template_key   VARCHAR(100) NOT NULL,
    template_name  VARCHAR(100) NOT NULL,
    status         VARCHAR(30)  NOT NULL DEFAULT 'Deploying',
    config_json    TEXT         NOT NULL,
    resource_json  TEXT,
    cpu_limit      VARCHAR(20),
    memory_limit   VARCHAR(20),
    gpu_count      INTEGER      NOT NULL DEFAULT 0,
    replicas       INTEGER      NOT NULL DEFAULT 1,
    node_name      VARCHAR(100),
    remark         TEXT,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by     VARCHAR(50),
    updated_by     VARCHAR(50)
);

CREATE INDEX idx_deployment_record_status       ON deployment_record (status);
CREATE INDEX idx_deployment_record_template_key ON deployment_record (template_key);
CREATE INDEX idx_deployment_record_namespace    ON deployment_record (namespace);
CREATE INDEX idx_deployment_record_created_at   ON deployment_record (created_at DESC);

COMMENT ON TABLE  deployment_record               IS '部署记录表';
COMMENT ON COLUMN deployment_record.id            IS '主键';
COMMENT ON COLUMN deployment_record.instance_name IS '实例名称（k8s 资源名）';
COMMENT ON COLUMN deployment_record.namespace     IS 'Kubernetes 命名空间';
COMMENT ON COLUMN deployment_record.template_key  IS '使用的模板标识';
COMMENT ON COLUMN deployment_record.template_name IS '使用的模板名称（冗余，防模板删除后丢失）';
COMMENT ON COLUMN deployment_record.status        IS '运行状态：Deploying/Running/Failed/Stopped/Completed';
COMMENT ON COLUMN deployment_record.config_json   IS '部署配置快照 JSON（表单提交的完整参数）';
COMMENT ON COLUMN deployment_record.resource_json IS '生成的 K8s 资源 YAML 列表 JSON';
COMMENT ON COLUMN deployment_record.cpu_limit     IS 'CPU 限制，如 1000m';
COMMENT ON COLUMN deployment_record.memory_limit  IS '内存限制，如 2Gi';
COMMENT ON COLUMN deployment_record.gpu_count     IS 'GPU 数量';
COMMENT ON COLUMN deployment_record.replicas      IS '副本数';
COMMENT ON COLUMN deployment_record.node_name     IS '指定部署节点名';
COMMENT ON COLUMN deployment_record.remark        IS '备注';
COMMENT ON COLUMN deployment_record.created_at    IS '创建时间';
COMMENT ON COLUMN deployment_record.updated_at    IS '更新时间';
COMMENT ON COLUMN deployment_record.created_by    IS '创建人';
COMMENT ON COLUMN deployment_record.updated_by    IS '更新人';
