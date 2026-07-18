package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 功能说明：枚举选项响应 VO，用于向前端暴露枚举的 code（传参用）与 displayName（展示用）。
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "EnumOptionResponse", description = "枚举选项")
public class EnumOptionResponse {

    @Schema(description = "枚举 code，用于接口传参，与数据库存储值一致")
    private String code;

    @Schema(description = "枚举显示名称，用于前端展示")
    private String displayName;
}
