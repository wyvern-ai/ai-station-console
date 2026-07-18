package com.wyvern.station.infrastructure.imagebuild;

import com.wyvern.station.common.enumeration.GitAuthTypeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.config.ImageBuildProperties;
import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;
import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.fabric8.kubernetes.api.model.Container;
import io.fabric8.kubernetes.api.model.ContainerBuilder;
import io.fabric8.kubernetes.api.model.EnvVarBuilder;
import io.fabric8.kubernetes.api.model.ObjectMetaBuilder;
import io.fabric8.kubernetes.api.model.PodSpec;
import io.fabric8.kubernetes.api.model.PodSpecBuilder;
import io.fabric8.kubernetes.api.model.PodTemplateSpec;
import io.fabric8.kubernetes.api.model.PodTemplateSpecBuilder;
import io.fabric8.kubernetes.api.model.Quantity;
import io.fabric8.kubernetes.api.model.ResourceRequirementsBuilder;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.SecretBuilder;
import io.fabric8.kubernetes.api.model.Volume;
import io.fabric8.kubernetes.api.model.VolumeBuilder;
import io.fabric8.kubernetes.api.model.VolumeMount;
import io.fabric8.kubernetes.api.model.VolumeMountBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobBuilder;
import io.fabric8.kubernetes.api.model.batch.v1.JobSpec;
import io.fabric8.kubernetes.api.model.batch.v1.JobSpecBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 功能说明：在集群默认命名空间内创建镜像构建所需的 Kubernetes Secret（Harbor {@code config.json}、可选 Git SSH 私钥）
 * 与 Kaniko Job；由 init 容器准备 {@code /workspace} 上下文后执行推送。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KanikoJobSubmitter {

    private final K8sClientHolder k8sClientHolder;
    private final ImageBuildProperties imageBuildProperties;
    private final ObjectMapper objectMapper;

    /**
     * 功能说明：按 {@link BuildJobContext} 组装 Pod 并提交 Kaniko Job。
     *
     * @param ctx                构建参数上下文（来自 pipeline + run）
     * @param harbor             推送目标 Harbor 凭据
     * @param git                Git 仓库凭据；ZIP 源时可为 {@code null}
     * @param contextDownloadUrl ZIP 构建时的上下文下载 URL；GIT 源时可为 {@code null}
     * @throws HttpMessageException 参数非法或 K8s 资源创建失败时抛出
     */
    public void createSecretAndJob(BuildJobContext ctx,
                                   HarborRegistryEntity harbor,
                                   GitRepositoryCredentialEntity git,
                                   String contextDownloadUrl) {
        KubernetesClient client = k8sClientHolder.getClient();
        String ns = k8sClientHolder.getEffectiveNamespace();
        Long runId = ctx.getRunId();
        String jobName = ctx.getK8sJobName();

        // ── Harbor docker config secret ──────────────────────────────────────
        String registryHost = RegistryHostNormalizer.normalizeHost(harbor.getRegistryUrl());
        String dockerConfig = buildDockerConfig(registryHost, harbor.getUsername(), harbor.getSecret());
        String dockerSecretName = "harbor-docker-" + runId;
        client.secrets().inNamespace(ns).resource(buildOpaqueSecret(dockerSecretName, ns, runId,
                Map.of("config.json", dockerConfig))).createOrReplace();

        // ── Git SSH secret（仅 SSH 认证时）──────────────────────────────────
        String gitSshSecretName = null;
        if ("GIT".equals(ctx.getSourceType()) && git != null
                && GitAuthTypeEnum.fromString(git.getAuthType()).isSsh()) {
            gitSshSecretName = "git-ssh-" + runId;
            byte[] keyBytes = GitSshKeyPreparer.toUnencryptedPrivateKeyBytes(git.getSecret(), git.getSshPassphrase());
            client.secrets().inNamespace(ns).resource(buildOpaqueSecret(gitSshSecretName, ns, runId,
                    Map.of("id_rsa", new String(keyBytes, StandardCharsets.UTF_8)))).createOrReplace();
        }

        // ── Volumes & mounts ─────────────────────────────────────────────────
        List<Volume> volumes = new ArrayList<>();
        List<VolumeMount> kanikoMounts = new ArrayList<>();
        volumes.add(emptyDirVolume("workspace"));
        kanikoMounts.add(volumeMount("workspace", "/workspace"));
        volumes.add(secretVolume("docker-config", dockerSecretName));
        kanikoMounts.add(volumeMount("docker-config", "/kaniko/.docker"));
        if (gitSshSecretName != null) {
            volumes.add(new VolumeBuilder().withName("git-ssh-key")
                    .withNewSecret().withSecretName(gitSshSecretName)
                    .addNewItem().withKey("id_rsa").withPath("id_rsa").endItem()
                    .endSecret().build());
        }

        // ── Init containers ──────────────────────────────────────────────────
        String destination = registryHost + "/" + ctx.getResolvedRepositoryPath() + ":" + ctx.getImageTag();
        List<Container> initContainers = buildInitContainers(ctx, git, client, ns, runId, volumes, contextDownloadUrl);

        // ── Kaniko main container ─────────────────────────────────────────────
        List<String> kanikoArgs = buildKanikoArgs(ctx, destination);
        Container kaniko = new ContainerBuilder()
                .withName("kaniko")
                .withImage(imageBuildProperties.getKanikoExecutorImage())
                .withArgs(kanikoArgs)
                .withVolumeMounts(kanikoMounts)
                .withResources(new ResourceRequirementsBuilder()
                        .addToLimits("cpu", new Quantity(imageBuildProperties.getKanikoCpuLimit()))
                        .addToLimits("memory", new Quantity(imageBuildProperties.getKanikoMemoryLimit()))
                        .build())
                .addToEnv(new EnvVarBuilder().withName("DOCKER_CONFIG").withValue("/kaniko/.docker").build())
                .build();

        // ── Assemble & submit Job ─────────────────────────────────────────────
        PodSpec podSpec = new PodSpecBuilder()
                .withRestartPolicy("Never")
                .withInitContainers(initContainers)
                .withContainers(kaniko)
                .withVolumes(volumes)
                .build();
        PodTemplateSpec template = new PodTemplateSpecBuilder()
                .withNewMetadata()
                .addToLabels("app", "ai-station-kaniko")
                .addToLabels("task-id", String.valueOf(runId))
                .endMetadata()
                .withSpec(podSpec)
                .build();
        JobSpec jobSpec = new JobSpecBuilder()
                .withBackoffLimit(0)
                .withTtlSecondsAfterFinished(3600)
                .withTemplate(template)
                .build();
        Job job = new JobBuilder()
                .withMetadata(new ObjectMetaBuilder()
                        .withName(jobName).withNamespace(ns)
                        .addToLabels("app", "ai-station-image-build")
                        .addToLabels("task-id", String.valueOf(runId))
                        .build())
                .withSpec(jobSpec)
                .build();

        client.batch().v1().jobs().inNamespace(ns).resource(job).create();
        log.info("[Kaniko] 已创建 Job {} namespace={} destination={}", jobName, ns, destination);
    }

    // ── private: init container assembly ─────────────────────────────────────

    /**
     * 功能说明：按 {@code sourceType} 构建 init 容器列表；GIT 源时还会在 {@code volumes} 中追加 inline-Dockerfile Volume。
     */
    private List<Container> buildInitContainers(BuildJobContext ctx,
                                                GitRepositoryCredentialEntity git,
                                                KubernetesClient client,
                                                String ns,
                                                Long runId,
                                                List<Volume> volumes,
                                                String contextDownloadUrl) {
        List<Container> initContainers = new ArrayList<>();
        if ("GIT".equals(ctx.getSourceType())) {
            initContainers.add(buildGitCloneContainer(ctx, git));
            if (StringUtils.hasText(ctx.getDockerfileContent())) {
                initContainers.add(buildInlineDockerfileContainer(ctx, client, ns, runId, volumes));
            }
        } else if ("ZIP".equals(ctx.getSourceType())) {
            initContainers.add(buildZipFetchContainer(contextDownloadUrl));
        } else {
            throw internalError("不支持的 sourceType: " + ctx.getSourceType());
        }
        return initContainers;
    }

    /**
     * 功能说明：构建 git-clone init 容器（HTTPS Token 或 SSH 私钥认证）。
     * <p>SSH 场景下会挂载父方法已创建的 {@code git-ssh-key} Volume。</p>
     */
    private Container buildGitCloneContainer(BuildJobContext ctx,
                                             GitRepositoryCredentialEntity git) {
        boolean hasCred = git != null;
        boolean hasPublic = StringUtils.hasText(ctx.getPublicGitUrl());
        if (!hasCred && !hasPublic) {
            throw internalError("Git 构建缺少凭据或公开克隆地址");
        }
        String branch = ctx.getGitRefName();
        ContainerBuilder b = new ContainerBuilder()
                .withName("git-clone")
                .withImage(imageBuildProperties.getGitInitImage())
                .addNewVolumeMount().withName("workspace").withMountPath("/workspace").endVolumeMount();

        if (hasCred) {
            GitRepositoryCredentialEntity cred = Objects.requireNonNull(git);
            if (GitAuthTypeEnum.fromString(cred.getAuthType()).isSsh()) {
                b.addNewVolumeMount().withName("git-ssh-key").withMountPath("/gitssh").endVolumeMount();
                b.withCommand("sh", "-c", buildSshGitCloneScript(branch, cred.getGitUrl().trim()));
            } else {
                String cloneUrl = buildCloneUrl(cred.getGitUrl(), cred.getUsername(), cred.getSecret());
                b.withCommand("sh", "-c",
                        "set -e && rm -rf /workspace/* /workspace/.[!.]* 2>/dev/null || true && "
                                + "git clone --depth 1 -b \"" + shellQuote(branch) + "\" \"" + cloneUrl + "\" /workspace");
            }
        } else {
            b.addNewEnv().withName("GIT_CLONE_URL").withValue(ctx.getPublicGitUrl()).endEnv()
             .addNewEnv().withName("GIT_CLONE_REF").withValue(branch).endEnv()
             .withCommand("sh", "-c",
                     "set -e && rm -rf /workspace/* /workspace/.[!.]* 2>/dev/null || true && "
                             + "git clone --depth 1 -b \"$GIT_CLONE_REF\" \"$GIT_CLONE_URL\" /workspace");
        }
        return b.build();
    }

    /**
     * 功能说明：创建 inline Dockerfile Secret 并返回 write-dockerfile init 容器；同时向 {@code volumes} 追加对应 Volume。
     */
    private Container buildInlineDockerfileContainer(BuildJobContext ctx,
                                                     KubernetesClient client,
                                                     String ns,
                                                     Long runId,
                                                     List<Volume> volumes) {
        String dfSecretName = "dockerfile-inline-" + runId;
        client.secrets().inNamespace(ns).resource(
                buildOpaqueSecret(dfSecretName, ns, runId, Map.of("Dockerfile", ctx.getDockerfileContent()))
        ).create();
        volumes.add(new VolumeBuilder().withName("inline-dockerfile")
                .withNewSecret().withSecretName(dfSecretName)
                .addNewItem().withKey("Dockerfile").withPath("Dockerfile").endItem()
                .endSecret().build());

        String rel = ctx.getDockerfilePath() != null ? ctx.getDockerfilePath().trim() : "Dockerfile";
        while (rel.startsWith("/")) rel = rel.substring(1);
        if (rel.contains("..")) throw badRequest("Dockerfile 路径非法：不能包含 ..");
        String writeScript = "set -e && REL='" + shellQuote(rel) + "' && "
                + "mkdir -p \"/workspace/$(dirname \"$REL\")\" && cp /inline/Dockerfile \"/workspace/$REL\"";
        return new ContainerBuilder()
                .withName("write-dockerfile")
                .withImage(imageBuildProperties.getGitInitImage())
                .withCommand("sh", "-c", writeScript)
                .addNewVolumeMount().withName("workspace").withMountPath("/workspace").endVolumeMount()
                .addNewVolumeMount().withName("inline-dockerfile").withMountPath("/inline").endVolumeMount()
                .build();
    }

    /**
     * 功能说明：构建 ZIP 上下文拉取 init 容器（curl + unzip）。
     */
    private Container buildZipFetchContainer(String contextDownloadUrl) {
        String url = contextDownloadUrl != null ? contextDownloadUrl : "";
        String script = "set -e && apk add --no-cache curl unzip >/dev/null && "
                + "curl -fsSL '" + shellQuote(url) + "' -o /tmp/ctx.zip && "
                + "unzip -q -o /tmp/ctx.zip -d /workspace";
        return new ContainerBuilder()
                .withName("fetch-context")
                .withImage(imageBuildProperties.getZipInitImage())
                .withCommand("sh", "-c", script)
                .addNewVolumeMount().withName("workspace").withMountPath("/workspace").endVolumeMount()
                .build();
    }

    // ── private: kaniko args ──────────────────────────────────────────────────

    /**
     * 功能说明：组装 Kaniko 执行器的命令行参数列表，包含 dockerfile、destination、mirror、build-arg 等。
     */
    private List<String> buildKanikoArgs(BuildJobContext ctx, String destination) {
        List<String> args = new ArrayList<>();
        String kanikoDockerfile = StringUtils.hasText(ctx.getDockerfilePath())
                ? ctx.getDockerfilePath().trim() : "Dockerfile";
        while (kanikoDockerfile.startsWith("/")) kanikoDockerfile = kanikoDockerfile.substring(1);
        args.add("--dockerfile=" + kanikoDockerfile);
        args.add("--context=dir:///workspace");
        args.add("--destination=" + destination);
        args.add("--verbosity=info");
        for (String mirror : imageBuildProperties.getRegistryMirrors()) {
            if (StringUtils.hasText(mirror)) {
                args.add("--registry-mirror=" + mirror.trim());
            }
        }
        if (StringUtils.hasText(ctx.getBuildArgsJson())) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, String> buildArgs = objectMapper.readValue(ctx.getBuildArgsJson(), Map.class);
                if (buildArgs != null) {
                    for (Map.Entry<String, String> e : buildArgs.entrySet()) {
                        if (StringUtils.hasText(e.getKey()) && e.getValue() != null) {
                            args.add("--build-arg");
                            args.add(e.getKey() + "=" + e.getValue());
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[Kaniko] 解析 buildArgsJson 失败: {}", e.getMessage());
            }
        }
        return args;
    }

    // ── private: K8s resource builders ───────────────────────────────────────

    /**
     * 功能说明：创建 Opaque Secret，{@code stringData} 由调用方按需传入。
     */
    private static Secret buildOpaqueSecret(String name, String ns, Long runId, Map<String, String> data) {
        SecretBuilder b = new SecretBuilder()
                .withNewMetadata()
                .withName(name).withNamespace(ns)
                .addToLabels("app", "ai-station-image-build")
                .addToLabels("task-id", String.valueOf(runId))
                .endMetadata()
                .withType("Opaque");
        data.forEach(b::addToStringData);
        return b.build();
    }

    private static Volume emptyDirVolume(String name) {
        return new VolumeBuilder().withName(name).withNewEmptyDir().endEmptyDir().build();
    }

    private static Volume secretVolume(String name, String secretName) {
        return new VolumeBuilder().withName(name).withNewSecret().withSecretName(secretName).endSecret().build();
    }

    private static VolumeMount volumeMount(String name, String mountPath) {
        return new VolumeMountBuilder().withName(name).withMountPath(mountPath).build();
    }

    // ── private: utilities ────────────────────────────────────────────────────

    /**
     * 功能说明：将字符串转为可嵌入 {@code sh -c} 单引号脚本的片段（单引号按 shell 约定转义）。
     */
    private static String shellQuote(String s) {
        if (s == null) return "";
        return s.replace("'", "'\"'\"'");
    }

    /**
     * 功能说明：生成 git-clone init 容器的 SSH 克隆脚本。
     */
    private static String buildSshGitCloneScript(String branch, String cloneUrl) {
        String b = shellQuote(branch);
        String u = shellQuote(cloneUrl);
        return "set -e && mkdir -p /root/.ssh && cp /gitssh/id_rsa /root/.ssh/id_rsa && chmod 600 /root/.ssh/id_rsa && "
                + "printf '%s\\n' 'Host *' '  StrictHostKeyChecking no' '  UserKnownHostsFile /dev/null' > /root/.ssh/config && "
                + "chmod 600 /root/.ssh/config && "
                + "export GIT_SSH_COMMAND=\"ssh -i /root/.ssh/id_rsa -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null\" && "
                + "rm -rf /workspace/* /workspace/.[!.]* 2>/dev/null || true && "
                + "git clone --depth 1 -b \"" + b + "\" \"" + u + "\" /workspace";
    }

    /**
     * 功能说明：将 HTTPS Git URL 与凭据编码为带 {@code user:token@} 的克隆 URL。
     */
    private static String buildCloneUrl(String gitUrl, String username, String token) {
        try {
            String u = gitUrl.trim();
            if (!u.contains("://")) u = "https://" + u;
            URI uri = URI.create(u);
            if (!StringUtils.hasText(token)) {
                return new URI(uri.getScheme(), null, uri.getHost(), uri.getPort(),
                        uri.getPath(), uri.getQuery(), uri.getFragment()).toASCIIString();
            }
            String user = StringUtils.hasText(username) ? username : "oauth2";
            String userInfo = URLEncoder.encode(user, StandardCharsets.UTF_8) + ":"
                    + URLEncoder.encode(token, StandardCharsets.UTF_8);
            return new URI(uri.getScheme(), userInfo, uri.getHost(), uri.getPort(),
                    uri.getPath(), uri.getQuery(), uri.getFragment()).toASCIIString();
        } catch (Exception e) {
            throw badRequest("无效的 Git URL：" + e.getMessage());
        }
    }

    /**
     * 功能说明：生成 Docker/Kaniko 使用的 {@code config.json} 内容。
     */
    private String buildDockerConfig(String host, String username, String password) {
        try {
            String auth = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8));
            Map<String, Object> inner = new HashMap<>();
            inner.put("username", username);
            inner.put("password", password);
            inner.put("auth", auth);
            Map<String, Object> root = new HashMap<>();
            root.put("auths", Map.of(host, inner));
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            throw internalError("生成 Docker 配置失败：" + e.getMessage());
        }
    }

    private static HttpMessageException badRequest(String details) {
        return new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, details);
    }

    private static HttpMessageException internalError(String details) {
        return new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR, details);
    }
}
