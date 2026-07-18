package com.wyvern.station.infrastructure.imagebuild;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 功能说明：SSH 私钥预处理工具。
 * <p>使用 JSch 解析用户粘贴的 PEM/OpenSSH 私钥（支持加密私钥与 passphrase），
 * 解密后导出为未加密私钥字节流，供写入 K8s Secret 并由 init 容器中的 git/ssh 使用。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public final class GitSshKeyPreparer {

    /**
     * 功能说明：禁止实例化。
     */
    private GitSshKeyPreparer() {
    }

    /**
     * 功能说明：将私钥文本转为可挂载的未加密私钥字节。
     * <p>若私钥本身已加密，须提供正确 {@code passphrase}，否则抛出 {@link IllegalArgumentException}。</p>
     *
     * @param privateKeyPem 用户粘贴的私钥全文（PEM 或 OpenSSH 等 JSch 可识别格式）
     * @param passphrase    私钥加密口令；未加密私钥时可空或空白
     * @return 供写入 K8s Secret 的私钥字节（未加密 PEM 形式）
     * @throws IllegalArgumentException 私钥为空、已加密但未给出口令、口令错误、或解析失败
     */
    public static byte[] toUnencryptedPrivateKeyBytes(String privateKeyPem, String passphrase) {
        if (!StringUtils.hasText(privateKeyPem)) {
            throw new IllegalArgumentException("SSH 私钥不能为空");
        }
        String pass = StringUtils.hasText(passphrase) ? passphrase.trim() : null;
        try {
            JSch jsch = new JSch();
            byte[] raw = privateKeyPem.getBytes(StandardCharsets.UTF_8);
            KeyPair kp = KeyPair.load(jsch, raw, null);
            if (kp.isEncrypted()) {
                if (!StringUtils.hasText(pass)) {
                    throw new IllegalArgumentException("SSH 私钥已加密，请填写私钥口令");
                }
                if (!kp.decrypt(pass.getBytes(StandardCharsets.UTF_8))) {
                    throw new IllegalArgumentException("SSH 私钥口令错误");
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            kp.writePrivateKey(out);
            return out.toByteArray();
        } catch (JSchException e) {
            throw new IllegalArgumentException("SSH 私钥无法解析或口令错误: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new IllegalArgumentException("SSH 私钥处理失败: " + e.getMessage(), e);
        }
    }
}
