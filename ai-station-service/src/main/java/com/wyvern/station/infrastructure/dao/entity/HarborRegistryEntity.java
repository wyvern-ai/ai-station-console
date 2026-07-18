package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("harbor_registry")
public class HarborRegistryEntity extends BaseEntity {

    @TableField("name")
    private String name;

    @TableField("registry_url")
    private String registryUrl;

    @TableField("default_project_prefix")
    private String defaultProjectPrefix;

    @TableField("username")
    private String username;

    @TableField("secret")
    private String secret;

    /**
     * 是否默认 Harbor；持久化为列 {@code default_flag}（见迁移 V19）。
     */
    @TableField("default_flag")
    private Boolean defaultFlag;
}
