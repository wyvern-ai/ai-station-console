package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.SystemConfigResponse;
import com.wyvern.station.adapter.vo.response.SystemInfoResponse;
import com.wyvern.station.app.service.AppTemplateService;
import com.wyvern.station.app.service.SystemConfigService;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.Map;

/**
 * 功能说明：系统管理接口
 *
 * <p>K3s 集群连接相关接口已拆分到 {@link ClusterController} ({@code /api/v1/system/clusters/*})。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.1
 */
@Tag(name = "系统管理", description = "系统信息查询、内置模板同步、系统配置管理")
@Validated
@RestController
@RequiredArgsConstructor
public class SystemController {

    private final AppTemplateService  appTemplateService;
    private final SystemConfigService systemConfigService;

    /**
     * 功能说明：获取系统信息（版本、运行时间等）
     *
     * @return 系统信息 VO
     */
    @Operation(summary = "获取系统信息")
    @GetMapping("/api/v1/system/info")
    public ResponseEntity<SystemInfoResponse> getSystemInfo() {
        return ResponseEntity.ok(new SystemInfoResponse(
                "AI Station Console",
                "1.0.0",
                "轻量级 k3s 管理平台",
                System.getProperty("java.version"),
                ManagementFactory.getRuntimeMXBean().getUptime()
        ));
    }

    /**
     * 功能说明：同步内置应用模板（从 classpath 全量导入）
     *
     * @param force true=强制覆盖已存在的内置模板；false=只插入不存在的（默认）
     * @return 同步结果
     */
    @AuditLog(operation = "SYNC_TEMPLATES", targetType = "AppTemplate")
    @Operation(summary = "同步内置应用模板",
               description = "从 classpath/templates 目录扫描并导入内置模板。force=false（默认）只插入不存在的；force=true 同时覆盖已有内置模板的元数据和 templateYaml")
    @PostMapping("/api/v1/system/sync-templates")
    public ResponseEntity<Map<String, Object>> syncBuiltinTemplates(
            @Parameter(description = "是否强制覆盖已存在的内置模板")
            @RequestParam(defaultValue = "false") boolean force) {
        int count = appTemplateService.syncBuiltinTemplates(force);
        return ResponseEntity.ok(Map.of(
                "message", force ? "强制覆盖同步完成" : "同步完成",
                "syncedCount", count
        ));
    }

    /**
     * 功能说明：查询所有系统配置项
     *
     * @return 配置列表
     */
    @Operation(summary = "查询系统配置列表")
    @GetMapping("/api/v1/system/configs")
    public ResponseEntity<List<SystemConfigResponse>> listConfigs() {
        return ResponseEntity.ok(systemConfigService.listAll());
    }

    /**
     * 功能说明：更新指定系统配置值
     *
     * @param configKey 配置键
     * @param body      包含 configValue 字段的请求体
     * @return 无返回体
     */
    @AuditLog(operation = "UPDATE_CONFIG", targetType = "SystemConfig")
    @Operation(summary = "更新系统配置值")
    @PutMapping("/api/v1/system/configs/{configKey}")
    public ResponseEntity<Void> updateConfig(
            @Parameter(description = "配置键（仅限小写字母、数字、下划线和点，长度 1-64）")
            @Pattern(regexp = "^[a-z0-9][a-z0-9._]{0,63}$", message = "配置键只允许小写字母、数字、下划线和点，长度 1-64")
            @PathVariable String configKey,
            @RequestBody Map<String, String> body) {
        String newValue = body.get("configValue");
        if (newValue == null || newValue.isBlank()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST);
        }
        if (newValue.length() > 2000) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST);
        }
        if (!systemConfigService.existsByKey(configKey)) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
        }
        systemConfigService.updateByKey(configKey, newValue);
        return ResponseEntity.noContent().build();
    }
}
