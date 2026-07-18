-- 将应用模板 category 字段从中文改为英文 code，便于前端枚举映射和国际化
UPDATE app_template SET category = 'middleware'  WHERE category IN ('中间件');
UPDATE app_template SET category = 'app-service' WHERE category IN ('应用服务');
UPDATE app_template SET category = 'gateway'     WHERE category IN ('网关');
UPDATE app_template SET category = 'ai-job'      WHERE category IN ('AI 任务', 'AI任务');
UPDATE app_template SET category = 'batch-job'   WHERE category IN ('批处理任务');
