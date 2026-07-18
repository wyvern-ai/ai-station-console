-- K3s 连接方式扩展：支持粘贴 kubeconfig 内容（含客户端证书认证）
-- kubeconfig-content 存储原始 kubeconfig YAML 文本，init 时优先使用
INSERT INTO system_config (config_key, config_value, description) VALUES
    ('k8s.kubeconfig-content', '', 'K3s kubeconfig 内容（粘贴模式），非空时优先于 master-url + token 方式')
ON CONFLICT (config_key) DO NOTHING;
