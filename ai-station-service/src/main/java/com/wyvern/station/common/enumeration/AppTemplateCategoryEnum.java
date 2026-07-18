package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：应用模板分类枚举
 *
 * <p>数据库和模板 YAML 中存储英文 {@code code}，前端通过 code 映射显示中文 {@code displayName}。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AppTemplateCategoryEnum {

    /**
     * 中间件：Redis、PostgreSQL、Kafka、MinIO、RustFS、Milvus 等
     */
    MIDDLEWARE("middleware", "中间件"),

    /**
     * 应用服务：通用 Web 服务、模型服务等
     */
    APP_SERVICE("app-service", "应用服务"),

    /**
     * 网关：Nginx 等反向代理
     */
    GATEWAY("gateway", "网关"),

    /**
     * AI 任务：GPU 训练 Job
     */
    AI_JOB("ai-job", "AI 任务"),

    /**
     * 批处理任务：非 GPU 的通用 Job
     */
    BATCH_JOB("batch-job", "批处理任务");

    /**
     * 存入数据库和模板 YAML 的英文 code
     */
    private final String code;

    /**
     * 前端显示用中文名称
     */
    private final String displayName;

    /**
     * 功能说明：根据 code 查找枚举，未匹配时返回 {@code null}
     *
     * @param code 英文 code
     * @return 对应枚举，未找到返回 null
     */
    public static AppTemplateCategoryEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AppTemplateCategoryEnum c : values()) {
            if (c.code.equals(code)) {
                return c;
            }
        }
        return null;
    }

    /**
     * 功能说明：根据 code 获取中文显示名，未匹配时返回原始 code
     *
     * @param code 英文 code
     * @return 中文显示名，未找到时返回 code 本身
     */
    public static String displayNameOf(String code) {
        AppTemplateCategoryEnum cat = fromCode(code);
        return cat != null ? cat.displayName : code;
    }
}
