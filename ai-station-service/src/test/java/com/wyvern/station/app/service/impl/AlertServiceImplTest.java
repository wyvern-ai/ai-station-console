package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.app.convert.AlertConvert;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.AlertRuleDaoService;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 功能说明：AlertServiceImpl 单元测试
 * <p>覆盖告警规则 CRUD、事件查询和手动恢复的核心路径</p>
 */
@ExtendWith(MockitoExtension.class)
class AlertServiceImplTest {

    @Mock private AlertRuleDaoService  alertRuleDaoService;
    @Mock private AlertEventDaoService alertEventDaoService;
    @Mock private AlertConvert         alertConvert;

    @InjectMocks
    private AlertServiceImpl service;

    // ──────────────────────────────────────────────────────────────────────
    // getRuleById
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getRuleById: 规则不存在 → 抛出 404")
    void getRuleById_notFound_throws404() {
        when(alertRuleDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.getRuleById(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("getRuleById: 规则存在 → 返回 VO")
    void getRuleById_found_returnsResponse() {
        AlertRuleEntity entity = new AlertRuleEntity();
        AlertRuleResponse response = new AlertRuleResponse();
        when(alertRuleDaoService.getById(1L)).thenReturn(entity);
        when(alertConvert.toRuleResponse(entity)).thenReturn(response);

        AlertRuleResponse result = service.getRuleById(1L);

        assertThat(result).isSameAs(response);
    }

    // ──────────────────────────────────────────────────────────────────────
    // createRule
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("createRule: 正常创建 → 返回 VO 且调用 insert")
    void createRule_success_returnsResponse() {
        AlertRuleCreateRequest req = new AlertRuleCreateRequest();
        req.setName("High Memory");
        req.setRuleType("MEMORY_HIGH");

        AlertRuleEntity entity = new AlertRuleEntity();
        AlertRuleResponse response = new AlertRuleResponse();

        when(alertConvert.toRuleEntity(req)).thenReturn(entity);
        when(alertRuleDaoService.insert(entity)).thenReturn(entity);
        when(alertConvert.toRuleResponse(entity)).thenReturn(response);

        AlertRuleResponse result = service.createRule(req);

        assertThat(result).isSameAs(response);
        verify(alertRuleDaoService).insert(entity);
    }

    // ──────────────────────────────────────────────────────────────────────
    // toggleRule
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("toggleRule: 规则不存在 → 抛出 404")
    void toggleRule_notFound_throws404() {
        when(alertRuleDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.toggleRule(1L, true))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("toggleRule: 启用规则 → enabled=true 且调用 updateById")
    void toggleRule_enable_setsEnabledTrue() {
        AlertRuleEntity entity = new AlertRuleEntity();
        entity.setId(1L);
        entity.setEnabled(false);
        when(alertRuleDaoService.getById(1L)).thenReturn(entity);

        service.toggleRule(1L, true);

        assertThat(entity.getEnabled()).isTrue();
        verify(alertRuleDaoService).updateById(eq(1L), any(AlertRuleEntity.class));
    }

    @Test
    @DisplayName("toggleRule: 禁用规则 → enabled=false 且调用 updateById")
    void toggleRule_disable_setsEnabledFalse() {
        AlertRuleEntity entity = new AlertRuleEntity();
        entity.setId(1L);
        entity.setEnabled(true);
        when(alertRuleDaoService.getById(1L)).thenReturn(entity);

        service.toggleRule(1L, false);

        assertThat(entity.getEnabled()).isFalse();
        verify(alertRuleDaoService).updateById(eq(1L), any(AlertRuleEntity.class));
    }

    // ──────────────────────────────────────────────────────────────────────
    // deleteRule
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteRule: 规则不存在 → 抛出 404")
    void deleteRule_notFound_throws404() {
        when(alertRuleDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.deleteRule(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("deleteRule: 规则存在 → 调用 deleteById")
    void deleteRule_success_callsDeleteById() {
        AlertRuleEntity entity = new AlertRuleEntity();
        entity.setId(1L);
        when(alertRuleDaoService.getById(1L)).thenReturn(entity);

        service.deleteRule(1L);

        verify(alertRuleDaoService).deleteById(1L);
    }

    // ──────────────────────────────────────────────────────────────────────
    // resolveEvent
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("resolveEvent: 事件不存在 → 抛出 404")
    void resolveEvent_notFound_throws404() {
        when(alertEventDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.resolveEvent(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("resolveEvent: 事件已恢复 → 抛出 400")
    void resolveEvent_alreadyResolved_throws400() {
        AlertEventEntity entity = new AlertEventEntity();
        entity.setId(1L);
        entity.setStatus("resolved");
        when(alertEventDaoService.getById(1L)).thenReturn(entity);

        assertThatThrownBy(() -> service.resolveEvent(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("resolveEvent: firing 状态 → 正常恢复并调用 resolveEvent")
    void resolveEvent_firing_callsResolve() {
        AlertEventEntity entity = new AlertEventEntity();
        entity.setId(1L);
        entity.setStatus("firing");
        when(alertEventDaoService.getById(1L)).thenReturn(entity);

        service.resolveEvent(1L);

        verify(alertEventDaoService).resolveEvent(1L);
    }

    // ──────────────────────────────────────────────────────────────────────
    // listFiringEvents
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("listFiringEvents: 返回活跃告警事件列表")
    void listFiringEvents_returnsMappedList() {
        AlertEventEntity entity = new AlertEventEntity();
        AlertEventResponse response = new AlertEventResponse();
        when(alertEventDaoService.findFiring()).thenReturn(List.of(entity));
        when(alertConvert.toEventResponse(entity)).thenReturn(response);

        List<AlertEventResponse> result = service.listFiringEvents();

        assertThat(result).hasSize(1).containsExactly(response);
    }

    @Test
    @DisplayName("listFiringEvents: 无活跃告警 → 返回空列表")
    void listFiringEvents_empty_returnsEmptyList() {
        when(alertEventDaoService.findFiring()).thenReturn(List.of());

        List<AlertEventResponse> result = service.listFiringEvents();

        assertThat(result).isEmpty();
    }
}
