package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.BuildPipelineCreateRequest;
import com.wyvern.station.adapter.vo.response.BuildPipelineResponse;
import com.wyvern.station.adapter.vo.response.BuildRunSummaryResponse;
import com.wyvern.station.adapter.vo.response.ImageBuildPipelineStageResponse;
import com.wyvern.station.app.convert.BuildPipelineConvert;
import com.wyvern.station.app.service.BuildPipelineService;
import com.wyvern.station.common.enumeration.ImageBuildStatusEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.dao.BuildPipelineDaoService;
import com.wyvern.station.infrastructure.dao.BuildRunDaoService;
import com.wyvern.station.infrastructure.dao.HarborRegistryDaoService;
import com.wyvern.station.infrastructure.dao.entity.BuildPipelineEntity;
import com.wyvern.station.infrastructure.dao.entity.BuildRunEntity;
import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;
import com.wyvern.station.infrastructure.imagebuild.ImageBuildPipelineResolver;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.PageInfo;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 功能说明：{@link BuildPipelineService} 实现，管理构建流水线（配置层）。
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BuildPipelineServiceImpl implements BuildPipelineService {

    private final BuildPipelineDaoService buildPipelineDaoService;
    private final BuildRunDaoService buildRunDaoService;
    private final HarborRegistryDaoService harborRegistryDaoService;
    private final BuildPipelineConvert buildPipelineConvert;
    private final ObjectMapper objectMapper;
    private final K8sClientHolder k8sClientHolder;

    @Override
    public PageResponse<BuildPipelineResponse> page(int page, int size) {
        PageInfo<BuildPipelineEntity> pi = buildPipelineDaoService.page(page, size);
        List<BuildPipelineEntity> entities = pi.getList();

        // 批量查询，消除 N+1（run 数据 + 计数 + harbor 名称）
        List<Long> pipelineIds = entities.stream().map(BuildPipelineEntity::getId).collect(Collectors.toList());
        Map<Long, BuildRunEntity> latestRunMap = buildRunDaoService.findLatestRunByPipelineIds(pipelineIds);
        Map<Long, Integer> countMap = buildRunDaoService.countByPipelineIds(pipelineIds);
        List<Long> harborIds = entities.stream().map(BuildPipelineEntity::getHarborRegistryId)
                .distinct().collect(Collectors.toList());
        Map<Long, HarborRegistryEntity> harborMap = harborRegistryDaoService.findByIds(harborIds);

        return PageResponse.toPageResponseByPageHelper(pi, list -> list.stream()
                .map(e -> toResponse(e, latestRunMap.get(e.getId()),
                        countMap.getOrDefault(e.getId(), 0),
                        harborMap.get(e.getHarborRegistryId())))
                .collect(Collectors.toList()));
    }

    @Override
    public BuildPipelineResponse getById(Long id) {
        BuildPipelineEntity entity = buildPipelineDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        BuildRunEntity latestRun = buildRunDaoService.findLatestRunByPipelineIds(List.of(id)).get(id);
        int totalRuns = buildRunDaoService.countRunsByPipeline(id);
        HarborRegistryEntity harbor = harborRegistryDaoService.findById(entity.getHarborRegistryId()).orElse(null);
        return toResponse(entity, latestRun, totalRuns, harbor);
    }

    @Override
    @Transactional
    public BuildPipelineResponse create(BuildPipelineCreateRequest request) {
        validateRequest(request);
        if (buildPipelineDaoService.existsByName(request.getName().trim())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "流水线名称已存在：" + request.getName().trim());
        }
        BuildPipelineEntity entity = new BuildPipelineEntity();
        applyRequest(entity, request);
        buildPipelineDaoService.insert(entity);
        HarborRegistryEntity harbor = harborRegistryDaoService.findById(entity.getHarborRegistryId()).orElse(null);
        return toResponse(entity, null, 0, harbor);
    }

    @Override
    @Transactional
    public void update(Long id, BuildPipelineCreateRequest request) {
        BuildPipelineEntity entity = buildPipelineDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        validateRequest(request);
        String newName = request.getName().trim();
        if (!newName.equals(entity.getName()) && buildPipelineDaoService.existsByName(newName)) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "流水线名称已存在：" + newName);
        }
        applyRequest(entity, request);
        buildPipelineDaoService.updateEntity(entity);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        buildPipelineDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        long running = buildRunDaoService.countByPipelineIdAndStatusIn(
                id, List.of(ImageBuildStatusEnum.RUNNING.getCode()));
        if (running > 0) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "该流水线存在运行中的构建任务，请先取消后再删除");
        }
        buildRunDaoService.deleteByPipelineId(id);
        buildPipelineDaoService.deleteById(id);
    }

    // ---- private helpers ----

    /**
     * 功能说明：校验请求中的 Harbor 与 sourceType 合法性
     *
     * @param request 创建/更新请求
     */
    private void validateRequest(BuildPipelineCreateRequest request) {
        harborRegistryDaoService.findById(request.getHarborRegistryId())
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND, "Harbor 不存在"));
        String sourceType = request.getSourceType() != null ? request.getSourceType().toUpperCase() : "";
        if (!"GIT".equals(sourceType) && !"ZIP".equals(sourceType)) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "sourceType 须为 GIT 或 ZIP");
        }
        String dfPath = StringUtils.hasText(request.getDockerfilePath()) ? request.getDockerfilePath().trim() : "Dockerfile";
        if (dfPath.contains("..")) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "Dockerfile 路径不能包含 ..");
        }
    }

    /**
     * 功能说明：将请求字段应用到实体，create 与 update 复用
     *
     * @param entity  待填充的实体
     * @param request 创建/更新请求
     */
    private void applyRequest(BuildPipelineEntity entity, BuildPipelineCreateRequest request) {
        entity.setName(request.getName().trim());
        entity.setSourceType(request.getSourceType().toUpperCase());
        entity.setGitCredentialId(request.getGitCredentialId());
        entity.setPublicGitUrl(trimToNull(request.getPublicGitUrl()));
        entity.setHarborRegistryId(request.getHarborRegistryId());
        entity.setUserRepositoryPath(trimToNull(request.getUserRepositoryPath()));
        entity.setDefaultGitRefType(trimToNull(request.getDefaultGitRefType()));
        entity.setDefaultGitRefName(trimToNull(request.getDefaultGitRefName()));
        String dfPath = StringUtils.hasText(request.getDockerfilePath()) ? request.getDockerfilePath().trim() : "Dockerfile";
        entity.setDockerfilePath(dfPath);
        entity.setDockerfileContent(trimToNull(request.getDockerfileContent()));
        try {
            if (request.getBuildArgs() != null && !request.getBuildArgs().isEmpty()) {
                entity.setBuildArgsJson(objectMapper.writeValueAsString(request.getBuildArgs()));
            } else {
                entity.setBuildArgsJson(null);
            }
        } catch (Exception e) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "buildArgs 序列化失败");
        }
    }

    /**
     * 功能说明：将流水线实体及运行时数据组装为响应 VO
     *
     * @param entity     流水线实体
     * @param latestRun  最近一次运行实体，可为 null
     * @param totalRuns  总运行次数
     * @param harbor     Harbor 注册表实体，可为 null
     * @return BuildPipelineResponse VO
     */
    private BuildPipelineResponse toResponse(BuildPipelineEntity entity, BuildRunEntity latestRun,
                                             int totalRuns, HarborRegistryEntity harbor) {
        BuildPipelineResponse r = buildPipelineConvert.toPipelineResponse(entity);
        if (harbor != null) {
            r.setHarborName(harbor.getName());
            r.setHarborAddress(harbor.getRegistryUrl());
        }
        r.setTotalRuns(totalRuns);
        if (latestRun != null) {
            BuildRunSummaryResponse summary = buildPipelineConvert.toRunSummary(latestRun);
            ResolvedRunInfo info = resolveLatestRunInfo(entity, latestRun);
            summary.setPipelineStages(info.stages());
            summary.setPodPhase(info.podPhase());
            r.setLatestRun(summary);
        }
        return r;
    }

    /**
     * 功能说明：内部 record，携带最近一次运行的阶段列表和 K8s Pod phase
     */
    private record ResolvedRunInfo(List<ImageBuildPipelineStageResponse> stages, String podPhase) {}

    /**
     * 功能说明：解析最近一次运行的流水线阶段及 K8s Pod phase，与运行详情页保持一致的解析逻辑
     * <p>终态运行（SUCCEEDED/FAILED/CANCELLED）的 Pod 通常已被清理，pod 为 null 时
     * 自动走 resolveWithoutPod；RUNNING 状态则尝试从 K8s 查询 Pod 以获取精确阶段状态</p>
     *
     * @param pipeline  流水线实体（提供 sourceType 和 dockerfileContent）
     * @param latestRun 最近一次运行实体
     * @return 包含阶段列表和 podPhase 的 ResolvedRunInfo
     */
    private ResolvedRunInfo resolveLatestRunInfo(BuildPipelineEntity pipeline, BuildRunEntity latestRun) {
        Pod pod = null;
        if (StringUtils.hasText(latestRun.getK8sJobName())) {
            try {
                KubernetesClient client = k8sClientHolder.getClientIfPresent();
                if (client != null) {
                    String ns = k8sClientHolder.getEffectiveNamespace();
                    pod = client.pods().inNamespace(ns)
                            .withLabel("job-name", latestRun.getK8sJobName())
                            .list().getItems().stream().findFirst().orElse(null);
                }
            } catch (Exception ex) {
                log.debug("[Pipeline] 查询最近运行 Pod 失败 runId={}: {}", latestRun.getId(), ex.getMessage());
            }
        }
        String podPhase = (pod != null && pod.getStatus() != null) ? pod.getStatus().getPhase() : null;
        return new ResolvedRunInfo(
                ImageBuildPipelineResolver.resolve(
                        pipeline.getSourceType(),
                        pipeline.getDockerfileContent(),
                        latestRun.getStatus(),
                        pod),
                podPhase);
    }

    /**
     * 功能说明：去除字符串首尾空格，空白字符串返回 null
     *
     * @param s 原始字符串
     * @return 去除空格后的字符串，或 null
     */
    private static String trimToNull(String s) {
        if (!StringUtils.hasText(s)) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
