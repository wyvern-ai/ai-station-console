-- 将默认命名空间从 ai-station 改为 platform
UPDATE system_config SET config_value = 'platform' WHERE config_key = 'k8s.namespace'         AND config_value = 'ai-station';
UPDATE system_config SET config_value = 'platform' WHERE config_key = 'k8s.default_namespace' AND config_value = 'ai-station';
