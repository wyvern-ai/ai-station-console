package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.DeploymentFilter;
import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.adapter.vo.response.DeploymentMetaResponse;
import com.wyvern.station.adapter.vo.response.DeploymentResponse;
import com.wyvern.station.adapter.vo.response.K8sEventResponse;
import com.wyvern.station.common.response.PageResponse;

import java.util.List;

/**
 * 功能说明：部署管理服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface DeploymentService {

    /**
     * 功能说明：获取部署管理筛选元数据（部署状态枚举列表）
     *
     * @return 包含 statuses 的元数据 VO
     */
    DeploymentMetaResponse getMeta();

    /**
     * 功能说明：根据主键查询部署详情
     *
     * @param id 主键 ID
     * @return 部署详情 VO
     */
    DeploymentDetailResponse getById(Long id);

    /**
     * 功能说明：分页查询部署列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向（asc/desc）
     * @param filter         过滤条件
     * @return 分页结果
     */
    PageResponse<DeploymentResponse> getPage(int page, int size, String orderBy,
                                              String orderDirection, DeploymentFilter filter);

    /**
     * 功能说明：部署应用实例（生成 K8s 资源并创建）
     *
     * @param request 部署请求
     * @return 创建后的部署详情 VO
     */
    DeploymentDetailResponse deploy(DeploymentCreateRequest request);

    /**
     * 功能说明：删除部署实例（删除 K8s 资源和数据库记录）
     *
     * @param id 主键 ID
     */
    void delete(Long id);

    /**
     * 功能说明：重启部署实例
     *
     * @param id 主键 ID
     */
    void restart(Long id);

    /**
     * 功能说明：调整副本数
     *
     * @param id       主键 ID
     * @param replicas 目标副本数
     */
    void scale(Long id, int replicas);

    /**
     * 功能说明：同步部署实例状态（从 K8s 拉取最新状态更新数据库）
     *
     * @param id 主键 ID
     * @return 最新状态字符串
     */
    String syncStatus(Long id);

    /**
     * 功能说明：查询指定部署实例在 K8s 中产生的事件列表
     *
     * @param id 主键 ID
     * @return 事件列表（按最后发生时间降序）
     */
    List<K8sEventResponse> listEvents(Long id);

    /**
     * 功能说明：根据部署请求预览将要生成的 K8s YAML（不实际部署）
     *
     * @param request 部署请求参数
     * @return 每个 K8s 资源对应的 YAML 字符串列表
     */
    List<String> previewYaml(DeploymentCreateRequest request);

    /**
     * 功能说明：重新应用配置（用新参数重新生成并 apply K8s 资源）
     *
     * @param id      主键 ID
     * @param request 新的部署配置参数
     */
    void applyConfig(Long id, DeploymentCreateRequest request);

    /**
     * 功能说明：直接 apply 用户编辑的原始 YAML，不经过模板重新渲染
     *
     * @param id      主键 ID
     * @param rawYaml 多文档 YAML 文本
     */
    void applyRawYaml(Long id, String rawYaml);
}
