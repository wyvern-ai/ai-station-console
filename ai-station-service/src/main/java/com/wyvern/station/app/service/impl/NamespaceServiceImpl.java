package com.wyvern.station.app.service.impl;

import com.wyvern.station.app.service.NamespaceService;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import io.fabric8.kubernetes.api.model.Namespace;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 命名空间管理服务实现
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NamespaceServiceImpl implements NamespaceService {

    private final K8sClientFacade k8sClientFacade;

    @Override
    public List<Map<String, Object>> listNamespaces() {
        List<Namespace> namespaces = k8sClientFacade.listNamespaces();
        return namespaces.stream().map(ns -> {
            String phase = ns.getStatus() != null ? ns.getStatus().getPhase() : "Unknown";
            String createdAt = "";
            if (ns.getMetadata().getCreationTimestamp() != null) {
                try {
                    createdAt = Instant.parse(ns.getMetadata().getCreationTimestamp()).toString();
                } catch (Exception ignored) {
                    createdAt = ns.getMetadata().getCreationTimestamp();
                }
            }
            Map<String, String> labels = ns.getMetadata().getLabels();
            boolean managedByStation = labels != null && "ai-station".equals(labels.get("managed-by"));

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", ns.getMetadata().getName());
            item.put("phase", phase != null ? phase : "Unknown");
            item.put("createdAt", createdAt);
            item.put("managedByStation", managedByStation);
            item.put("labels", labels != null ? labels : Collections.emptyMap());
            return item;
        }).toList();
    }

    @Override
    public void createNamespace(String name) {
        k8sClientFacade.createNamespace(name);
    }

    @Override
    public void updateNamespaceLabels(String name, Map<String, String> labels) {
        k8sClientFacade.updateNamespaceLabels(name, labels);
    }

    @Override
    public void deleteNamespace(String name) {
        k8sClientFacade.deleteNamespace(name);
    }
}
