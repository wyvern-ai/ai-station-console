-- 镜像构建：支持无需保存凭据的公开 HTTPS 克隆地址（与 git_credential_id 二选一）
ALTER TABLE image_build_task
    ADD COLUMN public_git_url VARCHAR(1024);
