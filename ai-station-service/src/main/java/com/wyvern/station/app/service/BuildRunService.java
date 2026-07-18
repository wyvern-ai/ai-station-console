package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.BuildRunFilter;
import com.wyvern.station.adapter.vo.request.BuildRunTriggerRequest;
import com.wyvern.station.adapter.vo.response.BuildRunResponse;
import com.wyvern.station.adapter.vo.response.BuildRunSummaryResponse;
import com.wyvern.station.common.response.PageResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * 功能说明：构建运行应用服务（执行层）。
 * <p>负责触发构建、状态同步、取消与删除等运行时操作。</p>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
public interface BuildRunService {

    /**
     * 功能说明：分页查询指定流水线的运行记录（按运行序号降序）
     *
     * @param pipelineId 流水线主键 ID
     * @param page       页码（从 1 开始）
     * @param size       每页大小
     * @return 分页结果
     */
    PageResponse<BuildRunResponse> pageByPipeline(Long pipelineId, int page, int size);

    /**
     * 功能说明：查询运行详情（若 RUNNING 则同步 K8s 状态后返回）
     *
     * @param pipelineId 流水线主键 ID
     * @param runId      运行记录主键 ID
     * @return 运行详情 VO
     */
    BuildRunResponse getById(Long pipelineId, Long runId);

    /**
     * 功能说明：触发 GIT 来源的构建运行
     *
     * @param pipelineId 流水线主键 ID
     * @param request    触发请求
     * @return 构建运行 VO
     */
    BuildRunResponse triggerGit(Long pipelineId, BuildRunTriggerRequest request);

    /**
     * 功能说明：触发 ZIP 来源的构建运行（上传 ZIP 上下文）
     *
     * @param pipelineId 流水线主键 ID
     * @param imageTag   可选镜像 tag，留空则自动生成
     * @param zipFile    ZIP 构建上下文文件
     * @return 构建运行 VO
     */
    BuildRunResponse triggerZip(Long pipelineId, String imageTag, MultipartFile zipFile);

    /**
     * 功能说明：取消运行中的构建
     *
     * @param pipelineId 流水线主键 ID
     * @param runId      运行记录主键 ID
     */
    void cancel(Long pipelineId, Long runId);

    /**
     * 功能说明：删除单条运行记录（运行中不可删除）
     *
     * @param pipelineId 流水线主键 ID
     * @param runId      运行记录主键 ID
     */
    void delete(Long pipelineId, Long runId);

    /**
     * 功能说明：分页查询所有成功且有完整镜像引用的运行记录，用于镜像选取弹窗
     * <p>按完成时间倒序，跨流水线返回，附带流水线名称供前端展示。
     * 额外过滤条件通过 {@link BuildRunFilter} 传入，支持镜像路径模糊匹配等。</p>
     *
     * @param page   页码（从 1 开始）
     * @param size   每页大小
     * @param filter 额外过滤条件，可为 {@code null}
     * @return 分页结果（BuildRunSummaryResponse，含 pipelineName）
     */
    PageResponse<BuildRunSummaryResponse> pageSucceeded(int page, int size, BuildRunFilter filter);

    /**
     * 功能说明：批量同步所有运行中的 K8s Job 状态（供定时任务调用）
     */
    void syncRunningRuns();

    /**
     * 功能说明：按 token 下载 ZIP 构建上下文（供 Kaniko init 容器调用）
     *
     * @param token 上下文下载令牌
     * @return ZIP 文件资源
     */
    Resource loadContextZip(String token);
}
