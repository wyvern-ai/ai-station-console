package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 功能说明：指定 Git 凭据以列出远程分支与 Tag 的请求参数
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Data
@Schema(name = "GitRefsQueryRequest", description = "查询 Git 远程分支与 Tag 列表")
public class GitRefsQueryRequest {

    @NotNull
    @Schema(description = "Git 仓库凭据 ID（凭据设置中已保存的条目）", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "1")
    private Long gitCredentialId;
}
