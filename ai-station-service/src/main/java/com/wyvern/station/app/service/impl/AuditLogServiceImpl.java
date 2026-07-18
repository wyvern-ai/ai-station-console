package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.AuditLogFilter;
import com.wyvern.station.adapter.vo.response.AuditLogMetaResponse;
import com.wyvern.station.adapter.vo.response.AuditLogResponse;
import com.wyvern.station.adapter.vo.response.EnumOptionResponse;
import com.wyvern.station.app.convert.AuditLogConvert;
import com.wyvern.station.app.service.AuditLogService;
import com.wyvern.station.common.enumeration.AuditOperationEnum;
import com.wyvern.station.common.enumeration.AuditTargetTypeEnum;
import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.FilterParser;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.dao.AuditLogDaoService;
import com.wyvern.station.infrastructure.dao.entity.AuditLogEntity;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 功能说明：审计日志应用服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements AuditLogService {

    private final AuditLogDaoService auditLogDaoService;
    private final AuditLogConvert    auditLogConvert;

    @Override
    public AuditLogMetaResponse getMeta() {
        List<EnumOptionResponse> targetTypes = Arrays.stream(AuditTargetTypeEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        List<EnumOptionResponse> operations = Arrays.stream(AuditOperationEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        AuditLogMetaResponse meta = new AuditLogMetaResponse();
        meta.setTargetTypes(targetTypes);
        meta.setOperations(operations);
        return meta;
    }

    @Override
    public PageResponse<AuditLogResponse> getPage(int page, int size, AuditLogFilter filter,
                                                  String orderBy, String orderDirection) {
        List<Filter> filters = FilterParser.parseFromObject(filter != null ? filter : new AuditLogFilter());
        PageInfo<AuditLogEntity> pageInfo = auditLogDaoService.selectPage(page, size, filters, orderBy, orderDirection);
        return PageResponse.toPageResponseByPageHelper(pageInfo,
                entities -> entities.stream().map(auditLogConvert::toResponse).collect(Collectors.toList()));
    }
}
