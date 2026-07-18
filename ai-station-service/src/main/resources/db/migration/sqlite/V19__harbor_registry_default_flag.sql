-- Harbor 默认标记列与 Git 一致：is_default → default_flag（避免 is_ 前缀）
-- SQLite 3.25.0+ 支持 RENAME COLUMN
DROP INDEX IF EXISTS uq_harbor_registry_one_default;

ALTER TABLE harbor_registry
    RENAME COLUMN is_default TO default_flag;

CREATE UNIQUE INDEX IF NOT EXISTS uq_harbor_registry_one_default
    ON harbor_registry (default_flag) WHERE default_flag = 1;
