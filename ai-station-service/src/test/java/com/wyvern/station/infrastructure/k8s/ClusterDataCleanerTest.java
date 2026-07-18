package com.wyvern.station.infrastructure.k8s;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 功能说明：{@link ClusterDataCleaner} 单元测试
 *
 * <p>覆盖：</p>
 * <ul>
 *   <li>对 {@link ClusterScope#SCOPED_TABLES} 每张表都下发一条 DELETE 语句；</li>
 *   <li>返回的总行数等于各表 {@code jdbcTemplate.update} 返回值之和；</li>
 *   <li>SQL 用 {@code ?} 占位、参数绑定，不拼接 clusterId 到 SQL 字符串；</li>
 *   <li>clusterId 为 null 时拒绝执行，保护调用方不误删全表。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class ClusterDataCleanerTest {

    @Mock private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private ClusterDataCleaner cleaner;

    @Test
    @DisplayName("cleanByClusterId: 对 SCOPED_TABLES 每张表都发一条 DELETE，并汇总行数")
    void cleanByClusterId_deletesEachScopedTable_andSumsRows() {
        Long clusterId = 42L;
        AtomicInteger callIdx = new AtomicInteger(0);
        int[] rowCounts = {3, 5, 7, 0, 11};

        when(jdbcTemplate.update(anyString(), eq(clusterId))).thenAnswer(inv -> rowCounts[callIdx.getAndIncrement()]);

        int total = cleaner.cleanByClusterId(clusterId);

        assertThat(total).isEqualTo(3 + 5 + 7 + 0 + 11);

        // 捕获所有执行过的 SQL，断言每张业务表都被覆盖到，且使用参数占位符 ?
        List<String> capturedSql = new ArrayList<>();
        org.mockito.ArgumentCaptor<String> sqlCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, org.mockito.Mockito.times(ClusterScope.SCOPED_TABLES.size()))
                .update(sqlCaptor.capture(), eq(clusterId));
        capturedSql.addAll(sqlCaptor.getAllValues());

        Set<String> remaining = new java.util.HashSet<>(ClusterScope.SCOPED_TABLES);
        for (String sql : capturedSql) {
            assertThat(sql).startsWith("DELETE FROM ").contains("WHERE cluster_id = ?");
            assertThat(sql).doesNotContain(String.valueOf(clusterId));
            String tableName = sql.substring("DELETE FROM ".length(), sql.indexOf(" WHERE")).trim();
            assertThat(remaining.remove(tableName))
                    .as("DELETE 命中了 SCOPED_TABLES 清单中不存在或重复的表: " + tableName)
                    .isTrue();
        }
        assertThat(remaining)
                .as("存在未被清理的业务表: " + remaining)
                .isEmpty();
    }

    @Test
    @DisplayName("cleanByClusterId: clusterId 为 null 时抛 IllegalArgumentException，不发任何 SQL")
    void cleanByClusterId_nullClusterId_throws_andDoesNotExecuteSql() {
        assertThatThrownBy(() -> cleaner.cleanByClusterId(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("clusterId");
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @DisplayName("cleanByClusterId: 所有表都返回 0 行时总行数为 0，不抛异常")
    void cleanByClusterId_noRowsAffected_returnsZero() {
        when(jdbcTemplate.update(anyString(), anyLong())).thenReturn(0);
        int total = cleaner.cleanByClusterId(99L);
        assertThat(total).isZero();
        verify(jdbcTemplate, org.mockito.Mockito.times(ClusterScope.SCOPED_TABLES.size()))
                .update(anyString(), eq(99L));
    }
}
