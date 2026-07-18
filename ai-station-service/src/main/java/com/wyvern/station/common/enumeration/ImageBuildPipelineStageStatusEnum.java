package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：镜像构建流水线阶段状态，与接口模型 {@code ImageBuildPipelineStageResponse.status} 取值一致。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum ImageBuildPipelineStageStatusEnum {

    /** 未开始或等待调度 */
    PENDING("PENDING"),

    /** 容器运行中 */
    RUNNING("RUNNING"),

    /** 成功 */
    SUCCEEDED("SUCCEEDED"),

    /** 失败 */
    FAILED("FAILED"),

    /** 已取消 */
    CANCELLED("CANCELLED");

    private final String code;
}
