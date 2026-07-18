package com.wyvern.station.app.service;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 命名空间管理服务接口
 *
 * <p>封装对集群命名空间的增删改查操作，屏蔽底层 K8s 客户端细节。
 * 系统保留命名空间（default / kube-system / kube-public / kube-node-lease）禁止删除。</p>
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
public interface NamespaceService {

    /**
     * 功能说明：列出集群中所有命名空间
     *
     * @return 命名空间信息列表，每项含 name、phase、createdAt、managedByStation、labels
     */
    List<Map<String, Object>> listNamespaces();

    /**
     * 功能说明：创建命名空间（若已存在则忽略）
     *
     * @param name 命名空间名称，须符合 RFC 1123 DNS Label 规范
     */
    void createNamespace(String name);

    /**
     * 功能说明：更新命名空间标签（全量替换）
     *
     * @param name   命名空间名称
     * @param labels 新标签集合，传入空 Map 时清空所有标签
     */
    void updateNamespaceLabels(String name, Map<String, String> labels);

    /**
     * 功能说明：删除命名空间
     *
     * <p>系统保留命名空间（default / kube-system / kube-public / kube-node-lease）调用时将抛出异常。</p>
     *
     * @param name 命名空间名称
     */
    void deleteNamespace(String name);
}
