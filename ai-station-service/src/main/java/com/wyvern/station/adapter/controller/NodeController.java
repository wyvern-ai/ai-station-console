package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.NodeInfoResponse;
import com.wyvern.station.app.service.MonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 功能说明：节点管理接口（只读）
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "节点管理", description = "K8s 集群节点信息查询")
@Validated
@RestController
@RequiredArgsConstructor
public class NodeController {

    private final MonitorService monitorService;

    /**
     * 功能说明：查询所有节点信息及资源指标
     *
     * @return 节点信息列表
     */
    @Operation(summary = "查询所有节点信息", description = "包含节点状态、CPU/内存容量和实时使用率")
    @GetMapping("/api/v1/nodes")
    public ResponseEntity<List<NodeInfoResponse>> listNodes() {
        return ResponseEntity.ok(monitorService.listNodes());
    }
}
