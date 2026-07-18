package com.wyvern.station.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 功能说明：镜像构建（Kaniko）内置运行时参数，可通过 application.yml / 环境变量覆盖
 */
@Data
@Component
@ConfigurationProperties(prefix = "image-build")
public class ImageBuildProperties {

    /**
     * Kaniko executor 镜像
     */
    private String kanikoExecutorImage = "gcr.io/kaniko-project/executor:v1.23.2";

    /**
     * Git clone init 容器镜像
     */
    private String gitInitImage = "alpine/git:v2.43.0";

    /**
     * ZIP 上下文下载 init 镜像（含 curl、unzip）
     */
    private String zipInitImage = "alpine:3.19";

    /**
     * 并发中的构建任务上限（RUNNING）
     */
    private int maxConcurrentJobs = 5;

    /**
     * 本地上传 ZIP 存储目录（相对或绝对路径）
     */
    private String uploadDir = "data/image-build-uploads";

    /**
     * 集群内 Pod 拉取构建上下文的 Base URL（须能被 Pod 访问到控制台 HTTP），
     * 例如 http://ai-station:8000 或 http://host.docker.internal:8000
     */
    private String contextDownloadBaseUrl = "http://host.docker.internal:8000";

    /**
     * Kaniko Job CPU limit（如 2）
     */
    private String kanikoCpuLimit = "2";

    /**
     * Kaniko Job memory limit（如 4Gi）
     */
    private String kanikoMemoryLimit = "4Gi";

    /**
     * Kaniko 拉取基础镜像时使用的镜像加速地址列表，对应 --registry-mirror 参数。
     * 例如：dockerhub.icu,docker.m.daocloud.io
     */
    private List<String> registryMirrors = new ArrayList<>();
}
