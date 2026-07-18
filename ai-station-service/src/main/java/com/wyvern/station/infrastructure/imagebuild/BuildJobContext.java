package com.wyvern.station.infrastructure.imagebuild;

import lombok.Builder;
import lombok.Data;

/**
 * 功能说明：提交 Kaniko Job 所需的上下文参数聚合。
 * <p>来自流水线（pipeline）配置层与运行记录（run）执行层的组合数据。</p>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Data
@Builder
public class BuildJobContext {

    /**
     * build_run 主键，用于 Secret 命名。
     */
    private Long runId;

    /**
     * 来源类型，值为 GIT 或 ZIP。
     */
    private String sourceType;

    /**
     * GIT 公开克隆地址（与 git 凭据二选一）。
     */
    private String publicGitUrl;

    /**
     * Git 分支/Tag 名；GIT 源时必填。
     */
    private String gitRefName;

    /**
     * Dockerfile 相对路径，默认值为 {@code Dockerfile}。
     */
    private String dockerfilePath;

    /**
     * 内联 Dockerfile 内容；可选，有值时克隆后覆盖 {@link #dockerfilePath} 指向的文件。
     */
    private String dockerfileContent;

    /**
     * build-arg 键值对的 JSON 字符串。
     */
    private String buildArgsJson;

    /**
     * 镜像 repository path（不含 registry 与 tag），已 resolved。
     */
    private String resolvedRepositoryPath;

    /**
     * 镜像 tag，已 resolved。
     */
    private String imageTag;

    /**
     * K8s Job 名称。
     */
    private String k8sJobName;
}
