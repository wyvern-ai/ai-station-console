package com.wyvern.station.infrastructure.imagebuild;

import com.wyvern.station.adapter.vo.response.ImageBuildPipelineStageResponse;
import com.wyvern.station.common.enumeration.ImageBuildPipelineStageKeyEnum;
import com.wyvern.station.common.enumeration.ImageBuildPipelineStageStatusEnum;
import com.wyvern.station.common.enumeration.ImageBuildSourceTypeEnum;
import com.wyvern.station.common.enumeration.ImageBuildStatusEnum;
import com.wyvern.station.common.enumeration.K8sPodPhaseEnum;
import io.fabric8.kubernetes.api.model.ContainerState;
import io.fabric8.kubernetes.api.model.ContainerStatus;
import io.fabric8.kubernetes.api.model.Pod;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 功能说明：根据构建运行状态与 Kaniko Job 关联 Pod 的容器状态，推导 CI 风格流水线阶段列表。
 *
 * <p>阶段键、阶段状态、来源类型分别使用 {@link ImageBuildPipelineStageKeyEnum}、
 * {@link ImageBuildPipelineStageStatusEnum}、{@link ImageBuildSourceTypeEnum}，避免魔法字符串。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public final class ImageBuildPipelineResolver {

    /**
     * 功能说明：流水线中一步的静态定义（阶段键、展示标题、对应容器名、是否 init 容器）。
     */
    private record StageDef(ImageBuildPipelineStageKeyEnum stageKey, String title, String containerName, boolean init) {
    }

    private ImageBuildPipelineResolver() {
    }

    /**
     * 解析构建运行对应的流水线阶段列表。
     *
     * @param sourceType        来源类型（GIT / ZIP）
     * @param dockerfileContent 内联 Dockerfile（有值则包含写入阶段）
     * @param status            运行状态码
     * @param pod               Job 关联 Pod，可为 {@code null}（未调度或已回收）
     * @return 有序阶段列表，最后一项为收尾阶段
     */
    public static List<ImageBuildPipelineStageResponse> resolve(String sourceType, String dockerfileContent,
                                                                String status, Pod pod) {
        List<StageDef> defs = buildDefinitions(sourceType, dockerfileContent);
        if (pod == null) {
            return resolveWithoutPod(status, defs);
        }
        return resolveWithPod(status, pod, defs);
    }

    private static List<StageDef> buildDefinitions(String sourceType, String dockerfileContent) {
        List<StageDef> defs = new ArrayList<>();
        if (ImageBuildSourceTypeEnum.isGit(sourceType)) {
            defs.add(new StageDef(ImageBuildPipelineStageKeyEnum.CHECKOUT, "检出代码", "git-clone", true));
        } else if (ImageBuildSourceTypeEnum.isZip(sourceType)) {
            defs.add(new StageDef(ImageBuildPipelineStageKeyEnum.CHECKOUT, "获取构建上下文", "fetch-context", true));
        }
        if (StringUtils.hasText(dockerfileContent)) {
            defs.add(new StageDef(ImageBuildPipelineStageKeyEnum.DOCKERFILE, "写入 Dockerfile", "write-dockerfile", true));
        }
        defs.add(new StageDef(ImageBuildPipelineStageKeyEnum.BUILD, "构建并推送镜像", "kaniko", false));
        defs.add(new StageDef(ImageBuildPipelineStageKeyEnum.FINISH, "完成", null, false));
        return defs;
    }

    private static List<ImageBuildPipelineStageResponse> resolveWithoutPod(String statusCode, List<StageDef> defs) {
        List<ImageBuildPipelineStageResponse> out = new ArrayList<>();
        if (ImageBuildStatusEnum.PENDING.getCode().equals(statusCode)) {
            for (StageDef d : defs) {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.PENDING));
            }
            return out;
        }
        if (ImageBuildStatusEnum.RUNNING.getCode().equals(statusCode)) {
            for (StageDef d : defs) {
                if (d.stageKey() == ImageBuildPipelineStageKeyEnum.FINISH) {
                    out.add(build(d, ImageBuildPipelineStageStatusEnum.PENDING));
                } else if (d.stageKey() == ImageBuildPipelineStageKeyEnum.CHECKOUT) {
                    out.add(build(d, ImageBuildPipelineStageStatusEnum.RUNNING));
                } else {
                    out.add(build(d, ImageBuildPipelineStageStatusEnum.PENDING));
                }
            }
            return out;
        }
        if (ImageBuildStatusEnum.SUCCEEDED.getCode().equals(statusCode)) {
            for (StageDef d : defs) {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.SUCCEEDED));
            }
            return out;
        }
        if (ImageBuildStatusEnum.CANCELLED.getCode().equals(statusCode)) {
            return fallbackCancelled(defs);
        }
        if (ImageBuildStatusEnum.FAILED.getCode().equals(statusCode)) {
            return fallbackFailed(defs);
        }
        for (StageDef d : defs) {
            out.add(build(d, ImageBuildPipelineStageStatusEnum.PENDING));
        }
        return out;
    }

    private static List<ImageBuildPipelineStageResponse> fallbackFailed(List<StageDef> defs) {
        List<ImageBuildPipelineStageResponse> out = new ArrayList<>();
        for (StageDef d : defs) {
            if (d.stageKey() == ImageBuildPipelineStageKeyEnum.FINISH || d.stageKey() == ImageBuildPipelineStageKeyEnum.BUILD) {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.FAILED));
            } else {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.SUCCEEDED));
            }
        }
        return out;
    }

    private static List<ImageBuildPipelineStageResponse> fallbackCancelled(List<StageDef> defs) {
        List<ImageBuildPipelineStageResponse> out = new ArrayList<>();
        for (StageDef d : defs) {
            if (d.stageKey() == ImageBuildPipelineStageKeyEnum.FINISH || d.stageKey() == ImageBuildPipelineStageKeyEnum.BUILD) {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.CANCELLED));
            } else {
                out.add(build(d, ImageBuildPipelineStageStatusEnum.SUCCEEDED));
            }
        }
        return out;
    }

    private static List<ImageBuildPipelineStageResponse> resolveWithPod(String statusCode, Pod pod, List<StageDef> defs) {
        List<ImageBuildPipelineStageResponse> out = new ArrayList<>();
        for (StageDef d : defs) {
            if (d.stageKey() == ImageBuildPipelineStageKeyEnum.FINISH) {
                out.add(resolveFinishStage(statusCode, out, d, pod));
                continue;
            }
            ContainerStatus cs = findStatus(pod, d.containerName(), d.init());
            ImageBuildPipelineStageStatusEnum st = containerToStageStatus(cs);
            out.add(build(d, st));
        }
        // Pod 容器状态与整体运行状态之间存在短暂不一致窗口（如取消时容器尚未退出），
        // 以整体终态为准，将仍显示 RUNNING 的阶段修正为对应终态
        reconcileTerminalStages(statusCode, out);
        return out;
    }

    /**
     * 功能说明：当整体运行已进入终态时，将阶段列表中仍显示 RUNNING 的阶段修正为对应终态，
     * 避免因 Pod 容器状态更新延迟导致阶段状态与整体状态不一致
     *
     * @param statusCode 整体运行状态码
     * @param stages     待修正的阶段列表
     */
    private static void reconcileTerminalStages(String statusCode, List<ImageBuildPipelineStageResponse> stages) {
        ImageBuildPipelineStageStatusEnum override = null;
        if (ImageBuildStatusEnum.CANCELLED.getCode().equals(statusCode)) {
            override = ImageBuildPipelineStageStatusEnum.CANCELLED;
        } else if (ImageBuildStatusEnum.FAILED.getCode().equals(statusCode)) {
            override = ImageBuildPipelineStageStatusEnum.FAILED;
        }
        if (override == null) {
            return;
        }
        String runningCode = ImageBuildPipelineStageStatusEnum.RUNNING.getCode();
        for (ImageBuildPipelineStageResponse stage : stages) {
            if (runningCode.equals(stage.getStatus())) {
                stage.setStatus(override.getCode());
            }
        }
    }

    private static ImageBuildPipelineStageResponse resolveFinishStage(String taskCode,
                                                                      List<ImageBuildPipelineStageResponse> previous,
                                                                      StageDef d,
                                                                      Pod pod) {
        if (pod != null && pod.getStatus() != null && StringUtils.hasText(pod.getStatus().getPhase())) {
            String phase = pod.getStatus().getPhase();
            if (K8sPodPhaseEnum.SUCCEEDED.matches(phase)) {
                return build(d, ImageBuildPipelineStageStatusEnum.SUCCEEDED);
            }
            if (K8sPodPhaseEnum.FAILED.matches(phase)) {
                return build(d, ImageBuildPipelineStageStatusEnum.FAILED);
            }
        }
        if (ImageBuildStatusEnum.SUCCEEDED.getCode().equals(taskCode)) {
            return build(d, ImageBuildPipelineStageStatusEnum.SUCCEEDED);
        }
        if (ImageBuildStatusEnum.FAILED.getCode().equals(taskCode)) {
            return build(d, ImageBuildPipelineStageStatusEnum.FAILED);
        }
        if (ImageBuildStatusEnum.CANCELLED.getCode().equals(taskCode)) {
            return build(d, ImageBuildPipelineStageStatusEnum.CANCELLED);
        }
        if (ImageBuildStatusEnum.PENDING.getCode().equals(taskCode)) {
            return build(d, ImageBuildPipelineStageStatusEnum.PENDING);
        }
        boolean buildOk = previous.stream().anyMatch(s ->
                ImageBuildPipelineStageKeyEnum.BUILD.getCode().equals(s.getStageKey())
                        && ImageBuildPipelineStageStatusEnum.SUCCEEDED.getCode().equals(s.getStatus()));
        if (buildOk) {
            return build(d, ImageBuildPipelineStageStatusEnum.RUNNING);
        }
        return build(d, ImageBuildPipelineStageStatusEnum.PENDING);
    }

    private static ContainerStatus findStatus(Pod pod, String name, boolean init) {
        if (pod.getStatus() == null || !StringUtils.hasText(name)) {
            return null;
        }
        List<ContainerStatus> list = init ? pod.getStatus().getInitContainerStatuses() : pod.getStatus().getContainerStatuses();
        if (list == null) {
            return null;
        }
        for (ContainerStatus cs : list) {
            if (name.equals(cs.getName())) {
                return cs;
            }
        }
        return null;
    }

    private static ImageBuildPipelineStageStatusEnum containerToStageStatus(ContainerStatus cs) {
        if (cs == null) {
            return ImageBuildPipelineStageStatusEnum.PENDING;
        }
        ContainerState st = cs.getState();
        if (st == null) {
            return ImageBuildPipelineStageStatusEnum.PENDING;
        }
        if (st.getRunning() != null) {
            return ImageBuildPipelineStageStatusEnum.RUNNING;
        }
        if (st.getWaiting() != null) {
            return ImageBuildPipelineStageStatusEnum.PENDING;
        }
        if (st.getTerminated() != null) {
            Integer code = st.getTerminated().getExitCode();
            if (code != null && code == 0) {
                return ImageBuildPipelineStageStatusEnum.SUCCEEDED;
            }
            return ImageBuildPipelineStageStatusEnum.FAILED;
        }
        return ImageBuildPipelineStageStatusEnum.PENDING;
    }

    private static ImageBuildPipelineStageResponse build(StageDef d, ImageBuildPipelineStageStatusEnum status) {
        ImageBuildPipelineStageResponse r = new ImageBuildPipelineStageResponse();
        r.setStageKey(d.stageKey().getCode());
        r.setTitle(d.title());
        r.setStatus(status.getCode());
        r.setContainerName(d.containerName());
        r.setLoggable(StringUtils.hasText(d.containerName()));
        return r;
    }
}
