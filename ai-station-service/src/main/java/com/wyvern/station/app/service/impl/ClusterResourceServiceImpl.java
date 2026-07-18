package com.wyvern.station.app.service.impl;

import com.wyvern.station.app.service.ClusterResourceService;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 集群基础资源只读查询服务实现
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClusterResourceServiceImpl implements ClusterResourceService {

    private final K8sClientFacade k8sClientFacade;

    @Override
    public List<Map<String, Object>> listPVCs(String namespace) {
        return k8sClientFacade.listPVCs(namespace);
    }

    @Override
    public List<Map<String, Object>> listServices(String namespace) {
        return k8sClientFacade.listServices(namespace);
    }

    @Override
    public List<Map<String, Object>> listEvents(String namespace, String type) {
        return k8sClientFacade.listClusterEvents(namespace, type);
    }

    @Override
    public List<Map<String, Object>> listConfigMaps(String namespace) {
        return k8sClientFacade.listConfigMaps(namespace);
    }

    @Override
    public List<Map<String, Object>> listSecrets(String namespace) {
        return k8sClientFacade.listSecrets(namespace);
    }

    @Override
    public Map<String, Object> getConfigMapData(String namespace, String name) {
        return k8sClientFacade.getConfigMapData(namespace, name);
    }

    @Override
    public void updateConfigMap(String namespace, String name, Map<String, String> data) {
        k8sClientFacade.updateConfigMap(namespace, name, data);
    }

    @Override
    public List<Map<String, Object>> listIngresses(String namespace) {
        return k8sClientFacade.listIngresses(namespace);
    }

    @Override
    public List<Map<String, Object>> listStorageClasses() {
        return k8sClientFacade.listStorageClasses();
    }

    @Override
    public List<Map<String, Object>> listPods(String namespace) {
        return k8sClientFacade.listPods(namespace);
    }

    @Override
    public void deletePod(String namespace, String name) {
        k8sClientFacade.deletePod(namespace, name);
    }

    @Override
    public void deleteDeployment(String namespace, String name) {
        k8sClientFacade.deleteDeployment(namespace, name);
    }

    @Override
    public void deleteStatefulSet(String namespace, String name) {
        k8sClientFacade.deleteStatefulSet(namespace, name);
    }

    @Override
    public void deleteDaemonSet(String namespace, String name) {
        k8sClientFacade.deleteDaemonSet(namespace, name);
    }

    @Override
    public void deleteReplicaSet(String namespace, String name) {
        k8sClientFacade.deleteReplicaSet(namespace, name);
    }

    @Override
    public void deleteJob(String namespace, String name) {
        k8sClientFacade.deleteJob(namespace, name);
    }

    @Override
    public void deleteCronJob(String namespace, String name) {
        k8sClientFacade.deleteCronJob(namespace, name);
    }

    @Override
    public List<Map<String, Object>> listDaemonSets(String namespace) {
        return k8sClientFacade.listDaemonSets(namespace);
    }

    @Override
    public List<Map<String, Object>> listReplicaSets(String namespace) {
        return k8sClientFacade.listReplicaSets(namespace);
    }

    @Override
    public List<Map<String, Object>> listCronJobs(String namespace) {
        return k8sClientFacade.listCronJobs(namespace);
    }

    @Override
    public List<Map<String, Object>> listPVs() {
        return k8sClientFacade.listPVs();
    }

    @Override
    public List<Map<String, Object>> listEndpoints(String namespace) {
        return k8sClientFacade.listEndpoints(namespace);
    }

    @Override
    public String getResourceYaml(String kind, String namespace, String name) {
        return k8sClientFacade.getResourceYaml(kind, namespace, name);
    }

    @Override
    public void applyResourceYaml(String yamlContent) {
        k8sClientFacade.applyResourceYaml(yamlContent);
    }
}
