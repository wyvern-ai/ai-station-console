-- 重构镜像构建：拆分为 build_pipeline（配置）与 build_run（执行记录）

DROP TABLE IF EXISTS image_build_task;

-- 构建流水线（配置层）
CREATE TABLE build_pipeline (
    id                      BIGSERIAL     PRIMARY KEY,
    name                    VARCHAR(128)  NOT NULL,
    source_type             VARCHAR(20)   NOT NULL,
    git_credential_id       BIGINT        REFERENCES git_repository_credential (id),
    public_git_url          VARCHAR(512),
    harbor_registry_id      BIGINT        NOT NULL REFERENCES harbor_registry (id),
    user_repository_path    VARCHAR(512),
    default_git_ref_type    VARCHAR(20),
    default_git_ref_name    VARCHAR(512),
    dockerfile_path         VARCHAR(512)  NOT NULL DEFAULT 'Dockerfile',
    dockerfile_content      TEXT,
    build_args_json         TEXT,
    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              VARCHAR(50),
    updated_by              VARCHAR(50)
);

CREATE UNIQUE INDEX uq_build_pipeline_name ON build_pipeline (name);
CREATE INDEX idx_build_pipeline_harbor ON build_pipeline (harbor_registry_id);

-- 构建运行记录（执行层）
CREATE TABLE build_run (
    id                      BIGSERIAL     PRIMARY KEY,
    pipeline_id             BIGINT        NOT NULL REFERENCES build_pipeline (id),
    run_number              INT           NOT NULL,
    git_ref_type            VARCHAR(20),
    git_ref_name            VARCHAR(512),
    zip_original_filename   VARCHAR(512),
    context_download_token  VARCHAR(128),
    image_tag               VARCHAR(256)  NOT NULL,
    full_image_reference    VARCHAR(1024),
    git_commit_sha_short    VARCHAR(16),
    status                  VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    k8s_job_name            VARCHAR(256),
    failure_message         TEXT,
    started_at              TIMESTAMP,
    finished_at             TIMESTAMP,
    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by              VARCHAR(50),
    updated_by              VARCHAR(50)
);

CREATE INDEX idx_build_run_pipeline    ON build_run (pipeline_id);
CREATE INDEX idx_build_run_status      ON build_run (status);
CREATE INDEX idx_build_run_created_at  ON build_run (created_at DESC);
CREATE UNIQUE INDEX uq_build_run_number ON build_run (pipeline_id, run_number);
