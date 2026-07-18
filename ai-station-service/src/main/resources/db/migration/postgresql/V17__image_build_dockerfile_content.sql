-- Git 构建可选：内联 Dockerfile（克隆后写入工作区再 Kaniko）
ALTER TABLE image_build_task
    ADD COLUMN IF NOT EXISTS dockerfile_content TEXT;

COMMENT ON COLUMN image_build_task.dockerfile_content IS 'Git 构建可选：内联 Dockerfile 全文；若有值则在 clone 后写入 dockerfile_path 指定路径（覆盖同名文件）';
