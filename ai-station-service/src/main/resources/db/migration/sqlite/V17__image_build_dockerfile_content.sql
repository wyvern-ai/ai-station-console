-- Git 构建可选：内联 Dockerfile（克隆后写入工作区再 Kaniko）
ALTER TABLE image_build_task
    ADD COLUMN dockerfile_content TEXT;
