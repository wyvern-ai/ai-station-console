-- Git 凭据默认标记
ALTER TABLE git_repository_credential
    ADD COLUMN default_flag INTEGER NOT NULL DEFAULT 0;

-- 至多一条默认 Git 凭据（部分唯一索引）
CREATE UNIQUE INDEX IF NOT EXISTS uq_git_repository_credential_one_default
    ON git_repository_credential (default_flag) WHERE default_flag = 1;
