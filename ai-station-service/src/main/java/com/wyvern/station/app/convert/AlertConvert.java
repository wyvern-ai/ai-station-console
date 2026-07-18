package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.common.enumeration.AlertLevelEnum;
import com.wyvern.station.common.enumeration.AlertRuleTypeEnum;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 功能说明：告警模块对象转换器
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        imports = {AlertRuleTypeEnum.class, AlertLevelEnum.class})
public interface AlertConvert {

    /**
     * 功能说明：创建请求转告警规则实体
     *
     * @param request 创建请求
     * @return 实体
     */
    @Mapping(target = "id", ignore = true)
    AlertRuleEntity toRuleEntity(AlertRuleCreateRequest request);

    /**
     * 功能说明：告警规则实体转响应 VO（自动填充中文显示名）
     *
     * @param entity 实体
     * @return AlertRuleResponse VO
     */
    @Mapping(target = "ruleTypeDisplayName",
             expression = "java(AlertRuleTypeEnum.displayNameOf(entity.getRuleType()))")
    @Mapping(target = "levelDisplayName",
             expression = "java(AlertLevelEnum.displayNameOf(entity.getLevel()))")
    AlertRuleResponse toRuleResponse(AlertRuleEntity entity);

    /**
     * 功能说明：告警事件实体转响应 VO（自动填充级别中文显示名）
     *
     * @param entity 实体
     * @return AlertEventResponse VO
     */
    @Mapping(target = "levelDisplayName",
             expression = "java(AlertLevelEnum.displayNameOf(entity.getLevel()))")
    AlertEventResponse toEventResponse(AlertEventEntity entity);
}
