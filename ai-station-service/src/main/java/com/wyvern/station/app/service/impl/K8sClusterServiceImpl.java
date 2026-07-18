package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.ClusterUpsertRequest;
import com.wyvern.station.adapter.vo.response.ActiveClusterStatusResponse;
import com.wyvern.station.adapter.vo.response.ClusterResponse;
import com.wyvern.station.app.service.K8sClusterService;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.enumeration.K8sConnectModeEnum;
import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.K8sClusterDaoService;
import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.wyvern.station.infrastructure.k8s.ClusterDataCleaner;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import io.fabric8.kubernetes.client.KubernetesClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 功能说明：K8s 多集群管理应用服务实现
 *
 * <p>承接 UI "系统管理 - 集群连接" 页面的全部操作，承担三块一致性语义：</p>
 * <ol>
 *   <li><b>DB ↔ 运行时双写一致性</b>：激活/新增集群时采取 "DB 先、runtime 后" 的顺序，
 *       由 {@code @Transactional} 保证 DB 与运行时要么同时生效，要么都回滚；
 *       删除集群时 runtime 变更挂到 {@link #scheduleRuntimeChangeAfterCommit}
 *       的 afterCommit 回调，避免 "DB 已回滚但 runtime 已断开" 的不一致。</li>
 *   <li><b>活跃集群排他性</b>：全表至多一条 {@code active=true}；切换动作由
 *       {@link K8sClusterDaoService#markActive(Long)} 保证原子性，
 *       {@link K8sClientHolder#activate(K8sClusterEntity)} 采用 "先连后断"
 *       策略防止切换失败时 runtime 进入空状态。</li>
 *   <li><b>级联清理</b>：删除集群时通过 {@link ClusterDataCleaner}
 *       同步清理该集群名下所有受 cluster_id 隔离的业务数据，避免被
 *       TenantLineInnerInterceptor 遮蔽后形成 "静默丢数据"。</li>
 * </ol>
 *
 * <p>本类所有公共方法（接口方法）的 Javadoc 在 {@link K8sClusterService} 上维护，
 * 此处不重复。类内仅对实现细节与非公开 helper 补注释。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.1
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class K8sClusterServiceImpl implements K8sClusterService {

    private final K8sClusterDaoService clusterDaoService;
    private final K8sClientHolder k8sClientHolder;
    private final ClusterDataCleaner clusterDataCleaner;

    @Override
    public List<ClusterResponse> listClusters() {
        List<K8sClusterEntity> all = clusterDaoService.listAllOrdered();
        Long activeId = k8sClientHolder.getActiveClusterId();
        List<ClusterResponse> result = new ArrayList<>(all.size());
        for (K8sClusterEntity e : all) {
            ClusterResponse vo = toResponse(e);
            if (Boolean.TRUE.equals(e.getActive())) {
                fillActiveStateInto(vo, e, activeId);
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClusterResponse createCluster(ClusterUpsertRequest request) {
        validateUpsert(request, null);
        if (clusterDaoService.existsByName(request.getName(), null)) {
            throw new HttpMessageException(HttpStatus.CONFLICT, CommonExceptionEnum.BAD_REQUEST,
                    "集群名称已被占用：" + request.getName());
        }

        K8sClusterEntity entity = buildEntity(request);
        // 持久化之前先做一次试连接，避免落入"登记了但连不上"的脏数据
        String version;
        try {
            version = k8sClientHolder.testConnect(entity);
        } catch (Exception ex) {
            throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                    "集群连接校验失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
        }

        // 若这是第一个集群，则强制激活为当前集群
        Optional<K8sClusterEntity> existingActive = clusterDaoService.findActive();
        boolean shouldActivate = request.isActivateOnSuccess() || existingActive.isEmpty();
        entity.setActive(false);
        clusterDaoService.save(entity);

        if (shouldActivate) {
            // 先持久化 active 标志位（仍在当前事务内，若后续 activate 失败会一起回滚），
            // 再切换运行时客户端（先连后断）；activate 失败时 TX 回滚 DB，runtime 因"先连后断"保持原状。
            clusterDaoService.markActive(entity.getId());
            try {
                k8sClientHolder.activate(entity);
            } catch (Exception ex) {
                throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                        "集群激活失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
            }
            entity.setActive(true);
        }

        log.info("[Cluster] 新增集群 [{}] id={}, 激活={}, K8s 版本={}",
                entity.getName(), entity.getId(), shouldActivate, version);
        return toResponseWithLiveStatus(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ClusterResponse updateCluster(Long id, ClusterUpsertRequest request) {
        K8sClusterEntity entity = requireCluster(id);
        validateUpsert(request, entity);
        if (clusterDaoService.existsByName(request.getName(), id)) {
            throw new HttpMessageException(HttpStatus.CONFLICT, CommonExceptionEnum.BAD_REQUEST,
                    "集群名称已被占用：" + request.getName());
        }

        applyUpsertTo(entity, request);
        // 若用户未重新输入敏感字段（kubeconfig/token），保留旧值（DAO 层不会把 null 覆盖为 null）
        clusterDaoService.updateById(entity);

        // 若是活跃集群，立即用新参数重建客户端；否则仅更新元数据
        if (Boolean.TRUE.equals(entity.getActive())
                && entity.getId().equals(k8sClientHolder.getActiveClusterId())) {
            try {
                k8sClientHolder.activate(entity);
            } catch (Exception ex) {
                throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                        "使用新参数重连失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
            }
        }

        log.info("[Cluster] 更新集群 [{}] id={}", entity.getName(), entity.getId());
        return toResponseWithLiveStatus(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCluster(Long id) {
        K8sClusterEntity entity = requireCluster(id);
        // 级联清理该集群名下的所有业务数据（部署/Job/告警/PodRestart/BuildRun），
        // 否则残留行会因 TenantLineInnerInterceptor 永远查不到，等同于静默丢数据。
        int cleaned = clusterDataCleaner.cleanByClusterId(id);
        clusterDaoService.removeById(id);
        // runtime 状态（关闭客户端、重置 activeClusterId）不受事务控制，
        // 因此注册到 afterCommit：DB 真正提交后再改 runtime，避免"DB 回滚但 runtime 已变更"的不一致。
        scheduleRuntimeChangeAfterCommit(() -> k8sClientHolder.onClusterRemoved(id),
                "onClusterRemoved(id=" + id + ")");
        log.info("[Cluster] 删除集群 [{}] id={}，active={}, 级联清理业务数据 {} 行",
                entity.getName(), id, entity.getActive(), cleaned);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ActiveClusterStatusResponse activateCluster(Long id) {
        K8sClusterEntity entity = requireCluster(id);
        // 先持久化 active 排他位（仍在当前事务内，未提交）；
        // 再切换运行时客户端（先连后断）。activate 抛异常时 @Transactional 回滚 DB 的 active 位，
        // 同时 K8sClientHolder.activate 的"先连后断"保证 runtime 保留在旧集群，两端一致。
        clusterDaoService.markActive(id);
        try {
            k8sClientHolder.activate(entity);
        } catch (Exception ex) {
            throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                    "激活集群失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
        }
        entity.setActive(true);
        log.info("[Cluster] 已激活集群 [{}] id={}", entity.getName(), id);
        return getActiveStatus();
    }

    @Override
    public ActiveClusterStatusResponse disconnectActiveCluster() {
        k8sClientHolder.disconnectActive();
        return getActiveStatus();
    }

    @Override
    public ActiveClusterStatusResponse reconnectActiveCluster() {
        Optional<K8sClusterEntity> activeOpt = clusterDaoService.findActive();
        if (activeOpt.isEmpty()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "当前没有活跃集群，请先在列表中激活一个集群");
        }
        K8sClusterEntity active = activeOpt.get();
        try {
            k8sClientHolder.connect(active);
        } catch (Exception ex) {
            throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                    "重新连接失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
        }
        return getActiveStatus();
    }

    @Override
    public String testCluster(Long id) {
        K8sClusterEntity entity = requireCluster(id);
        try {
            return k8sClientHolder.testConnect(entity);
        } catch (Exception ex) {
            throw new HttpMessageException(HttpStatus.BAD_GATEWAY, DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                    "测试连接失败：" + K8sClientHolder.formatConnectFailureDiagnostics(ex));
        }
    }

    @Override
    public ActiveClusterStatusResponse getActiveStatus() {
        ActiveClusterStatusResponse vo = new ActiveClusterStatusResponse();
        boolean anyRegistered = clusterDaoService.count() > 0;
        vo.setAnyClusterRegistered(anyRegistered);

        Optional<K8sClusterEntity> activeOpt = clusterDaoService.findActive();
        if (activeOpt.isEmpty()) {
            vo.setConnectionState(K8sConnectionStateEnum.NOT_CONFIGURED);
            vo.setMessage(anyRegistered
                    ? "尚未激活任何集群，请在集群连接页面选择一个激活"
                    : "尚未注册任何集群，请先在集群连接页面添加");
            return vo;
        }
        K8sClusterEntity active = activeOpt.get();
        vo.setActiveClusterId(active.getId());
        vo.setActiveClusterName(active.getName());
        vo.setConnectMode(active.getConnectMode());
        vo.setNamespace(StringUtils.hasText(active.getNamespace()) ? active.getNamespace() : "platform");
        vo.setMasterUrl(active.getMasterUrl());

        KubernetesClient client = k8sClientHolder.getClientIfPresent();
        if (client == null) {
            vo.setConnected(false);
            vo.setConnectionState(K8sConnectionStateEnum.ERROR);
            vo.setMessage("已断开与集群的会话，连接参数仍已保存，点击「连接」可重建");
            return vo;
        }
        try {
            String version = client.getKubernetesVersion().getGitVersion();
            vo.setConnected(true);
            vo.setK8sVersion(version);
            vo.setConnectionState(K8sConnectionStateEnum.CONNECTED);
            if (!StringUtils.hasText(vo.getMasterUrl())) {
                vo.setMasterUrl(client.getMasterUrl() != null ? client.getMasterUrl().toString() : null);
            }
        } catch (Exception e) {
            K8sClientHolder.logConnectFailure("查询活跃集群状态时 getKubernetesVersion 失败", e);
            vo.setConnected(false);
            vo.setConnectionState(K8sConnectionStateEnum.ERROR);
            vo.setMessage(K8sClientHolder.formatConnectFailureDiagnostics(e));
        }
        return vo;
    }

    // ─────────────────────────── 内部辅助 ───────────────────────────

    /**
     * 功能说明：把一次"运行时副作用"挂到当前事务提交后执行
     *
     * <p>RuntimeState 无法参与 Spring 事务回滚，若在 {@code @Transactional} 方法中直接改 runtime，
     * 一旦方法返回后 commit 失败，就会出现 DB 回滚但 runtime 已变更的不一致。
     * 这里用 {@link TransactionSynchronizationManager} 注册 afterCommit 回调，保证 runtime 只在
     * 事务真正提交成功后才变更；没有活动事务时回退为同步调用。</p>
     *
     * @param runtimeChange 需要在事务提交后执行的动作
     * @param description   日志描述
     */
    private void scheduleRuntimeChangeAfterCommit(Runnable runtimeChange, String description) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        runtimeChange.run();
                    } catch (RuntimeException ex) {
                        log.error("[Cluster] 事务提交后执行 runtime 变更失败: {}", description, ex);
                    }
                }
            });
        } else {
            runtimeChange.run();
        }
    }

    /**
     * 功能说明：按主键加载集群，不存在则直接抛 404
     *
     * @param id 集群主键
     * @return 集群实体
     * @throws HttpMessageException 404 集群不存在
     */
    private K8sClusterEntity requireCluster(Long id) {
        return clusterDaoService.findById(id).orElseThrow(() ->
                new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND,
                        "集群不存在 id=" + id));
    }

    /**
     * 功能说明：校验新增/编辑请求，保证 connectMode 语义自洽
     *
     * <p>KUBECONFIG 模式必须提供 kubeconfig 内容（新增时必填，编辑时允许复用旧值）；
     * MANUAL 模式必须提供 masterUrl。其他 connectMode 一律拒绝。</p>
     *
     * @param request  新增/编辑请求
     * @param existing 编辑时传入当前实体以便判断 kubeconfig/token 是否可复用；新增时传 null
     * @throws HttpMessageException 400 参数不合法
     */
    private void validateUpsert(ClusterUpsertRequest request, K8sClusterEntity existing) {
        K8sConnectModeEnum mode;
        try {
            mode = K8sConnectModeEnum.from(request.getConnectMode());
        } catch (IllegalArgumentException ex) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    ex.getMessage());
        }
        switch (mode) {
            case KUBECONFIG -> {
                boolean hasNew = StringUtils.hasText(request.getKubeconfigContent());
                boolean hasExisting = existing != null && StringUtils.hasText(existing.getKubeconfigContent());
                if (!hasNew && !hasExisting) {
                    throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                            "KUBECONFIG 模式必须提供 kubeconfig 内容");
                }
            }
            case MANUAL -> {
                if (!StringUtils.hasText(request.getMasterUrl())) {
                    throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                            "MANUAL 模式必须提供 masterUrl");
                }
            }
            default -> throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "不支持的 connectMode: " + request.getConnectMode());
        }
    }

    /**
     * 功能说明：基于请求参数构建一个全新的集群实体（新增场景使用）
     *
     * <p>编辑场景不走本方法，而是由 {@link #updateCluster} 先 {@link #requireCluster} 拿到
     * 已有实体，再直接调 {@link #applyUpsertTo} 做字段更新。</p>
     *
     * @param request 新增请求
     * @return 待持久化的实体（尚未设置 id 与 active）
     */
    private K8sClusterEntity buildEntity(ClusterUpsertRequest request) {
        K8sClusterEntity entity = new K8sClusterEntity();
        applyUpsertTo(entity, request);
        return entity;
    }

    /**
     * 功能说明：把请求参数写入实体；编辑时若 kubeconfig/token 为空则保留旧值
     *
     * <p>切换 connectMode 时会清理另一模式下不再适用的字段：
     * 切到 KUBECONFIG 清空 token；切到 MANUAL 清空 kubeconfigContent。</p>
     *
     * @param entity  目标实体（新建的空实体或编辑时的已有实体）
     * @param request 新增/编辑请求
     */
    private void applyUpsertTo(K8sClusterEntity entity, ClusterUpsertRequest request) {
        entity.setName(request.getName().trim());
        K8sConnectModeEnum mode = K8sConnectModeEnum.from(request.getConnectMode());
        entity.setConnectMode(mode.name());

        if (mode == K8sConnectModeEnum.KUBECONFIG) {
            if (StringUtils.hasText(request.getKubeconfigContent())) {
                entity.setKubeconfigContent(request.getKubeconfigContent());
            }
            // MANUAL 字段在 KUBECONFIG 模式下清空
            entity.setToken(null);
            if (StringUtils.hasText(request.getMasterUrl())) {
                entity.setMasterUrl(request.getMasterUrl().trim());
            }
        } else {
            entity.setMasterUrl(request.getMasterUrl().trim());
            if (StringUtils.hasText(request.getToken())) {
                entity.setToken(request.getToken());
            }
            entity.setKubeconfigContent(null);
        }
        entity.setTrustCerts(request.isTrustCerts());
        entity.setNamespace(StringUtils.hasText(request.getNamespace()) ? request.getNamespace().trim() : "platform");
        entity.setRemark(request.getRemark());
    }

    /**
     * 功能说明：把集群实体映射为列表/详情共用的静态元数据 VO，不包含运行时探测字段
     *
     * <p>{@code connectionState} 和 {@code k8sVersion} 不在此方法填充，
     * 由 {@link #fillActiveStateInto} / {@link #toResponseWithLiveStatus} 按需补齐，
     * 避免列表页给非活跃集群也做实时探测造成无谓开销。</p>
     *
     * @param e 集群实体
     * @return 静态字段已填充的 VO
     */
    private ClusterResponse toResponse(K8sClusterEntity e) {
        ClusterResponse vo = new ClusterResponse();
        vo.setId(e.getId());
        vo.setName(e.getName());
        vo.setConnectMode(e.getConnectMode());
        vo.setMasterUrl(e.getMasterUrl());
        vo.setNamespace(e.getNamespace());
        vo.setTrustCerts(e.getTrustCerts());
        vo.setActive(Boolean.TRUE.equals(e.getActive()));
        vo.setRemark(e.getRemark());
        vo.setCreatedAt(e.getCreatedAt());
        vo.setUpdatedAt(e.getUpdatedAt());
        return vo;
    }

    /**
     * 功能说明：单集群详情（编辑/创建返回）填入实时状态；若该集群当前非活跃则仅返回静态元数据
     *
     * @param e 集群实体
     * @return 填入实时状态（若活跃）的 VO
     */
    private ClusterResponse toResponseWithLiveStatus(K8sClusterEntity e) {
        ClusterResponse vo = toResponse(e);
        if (Boolean.TRUE.equals(e.getActive())) {
            fillActiveStateInto(vo, e, k8sClientHolder.getActiveClusterId());
        }
        return vo;
    }

    /**
     * 功能说明：为 "DB 标记为活跃" 的集群 VO 回填实时连接状态
     *
     * <p>判定规则：</p>
     * <ul>
     *   <li>DB active 但运行时未装载（启动时连接失败、中途 disconnectActive 等）→ {@code ERROR}；</li>
     *   <li>运行时已装载且 {@code getKubernetesVersion} 成功 → {@code CONNECTED} 且回填版本；</li>
     *   <li>运行时已装载但版本探测抛异常 → {@code ERROR} 且回填诊断信息。</li>
     * </ul>
     *
     * @param vo              待填充的 VO
     * @param e               数据库侧的集群实体
     * @param runtimeActiveId 运行时当前活跃 id；只有实体 id 与其一致时才做实时探测
     */
    private void fillActiveStateInto(ClusterResponse vo, K8sClusterEntity e, Long runtimeActiveId) {
        KubernetesClient client = e.getId().equals(runtimeActiveId) ? k8sClientHolder.getClientIfPresent() : null;
        if (client == null) {
            vo.setConnectionState(K8sConnectionStateEnum.ERROR);
            vo.setMessage("活跃集群未建立连接，请重新连接或检查配置");
            return;
        }
        try {
            vo.setK8sVersion(client.getKubernetesVersion().getGitVersion());
            vo.setConnectionState(K8sConnectionStateEnum.CONNECTED);
        } catch (Exception ex) {
            vo.setConnectionState(K8sConnectionStateEnum.ERROR);
            vo.setMessage(K8sClientHolder.formatConnectFailureDiagnostics(ex));
        }
    }
}
