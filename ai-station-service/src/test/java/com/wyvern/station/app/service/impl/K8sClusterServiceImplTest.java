package com.wyvern.station.app.service.impl;

import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.K8sClusterDaoService;
import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.wyvern.station.infrastructure.k8s.ClusterDataCleaner;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 功能说明：{@link K8sClusterServiceImpl} 的关键路径单元测试
 *
 * <p>覆盖重点：</p>
 * <ul>
 *   <li>activateCluster：DB 先 runtime 后的次序；activate 失败时运行时不被切换；</li>
 *   <li>deleteCluster：级联清理先跑、onClusterRemoved 通过 afterCommit 回调延迟到事务提交后。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class K8sClusterServiceImplTest {

    @Mock private K8sClusterDaoService  clusterDaoService;
    @Mock private K8sClientHolder       k8sClientHolder;
    @Mock private ClusterDataCleaner    clusterDataCleaner;

    @InjectMocks
    private K8sClusterServiceImpl service;

    @BeforeEach
    void resetSynchronization() {
        // 每个用例独立启停 TX 同步，避免用例间干扰
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clear();
        }
    }

    // ─────────────────────────── activateCluster ───────────────────────────

    @Test
    @DisplayName("activateCluster: 先 markActive 再 activate，次序正确")
    void activateCluster_happyPath_marksDbFirstThenActivatesRuntime() throws Exception {
        K8sClusterEntity entity = buildCluster(10L, "k3s-prod", false);
        when(clusterDaoService.findById(10L)).thenReturn(Optional.of(entity));
        lenient().when(clusterDaoService.findActive()).thenReturn(Optional.of(entity));
        lenient().when(clusterDaoService.count()).thenReturn(1L);
        lenient().when(k8sClientHolder.getClientIfPresent()).thenReturn(null);

        service.activateCluster(10L);

        InOrder inOrder = org.mockito.Mockito.inOrder(clusterDaoService, k8sClientHolder);
        inOrder.verify(clusterDaoService).markActive(10L);
        inOrder.verify(k8sClientHolder).activate(entity);
    }

    @Test
    @DisplayName("activateCluster: activate 抛异常时包装为 HttpMessageException(BAD_GATEWAY)，runtime 未被半途切换")
    void activateCluster_runtimeFailure_throwsBadGateway() throws Exception {
        K8sClusterEntity entity = buildCluster(11L, "k3s-dev", false);
        when(clusterDaoService.findById(11L)).thenReturn(Optional.of(entity));
        org.mockito.Mockito.doThrow(new RuntimeException("boom: api server unreachable"))
                .when(k8sClientHolder).activate(entity);

        assertThatThrownBy(() -> service.activateCluster(11L))
                .isInstanceOf(HttpMessageException.class)
                .satisfies(ex -> {
                    HttpMessageException e = (HttpMessageException) ex;
                    assertThat(e.getHttpStatusCode()).isEqualTo(502);
                    assertThat(e.getDetails()).contains("api server unreachable");
                });

        // markActive 已调用（事务由 Spring 回滚，单测不验证事务本身，只验证调用顺序）
        verify(clusterDaoService).markActive(11L);
        verify(k8sClientHolder).activate(entity);
    }

    // ─────────────────────────── deleteCluster ───────────────────────────

    @Test
    @DisplayName("deleteCluster: 先级联清理业务数据 → 删除集群行 → afterCommit 再重置 runtime")
    void deleteCluster_cascadeClean_thenRuntimeChangeOnlyAfterCommit() {
        K8sClusterEntity entity = buildCluster(20L, "k3s-stg", true);
        when(clusterDaoService.findById(20L)).thenReturn(Optional.of(entity));
        when(clusterDataCleaner.cleanByClusterId(20L)).thenReturn(17);

        // 开启 TX 同步（模拟 Spring 事务环境）
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.deleteCluster(20L);

            // 方法返回时：业务数据已清、集群行已删，但 runtime 还没动
            InOrder inOrder = org.mockito.Mockito.inOrder(clusterDataCleaner, clusterDaoService);
            inOrder.verify(clusterDataCleaner).cleanByClusterId(20L);
            inOrder.verify(clusterDaoService).removeById(20L);
            verify(k8sClientHolder, never()).onClusterRemoved(any());

            // 模拟事务提交：触发所有 afterCommit 回调
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            // 此时 runtime 才被切换
            verify(k8sClientHolder).onClusterRemoved(20L);
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    @Test
    @DisplayName("deleteCluster: 无事务上下文时 runtime 回退为同步执行（保底路径）")
    void deleteCluster_noTxContext_fallsBackToSynchronousRuntimeChange() {
        K8sClusterEntity entity = buildCluster(21L, "k3s-no-tx", false);
        when(clusterDaoService.findById(21L)).thenReturn(Optional.of(entity));
        when(clusterDataCleaner.cleanByClusterId(21L)).thenReturn(0);

        // 不开启 TX 同步
        assertThat(TransactionSynchronizationManager.isSynchronizationActive()).isFalse();

        service.deleteCluster(21L);

        verify(k8sClientHolder).onClusterRemoved(21L);
    }

    @Test
    @DisplayName("deleteCluster: 集群不存在时抛 HttpMessageException(NOT_FOUND)，不做级联清理")
    void deleteCluster_nonexistent_throwsNotFound() {
        when(clusterDaoService.findById(eq(9999L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteCluster(9999L))
                .isInstanceOf(HttpMessageException.class)
                .satisfies(ex -> {
                    HttpMessageException e = (HttpMessageException) ex;
                    assertThat(e.getHttpStatusCode()).isEqualTo(404);
                    assertThat(e.getDetails()).contains("集群不存在");
                });

        verify(clusterDataCleaner, never()).cleanByClusterId(any());
        verify(clusterDaoService, never()).removeById(any(java.io.Serializable.class));
        verify(k8sClientHolder, never()).onClusterRemoved(any());
    }

    // ─────────────────────────── helpers ───────────────────────────

    private K8sClusterEntity buildCluster(Long id, String name, boolean active) {
        K8sClusterEntity e = new K8sClusterEntity();
        e.setId(id);
        e.setName(name);
        e.setActive(active);
        e.setConnectMode("MANUAL");
        e.setMasterUrl("https://" + name + ":6443");
        e.setNamespace("platform");
        return e;
    }
}
