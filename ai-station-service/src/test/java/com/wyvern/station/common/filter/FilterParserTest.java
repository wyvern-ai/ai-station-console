package com.wyvern.station.common.filter;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 功能说明：FilterParser 单元测试
 */
class FilterParserTest {

    // ──────────────────────────────────────────────────────────────────────
    // 测试用 Filter POJO
    // ──────────────────────────────────────────────────────────────────────

    static class SimpleFilter {
        @FormProperty("name_like")
        String nameLike;

        @FormProperty("status_eq")
        String statusEq;

        @FormProperty("created_at_gte")
        String createdAtGte;

        @FormProperty("id_in")
        String idIn;

        /** 无注解字段，字段名本身须含有效后缀才能解析 */
        String status_eq;

        /** 无效格式字段（无下划线操作符后缀），应被静默忽略 */
        String unknownField;
    }

    // ──────────────────────────────────────────────────────────────────────
    // parseFromObject(null)
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("parseFromObject(null) 返回空列表")
    void parseFromObject_null_returnsEmpty() {
        List<Filter> filters = FilterParser.parseFromObject(null);
        assertThat(filters).isEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // 所有字段为 null 时
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("所有字段值为 null，返回空列表")
    void parseFromObject_allNullFields_returnsEmpty() {
        List<Filter> filters = FilterParser.parseFromObject(new SimpleFilter());
        assertThat(filters).isEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // @FormProperty("name_like")
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("@FormProperty name_like → field=name, operator=like")
    void parseFromObject_likeAnnotation_correctFilter() {
        SimpleFilter f = new SimpleFilter();
        f.nameLike = "redis";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(1);
        Filter filter = filters.get(0);
        assertThat(filter.getField()).isEqualTo("name");
        assertThat(filter.getOperator()).isEqualTo("like");
        assertThat(filter.getValue()).isEqualTo("redis");
    }

    // ──────────────────────────────────────────────────────────────────────
    // @FormProperty("status_eq")
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("@FormProperty status_eq → field=status, operator=eq")
    void parseFromObject_eqAnnotation_correctFilter() {
        SimpleFilter f = new SimpleFilter();
        f.statusEq = "active";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(1);
        Filter filter = filters.get(0);
        assertThat(filter.getField()).isEqualTo("status");
        assertThat(filter.getOperator()).isEqualTo("eq");
        assertThat(filter.getValue()).isEqualTo("active");
    }

    // ──────────────────────────────────────────────────────────────────────
    // @FormProperty("created_at_gte")
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("@FormProperty created_at_gte → field=created_at, operator=gte")
    void parseFromObject_gteAnnotation_correctFilter() {
        SimpleFilter f = new SimpleFilter();
        f.createdAtGte = "2026-01-01T00:00:00";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(1);
        Filter filter = filters.get(0);
        assertThat(filter.getField()).isEqualTo("created_at");
        assertThat(filter.getOperator()).isEqualTo("gte");
    }

    // ──────────────────────────────────────────────────────────────────────
    // @FormProperty("id_in")
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("@FormProperty id_in → operator=in，getInValues 可拆分逗号列表")
    void parseFromObject_inAnnotation_inValuesCorrect() {
        SimpleFilter f = new SimpleFilter();
        f.idIn = "1,2,3";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(1);
        Filter filter = filters.get(0);
        assertThat(filter.getField()).isEqualTo("id");
        assertThat(filter.getOperator()).isEqualTo("in");
        assertThat(filter.getInValues()).containsExactly("1", "2", "3");
    }

    // ──────────────────────────────────────────────────────────────────────
    // 无注解字段名本身含有效后缀
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("无注解字段名 status_eq 直接解析 → field=status, operator=eq")
    void parseFromObject_noAnnotationFieldNameWithSuffix_correctFilter() {
        SimpleFilter f = new SimpleFilter();
        f.status_eq = "inactive";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(1);
        assertThat(filters.get(0).getField()).isEqualTo("status");
        assertThat(filters.get(0).getOperator()).isEqualTo("eq");
    }

    // ──────────────────────────────────────────────────────────────────────
    // 无效格式字段静默忽略
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("无下划线操作符后缀的字段被静默忽略")
    void parseFromObject_fieldWithoutSuffix_ignored() {
        SimpleFilter f = new SimpleFilter();
        f.unknownField = "someValue";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).isEmpty();
    }

    // ──────────────────────────────────────────────────────────────────────
    // 多字段组合
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("多个有效字段同时有值 → 生成对应数量的 Filter")
    void parseFromObject_multipleFields_allParsed() {
        SimpleFilter f = new SimpleFilter();
        f.nameLike = "pytorch";
        f.statusEq = "active";
        List<Filter> filters = FilterParser.parseFromObject(f);

        assertThat(filters).hasSize(2);
    }
}
