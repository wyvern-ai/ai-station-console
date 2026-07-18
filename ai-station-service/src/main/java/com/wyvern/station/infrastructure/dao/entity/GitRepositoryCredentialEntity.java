package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("git_repository_credential")
public class GitRepositoryCredentialEntity extends BaseEntity {

    @TableField("name")
    private String name;

    @TableField("git_url")
    private String gitUrl;

    @TableField("auth_type")
    private String authType;

    @TableField("username")
    private String username;

    @TableField("secret")
    private String secret;

    @TableField("ssh_passphrase")
    private String sshPassphrase;

    /**
     * 是否为默认凭据；持久化为列 {@code default_flag}。
     */
    @TableField("default_flag")
    private Boolean defaultFlag;
}
