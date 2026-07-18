package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.response.GpuNodeResponse;
import com.wyvern.station.adapter.vo.response.MonitorOverviewResponse;
import com.wyvern.station.adapter.vo.response.NodeInfoResponse;
import com.wyvern.station.adapter.vo.response.PodStatusResponse;

import java.util.List;

/**
 * 功能说明：监控服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface MonitorService {

    /**
     * 功能说明：获取监控总览数据（Dashboard 首页）
     *
     * @return 监控总览 VO
     */
    MonitorOverviewResponse getOverview();

    /**
     * 功能说明：获取所有节点信息及资源指标（含 CPU/内存）
     *
     * @return 节点信息列表
     */
    List<NodeInfoResponse> listNodes();

    /**
     * 功能说明：获取指定命名空间的 Pod 状态和指标（含 CPU/内存）
     *
     * @param namespace 命名空间，null 表示所有命名空间
     * @return Pod 状态列表
     */
    List<PodStatusResponse> listPodMetrics(String namespace);

    /**
     * 功能说明：获取集群中 GPU 节点信息及 GPU 温度（如已安装 DCGM Exporter）
     *
     * @return GPU 节点信息列表
     */
    List<GpuNodeResponse> listGpuMetrics();
}
