-- K3s 连接参数：支持启动后通过系统设置页面动态配置接入
-- config_value 默认为空字符串，代表"未配置"
INSERT INTO system_config (config_key, config_value, description) VALUES
    ('k8s.master-url',   '', 'K3s API Server 地址，例如 https://192.168.1.100:6443'),
    ('k8s.token',        '', 'K3s 访问 Token（Bearer Token），为空时使用 kubeconfig 或 ServiceAccount'),
    ('k8s.trust-certs',  'false', '是否跳过 TLS 证书验证（仅开发或自签名证书环境使用）'),
    ('k8s.namespace',    'ai-station', 'K3s 默认命名空间')
ON CONFLICT (config_key) DO NOTHING;

COMMENT ON TABLE system_config IS '系统配置表（含 K3s 连接参数，支持运行时动态更新）';
