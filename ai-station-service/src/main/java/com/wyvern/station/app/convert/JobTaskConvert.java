package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.response.JobExecutionResponse;
import com.wyvern.station.adapter.vo.response.JobTaskDetailResponse;
import com.wyvern.station.adapter.vo.response.JobTaskResponse;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.enumeration.JobExecutionStatusEnum;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 功能说明：Job 任务对象转换器（MapStruct 实现）
 *
 * <p>仅负责同名字段的自动映射（IGNORE 策略跳过不匹配字段）。
 * 需要额外数据填充的字段（如执行统计、paramSchema、triggerApiPath）
 * 由 {@link com.wyvern.station.app.service.impl.JobTaskServiceImpl} 在调用 convert 后补充赋值。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        imports = {DeploymentStatusEnum.class, JobExecutionStatusEnum.class})
public interface JobTaskConvert {

    /**
     * 功能说明：执行记录实体 → 响应 VO（自动填充执行状态中文显示名）
     *
     * @param entity JobExecutionRecordEntity
     * @return JobExecutionResponse
     */
    @Mapping(target = "statusDisplayName",
             expression = "java(JobExecutionStatusEnum.displayNameOf(entity.getStatus()))")
    JobExecutionResponse toExecutionResponse(JobExecutionRecordEntity entity);

    /**
     * 功能说明：部署记录实体 → Job 任务列表项 VO（映射公共字段）
     *
     * <p>以下字段需调用方补充：lastExecutionStatus / lastExecutionTime / executionCount</p>
     *
     * @param entity DeploymentRecordEntity
     * @return JobTaskResponse（执行统计字段为默认值）
     */
    JobTaskResponse toListResponse(DeploymentRecordEntity entity);

    /**
     * 功能说明：部署记录实体 → Job 任务详情 VO（映射公共字段 + configJson，自动填充状态中文显示名）
     *
     * <p>以下字段需调用方补充：paramSchema / triggerApiPath / recentExecutions</p>
     *
     * @param entity DeploymentRecordEntity
     * @return JobTaskDetailResponse（扩展字段为 null）
     */
    @Mapping(target = "statusDisplayName",
             expression = "java(DeploymentStatusEnum.displayNameOf(entity.getStatus()))")
    JobTaskDetailResponse toDetailResponse(DeploymentRecordEntity entity);
}
