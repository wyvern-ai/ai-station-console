-- 将 app_template 表中的 schema_json + metadata_json 两列合并为单一 template_yaml 列
-- 历史数据：旧列中的内容已通过"立即同步"按钮从新 YAML 文件重新导入，旧列可安全删除

ALTER TABLE app_template ADD COLUMN IF NOT EXISTS template_yaml TEXT;

COMMENT ON COLUMN app_template.template_yaml IS '统一模板 YAML（含 metadata 节和 schema 节）';

-- 删除旧列（已被 template_yaml 替代）
ALTER TABLE app_template DROP COLUMN IF EXISTS schema_json;
ALTER TABLE app_template DROP COLUMN IF EXISTS metadata_json;
