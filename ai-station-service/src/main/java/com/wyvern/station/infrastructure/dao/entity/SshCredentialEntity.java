package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：SSH 主机连接凭据实体
 * <p>
 * visibility 控制凭据可见范围：
 * <ul>
 *   <li>PRIVATE — 仅创建人可见</li>
 *   <li>SHARED  — 所有人可见（适合运维公共账号，如 deploy 用户）</li>
 * </ul>
 * authType 支持：PASSWORD（账号密码）、PRIVATE_KEY（SSH 私钥）。
 * </p>
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ssh_credential")
public class SshCredentialEntity extends BaseEntity {

    @TableField("name")
    private String name;

    @TableField("host")
    private String host;

    @TableField("port")
    private Integer port;

    @TableField("username")
    private String username;

    /**
     * 认证方式。
     * <ul>
     *   <li>PASSWORD — 账号密码</li>
     *   <li>PRIVATE_KEY — SSH 私钥</li>
     * </ul>
     */
    @TableField("auth_type")
    private String authType;

    /**
     * 明文存储：账号密码或 SSH 私钥全文。
     * 生产环境建议启用数据库级加密（如 TDE）或改为 KMS 引用。
     */
    @TableField("secret")
    private String secret;

    /**
     * SSH 私钥加密口令（可选），仅当 authType = PRIVATE_KEY 且私钥本身加密时使用。
     */
    @TableField("passphrase")
    private String passphrase;

    /**
     * 可见性。
     * <ul>
     *   <li>PRIVATE — 仅创建人可见</li>
     *   <li>SHARED — 所有用户可见</li>
     * </ul>
     */
    @TableField("visibility")
    private String visibility;

    @TableLogic(value = "0", delval = "1")
    @TableField("del_flag")
    private Integer delFlag;
}
