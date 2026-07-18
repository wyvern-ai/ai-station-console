package com.wyvern.station.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/**
 * 功能说明：所有 Response VO 的基类，提供与 BaseEntity 对应的公共响应字段
 * <p>业务 Response VO 继承此类后，MapStruct 的 {@code entityToResponse} 映射方法
 * 会自动将 Entity 的审计字段映射过来，无需手动声明</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "响应基类")
public class BaseResponse {

    /**
     * 主键 ID
     */
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    /**
     * 创建时间
     */
    @Schema(description = "创建时间")
    private Date createdAt;

    /**
     * 最近更新时间
     */
    @Schema(description = "最近更新时间")
    private Date updatedAt;

    /**
     * 创建人标识
     */
    @Schema(description = "创建人标识")
    private String createdBy;

    /**
     * 最近更新人标识
     */
    @Schema(description = "最近更新人标识")
    private String updatedBy;
}
