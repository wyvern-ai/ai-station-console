package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：告警级别枚举
 *
 * <p>数据库存储英文 {@code code}，前端通过后端接口获取 {@code displayName} 展示中文。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AlertLevelEnum {

    HIGH("high", "高"),
    MEDIUM("medium", "中"),
    LOW("low", "低");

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
    public static AlertLevelEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AlertLevelEnum e : values()) {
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
        AlertLevelEnum e = fromCode(code);
        return e != null ? e.displayName : code;
    }
}
