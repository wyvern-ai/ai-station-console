CREATE TABLE IF NOT EXISTS app_template (
    id           BIGSERIAL    PRIMARY KEY,
    template_key VARCHAR(100) NOT NULL UNIQUE,
    name         VARCHAR(100) NOT NULL,
    category     VARCHAR(50)  NOT NULL,
    description  TEXT,
    icon         VARCHAR(200),
    version      VARCHAR(50)  NOT NULL DEFAULT '1.0.0',
    schema_json  TEXT         NOT NULL,
    metadata_json TEXT        NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'active',
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(50),
    updated_by   VARCHAR(50)
);

CREATE INDEX idx_app_template_category ON app_template (category);
CREATE INDEX idx_app_template_status   ON app_template (status);

COMMENT ON TABLE  app_template                IS '应用模板表';
COMMENT ON COLUMN app_template.id             IS '主键';
COMMENT ON COLUMN app_template.template_key   IS '模板唯一标识，如 ai-service / redis';
COMMENT ON COLUMN app_template.name           IS '模板显示名称';
COMMENT ON COLUMN app_template.category       IS '模板分类，如 AI服务 / 数据库 / 消息队列';
COMMENT ON COLUMN app_template.description    IS '模板描述';
COMMENT ON COLUMN app_template.icon           IS '图标路径或 URL';
COMMENT ON COLUMN app_template.version        IS '模板版本';
COMMENT ON COLUMN app_template.schema_json    IS 'JSON Schema，驱动前端自动生成表单';
COMMENT ON COLUMN app_template.metadata_json  IS '元数据 JSON，含名称/图标/描述/分类等';
COMMENT ON COLUMN app_template.status         IS '状态：active=启用 / inactive=禁用';
COMMENT ON COLUMN app_template.created_at     IS '创建时间';
COMMENT ON COLUMN app_template.updated_at     IS '更新时间';
COMMENT ON COLUMN app_template.created_by     IS '创建人';
COMMENT ON COLUMN app_template.updated_by     IS '更新人';
