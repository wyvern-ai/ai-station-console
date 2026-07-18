package com.wyvern.station.app.service;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 集群基础资源查询与管理服务接口
 *
 * <p>封装对 PVC、Service、Event、ConfigMap、Secret、Ingress、StorageClass 的查询，
 * 以及 ConfigMap 的更新操作，屏蔽底层 K8s 客户端细节，供 Controller 层调用。</p>
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
public interface ClusterResourceService {

    /**
     * 功能说明：列出 PersistentVolumeClaim 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return PVC 信息列表
     */
    List<Map<String, Object>> listPVCs(String namespace);

    /**
     * 功能说明：列出 Service 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Service 信息列表
     */
    List<Map<String, Object>> listServices(String namespace);

    /**
     * 功能说明：列出集群 Events（最多 500 条，按最后发生时间倒序）
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @param type      事件类型过滤：Warning / Normal，为空时不过滤
     * @return Event 信息列表
     */
    List<Map<String, Object>> listEvents(String namespace, String type);

    /**
     * 功能说明：列出 ConfigMap 列表（只返回元数据和 key 列表，不含 value）
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return ConfigMap 信息列表
     */
    List<Map<String, Object>> listConfigMaps(String namespace);

    /**
     * 功能说明：列出 Secret 列表（只返回元数据和 key 名列表，不含 value，保障安全）
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Secret 信息列表，含 name、namespace、type、keyCount、keys、createdAt
     */
    List<Map<String, Object>> listSecrets(String namespace);

    /**
     * 功能说明：获取单个 ConfigMap 的完整数据（含 data 键值对）
     *
     * @param namespace 命名空间
     * @param name      ConfigMap 名称
     * @return ConfigMap 完整数据
     */
    Map<String, Object> getConfigMapData(String namespace, String name);

    /**
     * 功能说明：更新 ConfigMap 的 data（全量替换）
     *
     * @param namespace 命名空间
     * @param name      ConfigMap 名称
     * @param data      新 data 键值对
     */
    void updateConfigMap(String namespace, String name, Map<String, String> data);

    /**
     * 功能说明：列出 Ingress 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Ingress 信息列表，含 name、namespace、ingressClass、rules、createdAt
     */
    List<Map<String, Object>> listIngresses(String namespace);

    /**
     * 功能说明：列出 StorageClass 列表（集群级资源）
     *
     * @return StorageClass 信息列表，含 name、provisioner、reclaimPolicy、volumeBindingMode、isDefault、createdAt
     */
    List<Map<String, Object>> listStorageClasses();

    /**
     * 功能说明：列出 Pod 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Pod 信息列表
     */
    List<Map<String, Object>> listPods(String namespace);

    /**
     * 功能说明：删除指定 Pod（强制重启）
     *
     * @param namespace 命名空间
     * @param name      Pod 名称
     */
    void deletePod(String namespace, String name);

    /**
     * 功能说明：删除指定 Deployment
     *
     * @param namespace 命名空间
     * @param name      Deployment 名称
     */
    void deleteDeployment(String namespace, String name);

    /**
     * 功能说明：删除指定 StatefulSet
     *
     * @param namespace 命名空间
     * @param name      StatefulSet 名称
     */
    void deleteStatefulSet(String namespace, String name);

    /**
     * 功能说明：删除指定 DaemonSet
     *
     * @param namespace 命名空间
     * @param name      DaemonSet 名称
     */
    void deleteDaemonSet(String namespace, String name);

    /**
     * 功能说明：删除指定 ReplicaSet
     *
     * @param namespace 命名空间
     * @param name      ReplicaSet 名称
     */
    void deleteReplicaSet(String namespace, String name);

    /**
     * 功能说明：删除指定 Job
     *
     * @param namespace 命名空间
     * @param name      Job 名称
     */
    void deleteJob(String namespace, String name);

    /**
     * 功能说明：删除指定 CronJob
     *
     * @param namespace 命名空间
     * @param name      CronJob 名称
     */
    void deleteCronJob(String namespace, String name);

    /**
     * 功能说明：列出 DaemonSet 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return DaemonSet 信息列表
     */
    List<Map<String, Object>> listDaemonSets(String namespace);

    /**
     * 功能说明：列出 ReplicaSet 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return ReplicaSet 信息列表
     */
    List<Map<String, Object>> listReplicaSets(String namespace);

    /**
     * 功能说明：列出 CronJob 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return CronJob 信息列表
     */
    List<Map<String, Object>> listCronJobs(String namespace);

    /**
     * 功能说明：列出 PersistentVolume 列表（集群级资源）
     *
     * @return PV 信息列表
     */
    List<Map<String, Object>> listPVs();

    /**
     * 功能说明：列出 Endpoints 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Endpoints 信息列表
     */
    List<Map<String, Object>> listEndpoints(String namespace);

    /**
     * 功能说明：获取任意资源的 YAML 表示
     *
     * @param kind      资源种类
     * @param namespace 命名空间
     * @param name      资源名称
     * @return YAML 字符串
     */
    String getResourceYaml(String kind, String namespace, String name);

    /**
     * 功能说明：将 YAML 应用到集群（replace 语义）
     *
     * @param yamlContent YAML 字符串
     */
    void applyResourceYaml(String yamlContent);
}
