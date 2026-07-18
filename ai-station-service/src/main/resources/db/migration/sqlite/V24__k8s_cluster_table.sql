-- 多集群支持：将原先 system_config 中扁平的 k8s.* 配置升级为独立的 k8s_cluster 表
-- 同一时刻仅允许一行 active = 1（业务层保证）
-- 注：列名直接用 active（不用 is_active）—— is_ 前缀在 Lombok/MP/Jackson 组合下容易触发映射坑
-- 开发阶段直接重构，不对旧数据做结构兼容：若 system_config 中存在有效 k3s 连接，迁移为 "默认集群"
CREATE TABLE IF NOT EXISTS k8s_cluster (
    id                  INTEGER       PRIMARY KEY AUTOINCREMENT,
    name                VARCHAR(100)  NOT NULL,
    connect_mode        VARCHAR(20)   NOT NULL DEFAULT 'KUBECONFIG',   -- KUBECONFIG | MANUAL
    kubeconfig_content  TEXT,                                           -- 粘贴 kubeconfig 内容（KUBECONFIG 模式使用）
    master_url          VARCHAR(500),                                   -- API Server 地址（MANUAL 模式使用；KUBECONFIG 模式可由后端写回展示）
    token               TEXT,                                           -- Bearer Token（MANUAL 模式可选）
    trust_certs         INTEGER       NOT NULL DEFAULT 0,               -- 是否跳过 TLS 校验（0/1）
    namespace           VARCHAR(100)  NOT NULL DEFAULT 'platform',      -- 该集群下控制台默认命名空间
    active              INTEGER       NOT NULL DEFAULT 0,               -- 全表仅一行为 1（活跃集群标志）
    remark              VARCHAR(255),
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          VARCHAR(50),
    updated_by          VARCHAR(50)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_k8s_cluster_name ON k8s_cluster (name);

-- 迁移旧的 system_config k8s.* 数据：若 kubeconfig-content 非空，优先使用 KUBECONFIG 模式；
-- 否则若 master-url 非空则使用 MANUAL 模式；两者都为空则跳过（留空表由前端首次添加）
INSERT INTO k8s_cluster (name, connect_mode, kubeconfig_content, master_url, token, trust_certs, namespace, active, remark)
SELECT
    '默认集群',
    CASE
        WHEN (SELECT config_value FROM system_config WHERE config_key = 'k8s.kubeconfig-content') IS NOT NULL
         AND length((SELECT config_value FROM system_config WHERE config_key = 'k8s.kubeconfig-content')) > 0
            THEN 'KUBECONFIG'
        ELSE 'MANUAL'
    END,
    (SELECT config_value FROM system_config WHERE config_key = 'k8s.kubeconfig-content'),
    (SELECT config_value FROM system_config WHERE config_key = 'k8s.master-url'),
    (SELECT config_value FROM system_config WHERE config_key = 'k8s.token'),
    CASE WHEN (SELECT config_value FROM system_config WHERE config_key = 'k8s.trust-certs') = 'true' THEN 1 ELSE 0 END,
    COALESCE((SELECT config_value FROM system_config WHERE config_key = 'k8s.namespace'), 'platform'),
    1,
    '由旧版 system_config 迁移'
WHERE
    EXISTS (SELECT 1 FROM system_config WHERE config_key = 'k8s.master-url' AND length(config_value) > 0)
 OR EXISTS (SELECT 1 FROM system_config WHERE config_key = 'k8s.kubeconfig-content' AND length(config_value) > 0);

-- 清除旧 K3s 配置键（已迁移到 k8s_cluster 表）
DELETE FROM system_config WHERE config_key IN (
    'k8s.master-url',
    'k8s.token',
    'k8s.trust-certs',
    'k8s.namespace',
    'k8s.kubeconfig-content'
);
