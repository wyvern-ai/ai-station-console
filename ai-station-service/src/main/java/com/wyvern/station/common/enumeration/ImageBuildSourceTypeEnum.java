package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：镜像构建任务上下文来源类型，与数据表 {@code image_build_task.source_type} 列取值一致。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum ImageBuildSourceTypeEnum {

    /**
     * Git 仓库克隆。
     */
    GIT("GIT"),

    /**
     * 上传 ZIP 包。
     */
    ZIP("ZIP");

    private final String code;

    /**
     * 是否为 Git 来源。
     *
     * @param code 持久化或请求中的来源类型字符串
     * @return 为 {@link #GIT} 时返回 {@code true}
     */
    public static boolean isGit(String code) {
        return GIT.code.equals(code);
    }

    /**
     * 是否为 ZIP 来源。
     *
     * @param code 持久化或请求中的来源类型字符串
     * @return 为 {@link #ZIP} 时返回 {@code true}
     */
    public static boolean isZip(String code) {
        return ZIP.code.equals(code);
    }
}
