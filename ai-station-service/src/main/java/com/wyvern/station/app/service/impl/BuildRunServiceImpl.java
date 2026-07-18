package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.BuildRunFilter;
import com.wyvern.station.adapter.vo.request.BuildRunTriggerRequest;
import com.wyvern.station.adapter.vo.response.BuildRunResponse;
import com.wyvern.station.adapter.vo.response.BuildRunSummaryResponse;
import com.wyvern.station.app.convert.BuildPipelineConvert;
import com.wyvern.station.app.service.BuildRunService;
import com.wyvern.station.common.enumeration.ImageBuildSourceTypeEnum;
import com.wyvern.station.common.enumeration.ImageBuildStatusEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.FilterParser;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.config.ImageBuildProperties;
import com.wyvern.station.infrastructure.dao.BuildPipelineDaoService;
import com.wyvern.station.infrastructure.dao.BuildRunDaoService;
import com.wyvern.station.infrastructure.dao.GitRepositoryCredentialDaoService;
import com.wyvern.station.infrastructure.dao.HarborRegistryDaoService;
import com.wyvern.station.infrastructure.dao.entity.BuildPipelineEntity;
import com.wyvern.station.infrastructure.dao.entity.BuildRunEntity;
import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;
import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;
import com.wyvern.station.infrastructure.imagebuild.BuildJobContext;
import com.wyvern.station.infrastructure.imagebuild.ImageBuildPipelineResolver;
import com.wyvern.station.infrastructure.imagebuild.ImageRepositoryPathResolver;
import com.wyvern.station.infrastructure.imagebuild.KanikoJobSubmitter;
import com.wyvern.station.infrastructure.imagebuild.PublicGitUrlSupport;
import com.wyvern.station.infrastructure.imagebuild.RegistryHostNormalizer;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.github.pagehelper.PageInfo;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatus;
import io.fabric8.kubernetes.client.KubernetesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 功能说明：{@link BuildRunService} 实现，管理构建运行（执行层）。
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BuildRunServiceImpl implements BuildRunService {

    private final BuildPipelineDaoService buildPipelineDaoService;
    private final BuildRunDaoService buildRunDaoService;
    private final HarborRegistryDaoService harborRegistryDaoService;
    private final GitRepositoryCredentialDaoService gitRepositoryCredentialDaoService;
    private final K8sClientHolder k8sClientHolder;
    private final ImageBuildProperties imageBuildProperties;
    private final KanikoJobSubmitter kanikoJobSubmitter;
    private final BuildPipelineConvert buildPipelineConvert;

    @Override
    public PageResponse<BuildRunSummaryResponse> pageSucceeded(int page, int size, BuildRunFilter filter) {
        List<Filter> filters = FilterParser.parseFromObject(filter);
        PageInfo<BuildRunEntity> pi = buildRunDaoService.pageSucceeded(page, size, filters);
        // 批量查流水线名称，避免 N+1
        List<Long> pipelineIds = pi.getList().stream()
                .map(BuildRunEntity::getPipelineId).distinct().collect(Collectors.toList());
        Map<Long, String> nameMap = pipelineIds.isEmpty()
                ? Map.of()
                : buildPipelineDaoService.findByIds(pipelineIds).stream()
                        .collect(Collectors.toMap(BuildPipelineEntity::getId, BuildPipelineEntity::getName));
        return PageResponse.toPageResponseByPageHelper(pi, list -> list.stream().map(r -> {
            BuildRunSummaryResponse s = buildPipelineConvert.toRunSummary(r);
            s.setPipelineName(nameMap.get(r.getPipelineId()));
            return s;
        }).collect(Collectors.toList()));
    }

    @Override
    public PageResponse<BuildRunResponse> pageByPipeline(Long pipelineId, int page, int size) {
        requirePipeline(pipelineId);
        PageInfo<BuildRunEntity> pi = buildRunDaoService.pageByPipeline(pipelineId, page, size);
        return PageResponse.toPageResponseByPageHelper(pi, list -> list.stream()
                .map(r -> toResponse(r, null))
                .collect(Collectors.toList()));
    }

    @Override
    public BuildRunResponse getById(Long pipelineId, Long runId) {
        requirePipeline(pipelineId);
        BuildRunEntity run = requireRun(pipelineId, runId);
        if (ImageBuildStatusEnum.RUNNING.getCode().equals(run.getStatus())) {
            syncSingleRun(run);
            run = buildRunDaoService.findById(runId).orElse(run);
        }
        return toResponse(run, null);
    }

    @Override
    @Transactional
    public BuildRunResponse triggerGit(Long pipelineId, BuildRunTriggerRequest request) {
        assertK8sConnected();
        assertConcurrentLimit();
        // 先加排他锁再读取实体，保证锁定后读到最新状态，防止 run_number 并发重复
        buildPipelineDaoService.lockById(pipelineId);
        BuildPipelineEntity pipeline = requirePipeline(pipelineId);
        if (!ImageBuildSourceTypeEnum.isGit(pipeline.getSourceType())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "该流水线不是 GIT 来源");
        }
        HarborRegistryEntity harbor = requireHarbor(pipeline.getHarborRegistryId());

        String refType = pickRefType(request, pipeline);
        String refName = pickRefName(request, pipeline);
        if (!StringUtils.hasText(refName)) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "请指定 gitRefName 或在流水线配置中设置默认分支");
        }
        assertSafeGitRefName(refName);

        GitRepositoryCredentialEntity git = null;
        String urlForDerived;
        if (StringUtils.hasText(pipeline.getPublicGitUrl())) {
            urlForDerived = PublicGitUrlSupport.normalizePublicHttpsUrl(pipeline.getPublicGitUrl());
        } else {
            git = gitRepositoryCredentialDaoService.findById(pipeline.getGitCredentialId())
                    .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "Git 凭据不存在"));
            urlForDerived = git.getGitUrl();
        }

        String derived = ImageRepositoryPathResolver.repoBaseNameFromGitUrl(urlForDerived);
        String resolvedPath = ImageRepositoryPathResolver.resolve(harbor.getDefaultProjectPrefix(),
                pipeline.getUserRepositoryPath(), derived);
        String imageTag = resolveTag(request != null ? request.getImageTag() : null);
        String registryHost = RegistryHostNormalizer.normalizeHost(harbor.getRegistryUrl());
        String fullRef = registryHost + "/" + resolvedPath + ":" + imageTag;

        String dockerfileContent = request != null && StringUtils.hasText(request.getDockerfileContent())
                ? request.getDockerfileContent()
                : pipeline.getDockerfileContent();

        int runNumber = buildRunDaoService.countRunsByPipeline(pipelineId) + 1;
        BuildRunEntity run = new BuildRunEntity();
        run.setPipelineId(pipelineId);
        run.setRunNumber(runNumber);
        run.setGitRefType(refType);
        run.setGitRefName(refName);
        run.setImageTag(imageTag);
        run.setFullImageReference(fullRef);
        run.setStatus(ImageBuildStatusEnum.PENDING.getCode());
        buildRunDaoService.insert(run);

        String jobName = buildJobName(resolvedPath, run.getId());
        run.setK8sJobName(jobName);
        run.setStatus(ImageBuildStatusEnum.RUNNING.getCode());
        run.setStartedAt(new Date());
        buildRunDaoService.updateEntity(run);

        BuildJobContext ctx = BuildJobContext.builder()
                .runId(run.getId())
                .sourceType(pipeline.getSourceType())
                .publicGitUrl(pipeline.getPublicGitUrl())
                .gitRefName(refName)
                .dockerfilePath(pipeline.getDockerfilePath())
                .dockerfileContent(dockerfileContent)
                .buildArgsJson(pipeline.getBuildArgsJson())
                .resolvedRepositoryPath(resolvedPath)
                .imageTag(imageTag)
                .k8sJobName(jobName)
                .build();

        try {
            kanikoJobSubmitter.createSecretAndJob(ctx, harbor, git, null);
        } catch (HttpMessageException ex) {
            String detail = StringUtils.hasText(ex.getDetails()) ? ex.getDetails() : ex.getMessage();
            log.warn("[BuildRun] GIT 构建提交失败 runId={}: {}", run.getId(), detail);
            markRunFailed(run, detail);
            throw ex;
        } catch (Exception ex) {
            log.error("[BuildRun] GIT 构建提交异常 runId={}", run.getId(), ex);
            markRunFailed(run, ex.getMessage());
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR,
                    "提交构建 Job 失败: " + ex.getMessage());
        }
        return toResponse(buildRunDaoService.findById(run.getId()).orElse(run), null);
    }

    @Override
    @Transactional
    public BuildRunResponse triggerZip(Long pipelineId, String imageTag, MultipartFile zipFile) {
        assertK8sConnected();
        assertConcurrentLimit();
        // 先加排他锁再读取实体，保证锁定后读到最新状态，防止 run_number 并发重复
        buildPipelineDaoService.lockById(pipelineId);
        BuildPipelineEntity pipeline = requirePipeline(pipelineId);
        if (!ImageBuildSourceTypeEnum.isZip(pipeline.getSourceType())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "该流水线不是 ZIP 来源");
        }
        if (zipFile == null || zipFile.isEmpty()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "请上传 ZIP 文件");
        }
        String orig = zipFile.getOriginalFilename();
        if (orig == null || !orig.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "仅支持 .zip 文件");
        }
        HarborRegistryEntity harbor = requireHarbor(pipeline.getHarborRegistryId());

        String baseName = orig;
        int dot = baseName.lastIndexOf('.');
        if (dot > 0) baseName = baseName.substring(0, dot);
        String derived = ImageRepositoryPathResolver.sanitizeSegment(baseName);
        String resolvedPath = ImageRepositoryPathResolver.resolve(
                harbor.getDefaultProjectPrefix(), pipeline.getUserRepositoryPath(), derived);
        String resolvedTag = resolveTag(imageTag);
        String registryHost = RegistryHostNormalizer.normalizeHost(harbor.getRegistryUrl());
        String fullRef = registryHost + "/" + resolvedPath + ":" + resolvedTag;

        String token = UUID.randomUUID().toString().replace("-", "");
        Path uploadRoot = Path.of(imageBuildProperties.getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(uploadRoot);
            zipFile.transferTo(uploadRoot.resolve(token + ".zip"));
        } catch (IOException e) {
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR, "保存 ZIP 失败");
        }

        int runNumber = buildRunDaoService.countRunsByPipeline(pipelineId) + 1;
        BuildRunEntity run = new BuildRunEntity();
        run.setPipelineId(pipelineId);
        run.setRunNumber(runNumber);
        run.setZipOriginalFilename(orig);
        run.setContextDownloadToken(token);
        run.setImageTag(resolvedTag);
        run.setFullImageReference(fullRef);
        run.setStatus(ImageBuildStatusEnum.PENDING.getCode());
        buildRunDaoService.insert(run);

        String jobName = buildJobName(resolvedPath, run.getId());
        run.setK8sJobName(jobName);
        run.setStatus(ImageBuildStatusEnum.RUNNING.getCode());
        run.setStartedAt(new Date());
        buildRunDaoService.updateEntity(run);

        String base = imageBuildProperties.getContextDownloadBaseUrl().replaceAll("/+$", "");
        String contextUrl = base + "/api/v1/image-builds/context/" + token;

        BuildJobContext ctx = BuildJobContext.builder()
                .runId(run.getId())
                .sourceType(pipeline.getSourceType())
                .dockerfilePath(pipeline.getDockerfilePath())
                .dockerfileContent(pipeline.getDockerfileContent())
                .buildArgsJson(pipeline.getBuildArgsJson())
                .resolvedRepositoryPath(resolvedPath)
                .imageTag(resolvedTag)
                .k8sJobName(jobName)
                .build();

        try {
            kanikoJobSubmitter.createSecretAndJob(ctx, harbor, null, contextUrl);
        } catch (Exception ex) {
            String detail = ex instanceof HttpMessageException hme
                    ? (StringUtils.hasText(hme.getDetails()) ? hme.getDetails() : hme.getMessage())
                    : ex.getMessage();
            log.error("[BuildRun] ZIP 构建提交失败 runId={}", run.getId(), ex);
            markRunFailed(run, detail);
            try { Files.deleteIfExists(uploadRoot.resolve(token + ".zip")); } catch (IOException ignored) {}
            if (ex instanceof HttpMessageException hme) throw hme;
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR,
                    "提交构建 Job 失败: " + detail);
        }
        return toResponse(buildRunDaoService.findById(run.getId()).orElse(run), null);
    }

    @Override
    @Transactional
    public void cancel(Long pipelineId, Long runId) {
        requirePipeline(pipelineId);
        BuildRunEntity run = requireRun(pipelineId, runId);
        if (!ImageBuildStatusEnum.RUNNING.getCode().equals(run.getStatus())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "仅运行中的任务可取消");
        }
        try {
            KubernetesClient client = k8sClientHolder.getClient();
            String ns = k8sClientHolder.getEffectiveNamespace();
            client.batch().v1().jobs().inNamespace(ns).withName(run.getK8sJobName()).delete();
            client.secrets().inNamespace(ns).withName("harbor-docker-" + runId).delete();
            client.secrets().inNamespace(ns).withName("git-ssh-" + runId).delete();
        } catch (Exception e) {
            log.warn("[BuildRun] 删除 Job/Secret 时异常（可忽略）: {}", e.getMessage());
        }
        run.setStatus(ImageBuildStatusEnum.CANCELLED.getCode());
        run.setFinishedAt(new Date());
        buildRunDaoService.updateEntity(run);
        deleteZipIfPresent(run);
    }

    @Override
    @Transactional
    public void delete(Long pipelineId, Long runId) {
        requirePipeline(pipelineId);
        BuildRunEntity run = requireRun(pipelineId, runId);
        if (ImageBuildStatusEnum.RUNNING.getCode().equals(run.getStatus())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "运行中的任务请先取消再删除");
        }
        if (StringUtils.hasText(run.getK8sJobName())) {
            try {
                KubernetesClient client = k8sClientHolder.getClientIfPresent();
                if (client != null) {
                    String ns = k8sClientHolder.getEffectiveNamespace();
                    client.batch().v1().jobs().inNamespace(ns).withName(run.getK8sJobName()).delete();
                    client.secrets().inNamespace(ns).withName("harbor-docker-" + runId).delete();
                    client.secrets().inNamespace(ns).withName("git-ssh-" + runId).delete();
                }
            } catch (Exception e) {
                log.warn("[BuildRun] 删除 K8s 资源时异常（可忽略）: {}", e.getMessage());
            }
        }
        deleteZipIfPresent(run);
        buildRunDaoService.deleteById(runId);
    }

    @Override
    public void syncRunningRuns() {
        List<BuildRunEntity> running = buildRunDaoService.listByStatusIn(
                List.of(ImageBuildStatusEnum.RUNNING.getCode()));
        for (BuildRunEntity r : running) {
            try {
                syncSingleRun(r);
            } catch (Exception e) {
                log.warn("[BuildRun] 同步运行 {} 失败: {}", r.getId(), e.getMessage());
            }
        }
    }

    @Override
    public Resource loadContextZip(String token) {
        BuildRunEntity run = buildRunDaoService.findByContextToken(token)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        Path p = Path.of(imageBuildProperties.getUploadDir()).toAbsolutePath().normalize().resolve(token + ".zip");
        if (!Files.isRegularFile(p)) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
        }
        return new FileSystemResource(p);
    }

    // ---- private helpers ----

    private void syncSingleRun(BuildRunEntity run) {
        if (!ImageBuildStatusEnum.RUNNING.getCode().equals(run.getStatus())) return;
        KubernetesClient client = k8sClientHolder.getClientIfPresent();
        if (client == null) return;
        String ns = k8sClientHolder.getEffectiveNamespace();
        Job job = client.batch().v1().jobs().inNamespace(ns).withName(run.getK8sJobName()).get();
        if (job == null) {
            finishRun(run, ImageBuildStatusEnum.FAILED, "K8s Job 不存在");
            return;
        }
        JobStatus st = job.getStatus();
        if (st == null) return;
        Integer succeeded = st.getSucceeded();
        Integer failed = st.getFailed();
        if (succeeded != null && succeeded > 0) {
            finishRun(run, ImageBuildStatusEnum.SUCCEEDED, null);
        } else if (failed != null && failed > 0) {
            String reason = podFailureReason(client, ns, run.getK8sJobName());
            finishRun(run, ImageBuildStatusEnum.FAILED, StringUtils.hasText(reason) ? reason : "构建失败");
        }
    }

    private void finishRun(BuildRunEntity run, ImageBuildStatusEnum status, String failure) {
        run.setStatus(status.getCode());
        run.setFinishedAt(new Date());
        run.setFailureMessage(failure != null ? truncate(failure, 2000) : null);
        buildRunDaoService.updateEntity(run);
        if (status != ImageBuildStatusEnum.RUNNING) {
            deleteZipIfPresent(run);
        }
    }

    private void markRunFailed(BuildRunEntity run, String failureHint) {
        run.setStatus(ImageBuildStatusEnum.FAILED.getCode());
        run.setFinishedAt(new Date());
        run.setFailureMessage(truncate(failureHint != null ? failureHint : "未知错误", 2000));
        buildRunDaoService.updateEntity(run);
    }

    private void deleteZipIfPresent(BuildRunEntity run) {
        if (!StringUtils.hasText(run.getContextDownloadToken())) return;
        try {
            Path p = Path.of(imageBuildProperties.getUploadDir()).toAbsolutePath().normalize()
                    .resolve(run.getContextDownloadToken() + ".zip");
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("[BuildRun] 删除 ZIP 失败: {}", e.getMessage());
        }
    }

    private BuildRunResponse toResponse(BuildRunEntity e, BuildPipelineEntity pipeline) {
        BuildRunResponse r = buildPipelineConvert.toRunResponse(e);

        // K8s 运行时信息：namespace 与构建 Pod 名称
        KubernetesClient client = k8sClientHolder.getClientIfPresent();
        Pod pod = null;
        String ns = null;
        if (client != null) {
            ns = k8sClientHolder.getEffectiveNamespace();
            if (StringUtils.hasText(e.getK8sJobName())) {
                try {
                    pod = client.pods().inNamespace(ns).withLabel("job-name", e.getK8sJobName())
                            .list().getItems().stream().findFirst().orElse(null);
                } catch (Exception ex) {
                    log.debug("[BuildRun] 查询 Pod 失败 runId={}: {}", e.getId(), ex.getMessage());
                }
            }
        }
        r.setK8sNamespace(ns);
        r.setK8sPodName(pod != null && pod.getMetadata() != null ? pod.getMetadata().getName() : null);
        r.setPodPhase(pod != null && pod.getStatus() != null ? pod.getStatus().getPhase() : null);

        // 流水线阶段（需要 sourceType 与 dockerfileContent）
        String sourceType = "";
        String dockerfileContent = null;
        if (pipeline != null) {
            sourceType = pipeline.getSourceType();
            dockerfileContent = pipeline.getDockerfileContent();
        } else {
            BuildPipelineEntity p = buildPipelineDaoService.findById(e.getPipelineId()).orElse(null);
            if (p != null) {
                sourceType = p.getSourceType();
                dockerfileContent = p.getDockerfileContent();
            }
        }
        r.setPipelineStages(ImageBuildPipelineResolver.resolve(sourceType, dockerfileContent, e.getStatus(), pod));
        return r;
    }

    private BuildPipelineEntity requirePipeline(Long pipelineId) {
        return buildPipelineDaoService.findById(pipelineId)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "流水线不存在"));
    }

    private BuildRunEntity requireRun(Long pipelineId, Long runId) {
        BuildRunEntity run = buildRunDaoService.findById(runId)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "运行记录不存在"));
        if (!pipelineId.equals(run.getPipelineId())) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "运行记录不存在");
        }
        return run;
    }

    private HarborRegistryEntity requireHarbor(Long id) {
        return harborRegistryDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "Harbor 不存在"));
    }

    private void assertK8sConnected() {
        if (k8sClientHolder.getClientIfPresent() == null) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
    }

    private void assertConcurrentLimit() {
        long n = buildRunDaoService.countByStatusIn(List.of(ImageBuildStatusEnum.RUNNING.getCode()));
        if (n >= imageBuildProperties.getMaxConcurrentJobs()) {
            throw new HttpMessageException(HttpStatus.TOO_MANY_REQUESTS, CommonExceptionEnum.BAD_REQUEST,
                    "当前运行中构建过多，请稍后重试（上限 " + imageBuildProperties.getMaxConcurrentJobs() + "）");
        }
    }

    private static String pickRefType(BuildRunTriggerRequest req, BuildPipelineEntity pipeline) {
        if (req != null && StringUtils.hasText(req.getGitRefType())) return req.getGitRefType().trim().toLowerCase(Locale.ROOT);
        return StringUtils.hasText(pipeline.getDefaultGitRefType()) ? pipeline.getDefaultGitRefType() : "branch";
    }

    private static String pickRefName(BuildRunTriggerRequest req, BuildPipelineEntity pipeline) {
        if (req != null && StringUtils.hasText(req.getGitRefName())) return req.getGitRefName().trim();
        return pipeline.getDefaultGitRefName();
    }

    private static String resolveTag(String userTag) {
        if (StringUtils.hasText(userTag)) return userTag.trim();
        String ts = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        String rnd = String.format("%06x", new Random().nextInt(0xffffff + 1));
        return ts + "-" + rnd;
    }

    private static String buildJobName(String resolvedRepositoryPath, Long runId) {
        String segment = resolvedRepositoryPath != null ? resolvedRepositoryPath : "";
        int slash = segment.lastIndexOf('/');
        if (slash >= 0) segment = segment.substring(slash + 1);
        String slug = segment.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.length() > 20) slug = slug.substring(0, 20).replaceAll("-+$", "");
        if (slug.isEmpty()) slug = "build";
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String name = "image-build-" + slug + "-" + ts + "-" + runId;
        if (name.length() > 63) name = name.substring(0, 63).replaceAll("-+$", "");
        return name;
    }

    private static void assertSafeGitRefName(String ref) {
        if (!StringUtils.hasText(ref) || ref.length() > 512) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "分支/Tag 名称无效");
        }
        for (int i = 0; i < ref.length(); i++) {
            char c = ref.charAt(i);
            if (c < 32 || c == 127) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "分支/Tag 名称含非法字符");
            }
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String podFailureReason(KubernetesClient client, String ns, String jobName) {
        try {
            Pod pod = client.pods().inNamespace(ns).withLabel("job-name", jobName).list().getItems().stream()
                    .findFirst().orElse(null);
            if (pod == null || pod.getStatus() == null) return null;
            if (pod.getStatus().getContainerStatuses() != null) {
                for (ContainerStatus cs : pod.getStatus().getContainerStatuses()) {
                    if (cs.getState() != null && cs.getState().getTerminated() != null
                            && cs.getState().getTerminated().getMessage() != null) {
                        return cs.getState().getTerminated().getMessage();
                    }
                }
            }
            return pod.getStatus().getReason();
        } catch (Exception e) {
            return null;
        }
    }
}
