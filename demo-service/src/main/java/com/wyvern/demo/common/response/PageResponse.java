package com.wyvern.demo.common.response;

import com.github.pagehelper.PageInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.function.Function;

/**
 * 功能说明：分页查询的标准响应结构，包含分页元数据与数据列表
 *
 * @param <T> 数据列表中单条记录的类型
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "分页响应")
public class PageResponse<T> {

    @Schema(description = "分页元数据")
    private Pagination pagination;

    @Schema(description = "当前页数据列表")
    private List<T> items;

    /**
     * 功能说明：将 PageHelper 的 {@link PageInfo} 结合转换函数，转换为标准分页响应
     *
     * @param <E>         原始实体类型
     * @param <T>         目标 VO 类型
     * @param page        PageHelper 分页结果
     * @param convertFunc 列表转换函数
     * @return 标准分页响应
     */
    public static <E, T> PageResponse<T> from(PageInfo<E> page, Function<List<E>, List<T>> convertFunc) {
        PageResponse<T> response = new PageResponse<>();
        Pagination pagination = new Pagination();
        pagination.setTotalItems(page.getTotal());
        pagination.setTotalPages(page.getPages());
        pagination.setPage(page.getPageNum());
        pagination.setSize(page.getPageSize());
        pagination.setNextPage(page.getPageNum() >= page.getPages()
                ? page.getPageNum() : page.getPageNum() + 1);
        response.setPagination(pagination);
        response.setItems(convertFunc.apply(page.getList()));
        return response;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "分页元数据")
    public static class Pagination {

        @Schema(description = "总条数", example = "100")
        private long totalItems;

        @Schema(description = "总页数", example = "10")
        private int totalPages;

        @Schema(description = "当前页码（从 1 开始）", example = "1")
        private int page;

        @Schema(description = "每页大小", example = "10")
        private int size;

        @Schema(description = "下一页页码，当前为最后一页时等于当前页码", example = "2")
        private int nextPage;
    }
}
