package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "GitRefsResponse", description = "Git 远程仓库分支与 Tag 列表（由 ls-remote 解析，已排序）")
public class GitRefsResponse {

    @ArraySchema(arraySchema = @Schema(description = "分支短名列表（refs/heads/* 去掉前缀）"),
            schema = @Schema(type = "string", example = "main"))
    private List<String> branches;

    @ArraySchema(arraySchema = @Schema(description = "Tag 短名列表（refs/tags/* 去掉前缀，不含 peel 行）"),
            schema = @Schema(type = "string", example = "v1.0.0"))
    private List<String> tags;
}
