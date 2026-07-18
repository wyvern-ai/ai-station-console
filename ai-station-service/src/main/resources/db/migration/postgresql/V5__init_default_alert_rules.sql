INSERT INTO alert_rule (name, rule_type, level, threshold, duration_sec, enabled, description) VALUES
('容器 OOMKilled', 'OOM_KILLED', 'high', NULL, 0, TRUE, '容器因内存不足被强制终止'),
('容器重启超阈值', 'RESTART_LIMIT', 'high', 3, 3600, TRUE, '1小时内重启次数超过3次'),
('节点内存超限', 'MEMORY_HIGH', 'medium', 85, 300, TRUE, '节点内存使用率超过85%持续5分钟'),
('Pod 长时间 Pending', 'POD_PENDING', 'medium', NULL, 300, TRUE, 'Pod 处于 Pending 状态超过5分钟'),
('节点 NotReady', 'NODE_NOT_READY', 'high', NULL, 60, TRUE, '节点状态变为 NotReady'),
('GPU 温度过高', 'GPU_TEMP_HIGH', 'medium', 85, 60, TRUE, 'GPU 温度超过85°C持续1分钟'),
('Job 执行失败', 'JOB_FAILED', 'medium', NULL, 0, TRUE, 'Job 状态变为 Failed');
