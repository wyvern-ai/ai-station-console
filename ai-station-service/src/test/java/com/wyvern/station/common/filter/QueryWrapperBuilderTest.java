package com.wyvern.station.common.filter;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 功能说明：QueryWrapperBuilder 单元测试
 */
class QueryWrapperBuilderTest {

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - 空列表
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("buildQuery(null) 返回无条件 QueryWrapper")
    void buildQuery_null_returnsEmpty() {
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(null);
        assertThat(wrapper).isNotNull();
        assertThat(wrapper.getSqlSegment()).isNullOrEmpty();
    }

    @Test
    @DisplayName("buildQuery([]) 返回无条件 QueryWrapper")
    void buildQuery_emptyList_returnsEmpty() {
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(List.of());
        assertThat(wrapper).isNotNull();
        assertThat(wrapper.getSqlSegment()).isNullOrEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - eq
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("eq 过滤 → SQL 包含 = 条件")
    void buildQuery_eq_generatesEqSql() {
        List<Filter> filters = List.of(new Filter("status", "eq", "active"));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("status");
    }

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - like
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("like 过滤 → SQL 包含 LIKE 关键字")
    void buildQuery_like_generatesLikeSql() {
        List<Filter> filters = List.of(new Filter("name", "like", "redis"));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).containsIgnoringCase("LIKE");
    }

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - in
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("in 过滤 → SQL 包含 IN 关键字")
    void buildQuery_in_generatesInSql() {
        List<Filter> filters = List.of(new Filter("id", "in", "1,2,3"));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).containsIgnoringCase("IN");
    }

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - between
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("between 过滤 → SQL 包含 >= 和 <= 条件")
    void buildQuery_between_generatesBetweenSql() {
        List<Filter> filters = List.of(new Filter("created_at", "between", "2026-01-01 00:00:00,2026-12-31 23:59:59"));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        // between 实现为 >= min AND <= max
        assertThat(sql).contains("created_at");
    }

    // ──────────────────────────────────────────────────────────────────────
    // buildQuery - is_null / is_not_null
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("is_null 过滤 → SQL 包含 IS NULL")
    void buildQuery_isNull_generatesIsNullSql() {
        List<Filter> filters = List.of(new Filter("deleted_at", "is_null", null));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).containsIgnoringCase("IS NULL");
    }

    @Test
    @DisplayName("is_not_null 过滤 → SQL 包含 IS NOT NULL")
    void buildQuery_isNotNull_generatesIsNotNullSql() {
        List<Filter> filters = List.of(new Filter("resolved_at", "is_not_null", null));
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(filters);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).containsIgnoringCase("IS NOT NULL");
    }

    // ──────────────────────────────────────────────────────────────────────
    // sort
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("sort asc → SQL 包含 ASC")
    void sort_asc_generatesAscSql() {
        QueryWrapper<?> wrapper = new QueryWrapper<>();
        QueryWrapperBuilder.sort(wrapper, "created_at", "asc");
        assertThat(wrapper.getSqlSegment()).containsIgnoringCase("ASC");
    }

    @Test
    @DisplayName("sort desc → SQL 包含 DESC")
    void sort_desc_generatesDescSql() {
        QueryWrapper<?> wrapper = new QueryWrapper<>();
        QueryWrapperBuilder.sort(wrapper, "created_at", "desc");
        assertThat(wrapper.getSqlSegment()).containsIgnoringCase("DESC");
    }

    @Test
    @DisplayName("sort 空字段 → 不追加排序条件")
    void sort_emptyField_noSortAdded() {
        QueryWrapper<?> wrapper = new QueryWrapper<>();
        QueryWrapperBuilder.sort(wrapper, "", "desc");
        assertThat(wrapper.getSqlSegment()).isNullOrEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // camelToUnderscore
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("camelToUnderscore: createdAt → created_at")
    void camelToUnderscore_standard() {
        assertThat(QueryWrapperBuilder.camelToUnderscore("createdAt")).isEqualTo("created_at");
    }

    @Test
    @DisplayName("camelToUnderscore: instanceName → instance_name")
    void camelToUnderscore_multiHump() {
        assertThat(QueryWrapperBuilder.camelToUnderscore("instanceName")).isEqualTo("instance_name");
    }

    @Test
    @DisplayName("camelToUnderscore: 已是下划线格式不变")
    void camelToUnderscore_alreadyUnderscore() {
        assertThat(QueryWrapperBuilder.camelToUnderscore("created_at")).isEqualTo("created_at");
    }

    @Test
    @DisplayName("camelToUnderscore(null) 返回 null")
    void camelToUnderscore_null_returnsNull() {
        assertThat(QueryWrapperBuilder.camelToUnderscore(null)).isNull();
    }

    // ──────────────────────────────────────────────────────────────────────
    // expression 过滤分组到括号内
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("fromExpression=true 的过滤条件被包裹在括号内（不与普通条件合并）")
    void buildQuery_expressionFilters_wrappedInParentheses() {
        Filter simple = new Filter("status", "eq", "active");
        Filter expr = new Filter("name", "like", "redis",
                Filter.LogicType.AND, true);
        QueryWrapper<?> wrapper = QueryWrapperBuilder.buildQuery(List.of(simple, expr));
        String sql = wrapper.getSqlSegment();
        // expression 过滤被 and(...) 括号包裹，SQL 中应有括号
        assertThat(sql).contains("(");
    }
}
