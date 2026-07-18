package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：应用模板状态枚举
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AppTemplateStatusEnum {

    /**
     * 启用：模板对外可见，可用于创建部署
     */
    ACTIVE("active", "启用"),

    /**
     * 禁用：模板隐藏，不可用于创建新部署
     */
    INACTIVE("inactive", "禁用");

    /**
     * 存入数据库的英文 code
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
    public static AppTemplateStatusEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AppTemplateStatusEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 功能说明：根据 code 获取中文显示名，未匹配时返回原始 code。
     *
     * @param code 英文 code
     * @return 中文显示名，未找到时返回 code 本身
     */
    public static String displayNameOf(String code) {
        AppTemplateStatusEnum e = fromCode(code);
        return e != null ? e.displayName : code;
    }
}
