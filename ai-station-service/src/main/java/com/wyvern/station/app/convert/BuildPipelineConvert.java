package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.response.BuildPipelineResponse;
import com.wyvern.station.adapter.vo.response.BuildRunResponse;
import com.wyvern.station.adapter.vo.response.BuildRunSummaryResponse;
import com.wyvern.station.common.enumeration.ImageBuildStatusEnum;
import com.wyvern.station.infrastructure.dao.entity.BuildPipelineEntity;
import com.wyvern.station.infrastructure.dao.entity.BuildRunEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 功能说明：构建流水线与运行记录对象转换器（MapStruct 实现）
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        imports = ImageBuildStatusEnum.class)
public interface BuildPipelineConvert {

    /**
     * 功能说明：将流水线实体转为响应 VO
     * <p>harborName / totalRuns / latestRun 需由调用方在转换后单独赋值。</p>
     *
     * @param entity 实体
     * @return BuildPipelineResponse VO
     */
    @Mapping(target = "harborName", ignore = true)
    @Mapping(target = "totalRuns", ignore = true)
    @Mapping(target = "latestRun", ignore = true)
    BuildPipelineResponse toPipelineResponse(BuildPipelineEntity entity);

    /**
     * 功能说明：将运行实体转为嵌入流水线列表的摘要 VO（自动填充状态中文显示名）
     *
     * @param entity 实体
     * @return BuildRunSummaryResponse VO
     */
    @Mapping(target = "statusDisplayName",
             expression = "java(ImageBuildStatusEnum.fromCode(entity.getStatus()) != null "
                     + "? ImageBuildStatusEnum.fromCode(entity.getStatus()).getDisplayName() "
                     + ": entity.getStatus())")
    @Mapping(target = "pipelineStages", ignore = true)
    BuildRunSummaryResponse toRunSummary(BuildRunEntity entity);

    /**
     * 功能说明：将运行实体转为详情响应 VO（自动填充状态中文显示名）
     * <p>k8sNamespace / k8sPodName / pipelineStages 需由调用方在转换后单独赋值。</p>
     *
     * @param entity 实体
     * @return BuildRunResponse VO
     */
    @Mapping(target = "statusDisplayName",
             expression = "java(ImageBuildStatusEnum.fromCode(entity.getStatus()) != null "
                     + "? ImageBuildStatusEnum.fromCode(entity.getStatus()).getDisplayName() "
                     + ": entity.getStatus())")
    @Mapping(target = "k8sNamespace", ignore = true)
    @Mapping(target = "k8sPodName", ignore = true)
    @Mapping(target = "pipelineStages", ignore = true)
    BuildRunResponse toRunResponse(BuildRunEntity entity);
}
