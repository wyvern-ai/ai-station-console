-- Git 凭据默认标记
ALTER TABLE git_repository_credential
    ADD COLUMN IF NOT EXISTS default_flag BOOLEAN NOT NULL DEFAULT FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS uq_git_repository_credential_one_default
    ON git_repository_credential (default_flag) WHERE default_flag = TRUE;

COMMENT ON COLUMN git_repository_credential.default_flag IS '默认 Git 代码源（构建等场景优先选中）';
