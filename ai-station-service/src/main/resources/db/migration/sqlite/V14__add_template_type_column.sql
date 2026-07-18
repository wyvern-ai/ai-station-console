-- 为应用模板表新增模板类型字段
-- generic = 通用模板（内置或可复用基础模板）
-- business = 业务专属模板（针对特定服务预填参数的模板）
-- SQLite 的 ALTER TABLE ADD COLUMN 不支持内联 CHECK，CHECK 约束由应用层保障
ALTER TABLE app_template
    ADD COLUMN template_type VARCHAR(20) NOT NULL DEFAULT 'generic';
