package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ImageBuildStatusEnum {

    PENDING("PENDING", "等待中"),
    RUNNING("RUNNING", "构建中"),
    SUCCEEDED("SUCCEEDED", "成功"),
    FAILED("FAILED", "失败"),
    CANCELLED("CANCELLED", "已取消");

    private final String code;
    private final String displayName;

    public static ImageBuildStatusEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (ImageBuildStatusEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }
}
