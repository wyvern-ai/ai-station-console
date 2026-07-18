package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;
import java.util.Optional;

/**
 * 功能说明：K8s 集群 DAO 服务，封装多集群的注册/查询/激活切换。
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
public interface K8sClusterDaoService extends IService<K8sClusterEntity> {

    /**
     * 功能说明：按 name 升序列出全部已注册集群
     *
     * @return 集群列表（可为空列表）
     */
    List<K8sClusterEntity> listAllOrdered();

    /**
     * 功能说明：返回当前 {@code active = true} 的集群（至多一条）
     *
     * @return Optional，若无活跃集群则为 empty
     */
    Optional<K8sClusterEntity> findActive();

    /**
     * 功能说明：按主键查询集群，不存在时返回 empty
     *
     * @param id 集群主键
     * @return 集群实体 Optional
     */
    Optional<K8sClusterEntity> findById(Long id);

    /**
     * 功能说明：校验 name 是否已被其他集群使用
     *
     * @param name       集群名
     * @param excludeId  排除的集群 id（编辑时传入本集群自身 id，不存在则传 null）
     * @return true 表示 name 已被占用
     */
    boolean existsByName(String name, Long excludeId);

    /**
     * 功能说明：将指定集群设为活跃集群，将其他集群 active 清零。
     *
     * <p>本方法仅更新数据库标记；真正的客户端切换由上层 {@code K8sClientHolder.activate()} 完成。</p>
     *
     * @param id 目标集群主键
     */
    void markActive(Long id);
}
