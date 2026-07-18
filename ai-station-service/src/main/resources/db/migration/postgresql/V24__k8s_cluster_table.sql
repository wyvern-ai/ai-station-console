-- 多集群支持：将原先 system_config 中扁平的 k8s.* 配置升级为独立的 k8s_cluster 表
-- 同一时刻仅允许一行 active = TRUE（业务层保证）
-- 注：列名直接用 active（不用 is_active）—— is_ 前缀在 Lombok/MP/Jackson 组合下容易触发映射坑
CREATE TABLE IF NOT EXISTS k8s_cluster (
    id                  BIGSERIAL     PRIMARY KEY,
    name                VARCHAR(100)  NOT NULL,
    connect_mode        VARCHAR(20)   NOT NULL DEFAULT 'KUBECONFIG',   -- KUBECONFIG | MANUAL
    kubeconfig_content  TEXT,                                           -- 粘贴 kubeconfig 内容（KUBECONFIG 模式使用）
    master_url          VARCHAR(500),                                   -- API Server 地址
    token               TEXT,                                           -- Bearer Token（MANUAL 模式可选）
    trust_certs         BOOLEAN       NOT NULL DEFAULT FALSE,           -- 是否跳过 TLS 校验
    namespace           VARCHAR(100)  NOT NULL DEFAULT 'platform',      -- 该集群下控制台默认命名空间
    active              BOOLEAN       NOT NULL DEFAULT FALSE,           -- 全表仅一行为 TRUE（活跃集群标志）
    remark              VARCHAR(255),
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          VARCHAR(50),
    updated_by          VARCHAR(50)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_k8s_cluster_name ON k8s_cluster (name);

-- 迁移旧的 system_config k8s.* 数据
INSERT INTO k8s_cluster (name, connect_mode, kubeconfig_content, master_url, token, trust_certs, namespace, active, remark)
SELECT
    '默认集群',
    CASE
        WHEN COALESCE((SELECT config_value FROM system_config WHERE config_key = 'k8s.kubeconfig-content'), '') <> ''
            THEN 'KUBECONFIG'
        ELSE 'MANUAL'
    END,
    NULLIF((SELECT config_value FROM system_config WHERE config_key = 'k8s.kubeconfig-content'), ''),
    NULLIF((SELECT config_value FROM system_config WHERE config_key = 'k8s.master-url'), ''),
    NULLIF((SELECT config_value FROM system_config WHERE config_key = 'k8s.token'), ''),
    COALESCE((SELECT config_value FROM system_config WHERE config_key = 'k8s.trust-certs'), 'false') = 'true',
    COALESCE(NULLIF((SELECT config_value FROM system_config WHERE config_key = 'k8s.namespace'), ''), 'platform'),
    TRUE,
    '由旧版 system_config 迁移'
WHERE
    EXISTS (SELECT 1 FROM system_config WHERE config_key = 'k8s.master-url' AND COALESCE(config_value, '') <> '')
 OR EXISTS (SELECT 1 FROM system_config WHERE config_key = 'k8s.kubeconfig-content' AND COALESCE(config_value, '') <> '');

-- 清除旧 K3s 配置键（已迁移到 k8s_cluster 表）
DELETE FROM system_config WHERE config_key IN (
    'k8s.master-url',
    'k8s.token',
    'k8s.trust-certs',
    'k8s.namespace',
    'k8s.kubeconfig-content'
);

COMMENT ON TABLE k8s_cluster IS '已注册的 K3s/K8s 集群列表，active 唯一一行表示当前活跃集群';
