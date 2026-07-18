package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("build_pipeline")
public class BuildPipelineEntity extends BaseEntity {

    @TableField("name")
    private String name;

    @TableField("source_type")
    private String sourceType;

    @TableField("git_credential_id")
    private Long gitCredentialId;

    @TableField("public_git_url")
    private String publicGitUrl;

    @TableField("harbor_registry_id")
    private Long harborRegistryId;

    @TableField("user_repository_path")
    private String userRepositoryPath;

    @TableField("default_git_ref_type")
    private String defaultGitRefType;

    @TableField("default_git_ref_name")
    private String defaultGitRefName;

    @TableField("dockerfile_path")
    private String dockerfilePath;

    @TableField("dockerfile_content")
    private String dockerfileContent;

    @TableField("build_args_json")
    private String buildArgsJson;
}
