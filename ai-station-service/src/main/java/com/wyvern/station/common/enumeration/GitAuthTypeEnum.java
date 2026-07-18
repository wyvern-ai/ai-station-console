package com.wyvern.station.common.enumeration;

import org.springframework.util.StringUtils;

/**
 * 功能说明：Git 仓库认证方式枚举，供服务端将字符串 {@code authType} 解析为分支逻辑。
 * <p>取值对应 HTTPS（用户名 + Token/密码）与 SSH（私钥）。</p>
 * <p>API 层 VO 仍使用字符串 {@code authType}，便于灰度与扩展新取值时前后端解耦。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public enum GitAuthTypeEnum {

    /**
     * HTTPS：用户名与 Token 或密码
     */
    HTTPS,

    /**
     * SSH：私钥（及可选 passphrase，存于实体其他字段）
     */
    SSH;

    /**
     * 功能说明：将外部传入的认证方式字符串解析为枚举常量。
     * <p>空串或仅空白时返回 {@link #HTTPS}；无法识别时也回退为 {@link #HTTPS}。</p>
     *
     * @param raw 原始串，大小写不敏感，如 {@code https}、{@code SSH}
     * @return 匹配到的枚举，未匹配时为 {@link #HTTPS}
     */
    public static GitAuthTypeEnum fromString(String raw) {
        if (!StringUtils.hasText(raw)) {
            return HTTPS;
        }
        String u = raw.trim().toUpperCase();
        for (GitAuthTypeEnum e : values()) {
            if (e.name().equals(u)) {
                return e;
            }
        }
        return HTTPS;
    }

    /**
     * 功能说明：判断当前常量是否为 SSH 认证。
     *
     * @return {@code true} 表示 {@link #SSH}
     */
    public boolean isSsh() {
        return this == SSH;
    }
}
