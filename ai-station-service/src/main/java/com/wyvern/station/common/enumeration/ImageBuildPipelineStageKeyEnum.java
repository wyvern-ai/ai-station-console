package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：镜像构建流水线阶段键，与接口模型 {@code ImageBuildPipelineStageResponse.stageKey} 取值一致。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum ImageBuildPipelineStageKeyEnum {

    /**
     * 检出 Git 或拉取 ZIP 上下文。
     */
    CHECKOUT("checkout"),

    /**
     * 内联 Dockerfile 写入（可选阶段）。
     */
    DOCKERFILE("dockerfile"),

    /**
     * Kaniko 构建并推送。
     */
    BUILD("build"),

    /**
     * 收尾占位阶段（无容器日志）。
     */
    FINISH("finish");

    private final String code;
}
