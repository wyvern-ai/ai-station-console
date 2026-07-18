package com.wyvern.station.infrastructure.k8s.generator;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 资源生成器抽象基类
 * <p>每种应用模板对应一个子类实现，负责根据部署参数生成对应的 K8s 资源对象</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public abstract class AbstractK8sResourceGenerator {

    /**
     * 工作负载类型枚举，用于状态同步时选择对应的 K8s API
     */
    public enum WorkloadType {
        /** Kubernetes Deployment */
        DEPLOYMENT,
        /** Kubernetes StatefulSet */
        STATEFUL_SET,
        /** Kubernetes Job */
        JOB
    }

    /**
     * 功能说明：返回当前生成器支持的模板标识，与 template_key 对应
     *
     * @return 模板标识，如 ai-service / redis
     */
    public abstract String getTemplateKey();

    /**
     * 功能说明：返回该模板部署的工作负载类型，供状态同步逻辑使用
     *
     * @return 工作负载类型
     */
    public abstract WorkloadType getWorkloadType();

    /**
     * 功能说明：根据部署配置生成 K8s 资源定义列表
     *
     * @param instanceName  实例名称（K8s 资源名）
     * @param namespace     命名空间
     * @param configMap     部署配置参数（表单提交内容）
     * @return 生成的 K8s 资源列表，每项为一个可以通过 Fabric8 序列化的 Kubernetes 资源对象
     */
    public abstract List<Object> generate(String instanceName, String namespace, Map<String, Object> configMap);

    /**
     * 功能说明：从配置中安全获取字符串值，提供默认值
     *
     * @param config       配置 Map
     * @param key          键名
     * @param defaultValue 默认值
     * @return 字符串值
     */
    protected String getString(Map<String, Object> config, String key, String defaultValue) {
        Object value = config.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    /**
     * 功能说明：从配置中安全获取整型值，提供默认值
     *
     * @param config       配置 Map
     * @param key          键名
     * @param defaultValue 默认值
     * @return 整型值
     */
    protected int getInt(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 功能说明：从配置中安全获取布尔值，提供默认值
     *
     * @param config       配置 Map
     * @param key          键名
     * @param defaultValue 默认值
     * @return 布尔值
     */
    protected boolean getBoolean(Map<String, Object> config, String key, boolean defaultValue) {
        Object value = config.get(key);
        if (value == null) return defaultValue;
        return Boolean.parseBoolean(value.toString());
    }
}
