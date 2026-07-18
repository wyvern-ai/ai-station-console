-- SSH 主机连接凭据
CREATE TABLE IF NOT EXISTS ssh_credential (
    id           INTEGER       PRIMARY KEY AUTOINCREMENT,
    name         VARCHAR(100)  NOT NULL,
    host         VARCHAR(255)  NOT NULL,
    port         INTEGER       NOT NULL DEFAULT 22,
    username     VARCHAR(100)  NOT NULL,
    auth_type    VARCHAR(20)   NOT NULL DEFAULT 'PASSWORD',   -- PASSWORD | PRIVATE_KEY
    secret       TEXT,                                        -- 明文存储：密码 或 私钥内容（生产环境建议启用数据库级加密）
    passphrase   VARCHAR(500),                                -- 私钥加密口令（可选）
    visibility   VARCHAR(10)   NOT NULL DEFAULT 'PRIVATE',   -- PRIVATE: 仅创建人可见  SHARED: 所有人可见
    del_flag     INTEGER       NOT NULL DEFAULT 0,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by   VARCHAR(50),
    updated_by   VARCHAR(50)
);

-- 同一创建人下名称唯一（软删除不参与唯一索引）
CREATE UNIQUE INDEX IF NOT EXISTS uq_ssh_credential_name
    ON ssh_credential (name, created_by) WHERE del_flag = 0;
