package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.request.AlertRuleUpdateRequest;
import com.wyvern.station.adapter.vo.request.AlertEventFilter;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertMetaResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.adapter.vo.response.EnumOptionResponse;
import com.wyvern.station.app.convert.AlertConvert;
import com.wyvern.station.app.service.AlertService;
import com.wyvern.station.common.enumeration.AlertExceptionEnum;
import com.wyvern.station.common.enumeration.AlertLevelEnum;
import com.wyvern.station.common.enumeration.AlertRuleTypeEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.FilterParser;
import com.wyvern.station.common.response.PageResponse;
import com.github.pagehelper.PageInfo;
import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.AlertRuleDaoService;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 功能说明：告警服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertServiceImpl implements AlertService {

    private final AlertRuleDaoService alertRuleDaoService;
    private final AlertEventDaoService alertEventDaoService;
    private final AlertConvert alertConvert;

    @Override
    public AlertMetaResponse getMeta() {
        List<EnumOptionResponse> levels = Arrays.stream(AlertLevelEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        List<EnumOptionResponse> ruleTypes = Arrays.stream(AlertRuleTypeEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        AlertMetaResponse meta = new AlertMetaResponse();
        meta.setLevels(levels);
        meta.setRuleTypes(ruleTypes);
        return meta;
    }

    @Override
    public PageResponse<AlertRuleResponse> getRulesPage(int page, int size, String orderBy, String orderDirection) {
        PageInfo<AlertRuleEntity> pageInfo = alertRuleDaoService.selectPage(page, size, List.of(), orderBy, orderDirection);
        return PageResponse.toPageResponseByPageHelper(pageInfo, entities -> entities.stream()
                .map(alertConvert::toRuleResponse)
                .collect(Collectors.toList()));
    }

    @Override
    public AlertRuleResponse getRuleById(Long id) {
        AlertRuleEntity entity = alertRuleDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND);
        }
        return alertConvert.toRuleResponse(entity);
    }

    @Override
    public AlertRuleResponse createRule(AlertRuleCreateRequest request) {
        if (alertRuleDaoService.findByName(request.getName()) != null) {
            throw new HttpMessageException(HttpStatus.CONFLICT, AlertExceptionEnum.RULE_NAME_EXISTS);
        }
        AlertRuleEntity entity = alertConvert.toRuleEntity(request);
        return alertConvert.toRuleResponse(alertRuleDaoService.insert(entity));
    }

    @Override
    public AlertRuleResponse updateRule(Long id, AlertRuleUpdateRequest request) {
        AlertRuleEntity entity = alertRuleDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND);
        }
        AlertRuleEntity nameConflict = alertRuleDaoService.findByName(request.getName());
        if (nameConflict != null && !nameConflict.getId().equals(id)) {
            throw new HttpMessageException(HttpStatus.CONFLICT, AlertExceptionEnum.RULE_NAME_EXISTS);
        }
        entity.setName(request.getName());
        if (request.getLevel() != null) {
            entity.setLevel(request.getLevel());
        }
        entity.setThreshold(request.getThreshold());
        entity.setDurationSec(request.getDurationSec());
        entity.setDescription(request.getDescription());
        alertRuleDaoService.updateById(id, entity);
        return alertConvert.toRuleResponse(alertRuleDaoService.getById(id));
    }

    @Override
    public void toggleRule(Long id, boolean enabled) {
        AlertRuleEntity entity = alertRuleDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND);
        }
        entity.setEnabled(enabled);
        alertRuleDaoService.updateById(id, entity);
    }

    @Override
    public void deleteRule(Long id) {
        AlertRuleEntity entity = alertRuleDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND);
        }
        alertRuleDaoService.deleteById(id);
    }

    @Override
    public PageResponse<AlertEventResponse> getEventsPage(int page, int size, String statusFilter,
                                                           String orderBy, String orderDirection) {
        AlertEventFilter filter = new AlertEventFilter();
        if (statusFilter != null) {
            filter.setStatusEq(statusFilter);
        }
        List<Filter> filters = FilterParser.parseFromObject(filter);
        PageInfo<AlertEventEntity> pageInfo = alertEventDaoService.selectPage(page, size, filters, orderBy, orderDirection);
        return PageResponse.toPageResponseByPageHelper(pageInfo, entities -> entities.stream()
                .map(alertConvert::toEventResponse)
                .collect(Collectors.toList()));
    }

    @Override
    public List<AlertEventResponse> listFiringEvents() {
        return alertEventDaoService.findFiring().stream()
                .map(alertConvert::toEventResponse)
                .collect(Collectors.toList());
    }

    @Override
    public void resolveEvent(Long id) {
        AlertEventEntity entity = alertEventDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.EVENT_NOT_FOUND);
        }
        if ("resolved".equals(entity.getStatus())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, AlertExceptionEnum.EVENT_ALREADY_RESOLVED);
        }
        alertEventDaoService.resolveEvent(id);
    }

    @Override
    public void batchResolveEvents(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        alertEventDaoService.batchResolveEvents(ids);
    }
}
