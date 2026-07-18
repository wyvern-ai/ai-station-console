package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：应用模板类型枚举
 *
 * <p>区分通用基础模板（可被复用复制）与业务专属模板（针对特定服务预填参数）。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AppTemplateTypeEnum {

    /**
     * 通用模板：内置或可复用的基础模板，可被业务模板继承复制
     */
    GENERIC("generic", "通用模板"),

    /**
     * 业务专属模板：针对特定服务预填参数，部署时几乎无需修改
     */
    BUSINESS("business", "业务专属");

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
    public static AppTemplateTypeEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AppTemplateTypeEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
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
        AppTemplateTypeEnum e = fromCode(code);
        return e != null ? e.displayName : code;
    }
}
