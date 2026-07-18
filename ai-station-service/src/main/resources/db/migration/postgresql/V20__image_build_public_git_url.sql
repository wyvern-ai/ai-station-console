-- 镜像构建：支持无需保存凭据的公开 HTTPS 克隆地址（与 git_credential_id 二选一）
ALTER TABLE image_build_task
    ADD COLUMN IF NOT EXISTS public_git_url VARCHAR(1024);

COMMENT ON COLUMN image_build_task.public_git_url IS '公开 HTTPS 克隆 URL（无凭据）；有值时 git_credential_id 为空';
