package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.response.WorkloadResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：集群工作负载服务接口
 *
 * <p>封装对 K8s 集群工作负载的只读查询及日志获取能力，
 * 屏蔽底层 K8s 客户端细节，供 Controller 层调用。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
public interface WorkloadService {

    /**
     * 功能说明：列出集群工作负载（Deployment / StatefulSet / Job）
     *
     * @param namespace 命名空间，为 null 或空字符串时查询所有命名空间
     * @return 工作负载列表，按创建时间倒序
     */
    List<WorkloadResponse> listWorkloads(String namespace);

    /**
     * 功能说明：列出指定工作负载下的 Pod 简要信息
     *
     * @param namespace    命名空间
     * @param kind         工作负载类型：Deployment / StatefulSet / Job
     * @param workloadName 工作负载名称
     * @return Pod 信息列表，每项含 name、phase、containers（容器名列表）
     */
    List<Map<String, Object>> listPodsForWorkload(String namespace, String kind, String workloadName);

    /**
     * 功能说明：一次性获取 Pod 容器的最近日志文本
     *
     * @param namespace     命名空间
     * @param podName       Pod 名称
     * @param containerName 容器名称，为 null 或空时取第一个容器
     * @param tailLines     返回行数（≤ 0 时默认 200）
     * @return 日志文本字符串
     */
    String getPodLogs(String namespace, String podName, String containerName, int tailLines);

    /**
     * 功能说明：创建 SSE 日志流——先回放历史行，再持续推送新日志
     *
     * <p>方法立即返回 {@link SseEmitter}，日志读取在独立线程中异步执行。
     * 客户端断连或 Pod 日志流结束时，自动关闭底层 {@code LogWatch} 并完成 Emitter。</p>
     *
     * @param namespace     命名空间
     * @param podName       Pod 名称
     * @param containerName 容器名称，为 null 或空时取第一个容器
     * @param tailLines     历史回放行数（≤ 0 时默认 300）
     * @return SseEmitter，由 Spring 持有并向客户端持续推送日志行
     */
    SseEmitter streamPodLogs(String namespace, String podName, String containerName, int tailLines);
}
