package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.BuildPipelineCreateRequest;
import com.wyvern.station.adapter.vo.response.BuildPipelineResponse;
import com.wyvern.station.common.response.PageResponse;

/**
 * 功能说明：构建流水线应用服务（配置层）。
 * <p>管理流水线的创建、查询与删除；执行层由 {@link BuildRunService} 负责。</p>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
public interface BuildPipelineService {

    /**
     * 功能说明：分页查询所有流水线，每条附最近一次运行摘要
     *
     * @param page 页码（从 1 开始）
     * @param size 每页大小
     * @return 分页结果
     */
    PageResponse<BuildPipelineResponse> page(int page, int size);

    /**
     * 功能说明：查询流水线详情
     *
     * @param id 流水线主键 ID
     * @return 流水线详情 VO
     */
    BuildPipelineResponse getById(Long id);

    /**
     * 功能说明：创建流水线（仅保存配置，不触发构建）
     *
     * @param request 创建请求
     * @return 创建后的流水线详情 VO
     */
    BuildPipelineResponse create(BuildPipelineCreateRequest request);

    /**
     * 功能说明：更新流水线配置（不影响已有运行记录）
     *
     * @param id      流水线主键 ID
     * @param request 更新请求
     */
    void update(Long id, BuildPipelineCreateRequest request);

    /**
     * 功能说明：删除流水线及其所有运行记录（不可逆）
     *
     * @param id 流水线主键 ID
     */
    void delete(Long id);
}
