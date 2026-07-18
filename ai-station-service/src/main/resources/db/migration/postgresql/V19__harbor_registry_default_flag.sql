-- Harbor 默认标记列与 Git 一致：is_default → default_flag（避免 is_ 前缀）
DROP INDEX IF EXISTS uq_harbor_registry_one_default;

ALTER TABLE harbor_registry
    RENAME COLUMN is_default TO default_flag;

CREATE UNIQUE INDEX IF NOT EXISTS uq_harbor_registry_one_default
    ON harbor_registry (default_flag) WHERE default_flag = TRUE;

COMMENT ON COLUMN harbor_registry.default_flag IS '默认 Harbor 推送目标（镜像构建等场景优先选中）';
