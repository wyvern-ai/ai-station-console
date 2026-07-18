-- Harbor 镜像仓凭据（推送目标）
CREATE TABLE IF NOT EXISTS harbor_registry (
    id                      INTEGER       PRIMARY KEY AUTOINCREMENT,
    name                    VARCHAR(100)  NOT NULL,
    registry_url            VARCHAR(512)  NOT NULL,
    default_project_prefix  VARCHAR(256),
    username                VARCHAR(256)  NOT NULL,
    secret                  VARCHAR(2048) NOT NULL,
    is_default              INTEGER       NOT NULL DEFAULT 0,
    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              VARCHAR(50),
    updated_by              VARCHAR(50)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_harbor_registry_name ON harbor_registry (name);

-- 至多一条默认 Harbor（部分唯一索引：SQLite 3.8.9+ 支持 WHERE 子句）
CREATE UNIQUE INDEX IF NOT EXISTS uq_harbor_registry_one_default
    ON harbor_registry (is_default) WHERE is_default = 1;

-- Git 代码源凭据
CREATE TABLE IF NOT EXISTS git_repository_credential (
    id               INTEGER       PRIMARY KEY AUTOINCREMENT,
    name             VARCHAR(100)  NOT NULL,
    git_url          VARCHAR(1024) NOT NULL,
    auth_type        VARCHAR(20)   NOT NULL DEFAULT 'HTTPS',
    username         VARCHAR(256),
    secret           TEXT          NOT NULL,
    ssh_passphrase   VARCHAR(512),
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by       VARCHAR(50),
    updated_by       VARCHAR(50)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_git_repository_credential_name ON git_repository_credential (name);

-- 镜像构建任务
CREATE TABLE IF NOT EXISTS image_build_task (
    id                        INTEGER       PRIMARY KEY AUTOINCREMENT,
    source_type               VARCHAR(20)   NOT NULL,
    git_credential_id         INTEGER       REFERENCES git_repository_credential (id),
    harbor_registry_id        INTEGER       NOT NULL REFERENCES harbor_registry (id),
    git_ref_type              VARCHAR(20),
    git_ref_name              VARCHAR(512),
    zip_original_filename     VARCHAR(512),
    context_download_token    VARCHAR(128),
    user_repository_path      VARCHAR(512),
    resolved_repository_path  VARCHAR(512)  NOT NULL,
    user_tag                  VARCHAR(256),
    resolved_tag              VARCHAR(256)  NOT NULL,
    full_image_reference      VARCHAR(1024),
    dockerfile_path           VARCHAR(512)  NOT NULL DEFAULT 'Dockerfile',
    build_args_json           TEXT,
    git_commit_sha_short      VARCHAR(16),
    status                    VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    k8s_job_name              VARCHAR(256),
    failure_message           TEXT,
    log_tail                  TEXT,
    started_at                TIMESTAMP,
    finished_at               TIMESTAMP,
    created_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by                VARCHAR(50),
    updated_by                VARCHAR(50)
);

CREATE INDEX IF NOT EXISTS idx_image_build_task_status     ON image_build_task (status);
CREATE INDEX IF NOT EXISTS idx_image_build_task_created_at ON image_build_task (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_image_build_task_harbor     ON image_build_task (harbor_registry_id);
