package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.adapter.vo.response.DeploymentResponse;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 功能说明：部署记录对象转换器（MapStruct 实现）
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        imports = DeploymentStatusEnum.class)
public interface DeploymentConvert {

    /**
     * 功能说明：将实体转为列表响应 VO（自动填充状态中文显示名）
     *
     * @param entity 实体
     * @return DeploymentResponse VO
     */
    @Mapping(target = "statusDisplayName",
             expression = "java(DeploymentStatusEnum.displayNameOf(entity.getStatus()))")
    DeploymentResponse toResponse(DeploymentRecordEntity entity);

    /**
     * 功能说明：将实体转为详情响应 VO（含配置快照）
     *
     * @param entity 实体
     * @return DeploymentDetailResponse VO
     */
    DeploymentDetailResponse toDetailResponse(DeploymentRecordEntity entity);
}
