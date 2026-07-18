package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.ClusterUpsertRequest;
import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.ClusterResponse;

import java.util.List;

/**
 * 功能说明：K8s 多集群管理应用服务
 *
 * <p>承接 UI "系统管理 - 集群连接" 页面的所有操作：注册、修改、删除集群；
 * 测试连通性；切换活跃集群；断开活跃集群的客户端会话。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
public interface K8sClusterService {

    /**
     * 功能说明：列出所有已注册集群；活跃集群的 {@code connectionState/k8sVersion/message} 基于实时探测填充，
     * 其他集群仅返回静态元数据
     *
     * @return 集群列表
     */
    List<ClusterResponse> listClusters();

    /**
     * 功能说明：新增集群
     *
     * <p>行为：先在内存中构建客户端并做一次 {@code getKubernetesVersion} 校验，通过后落库；
     * 若 {@code activateOnSuccess=true} 或当前没有任何活跃集群，则将其激活为当前集群。</p>
     *
     * @param request 集群参数
     * @return 新增后的集群详情
     */
    ClusterResponse createCluster(ClusterUpsertRequest request);

    /**
     * 功能说明：修改集群参数
     *
     * <p>若修改的是当前活跃集群，连接参数通过后会用新客户端原子性替换老客户端，
     * 并关闭旧客户端下的 Pod Exec/Log WebSocket 会话。</p>
     *
     * @param id      集群主键
     * @param request 新参数
     * @return 更新后的集群详情
     */
    ClusterResponse updateCluster(Long id, ClusterUpsertRequest request);

    /**
     * 功能说明：删除集群
     *
     * <p>若删除的是当前活跃集群，会同步断开客户端并进入离线模式——需由 UI 提示用户再激活其他集群。</p>
     *
     * @param id 集群主键
     */
    void deleteCluster(Long id);

    /**
     * 功能说明：切换活跃集群
     *
     * @param id 目标集群主键
     * @return 切换后活跃集群的实时状态
     */
    ActiveClusterStatusResponse activateCluster(Long id);

    /**
     * 功能说明：断开当前活跃集群的客户端会话（不清除集群配置）
     *
     * @return 断开后的活跃集群状态
     */
    ActiveClusterStatusResponse disconnectActiveCluster();

    /**
     * 功能说明：对活跃集群重建连接（使用数据库已保存的参数）
     *
     * @return 重连后的活跃集群状态
     */
    ActiveClusterStatusResponse reconnectActiveCluster();

    /**
     * 功能说明：测试指定集群的连通性，不落库、不切换活跃集群
     *
     * @param id 集群主键
     * @return K8s 版本字符串
     */
    String testCluster(Long id);

    /**
     * 功能说明：获取活跃集群的实时状态（供顶栏 Tag、监控总览使用）
     *
     * @return 活跃集群状态
     */
    ActiveClusterStatusResponse getActiveStatus();
}
