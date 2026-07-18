package com.wyvern.station.infrastructure.imagebuild;

import com.wyvern.station.common.enumeration.GitAuthTypeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.LsRemoteCommand;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.transport.SshTransport;
import org.eclipse.jgit.transport.Transport;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.eclipse.jgit.transport.ssh.jsch.JschConfigSessionFactory;
import org.eclipse.jgit.transport.ssh.jsch.OpenSshConfig;
import org.eclipse.jgit.util.FS;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 功能说明：基于 JGit {@code ls-remote} 查询远程仓库的分支与 Tag，支持 HTTPS（用户名/Token）与 SSH（私钥及可选口令）。
 * <p>URL 校验失败或远程访问失败时抛出 {@link HttpMessageException}（多为 {@code 400} + {@link CommonExceptionEnum#BAD_REQUEST}），
 * {@code details} 为中文说明；与 {@link PublicGitUrlSupport}、控制器层约定一致。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Slf4j
@Component
public class GitRefsLister {

    /**
     * 功能说明：同一 JVM 内按凭据主键与认证类型缓存 {@link #listRefs(GitRepositoryCredentialEntity)} 结果，降低重复 ls-remote 压力。
     */
    private final Map<String, CacheEntry> cache = new TreeMap<>();

    /**
     * 功能说明：按凭据中的 {@code authType} 选择 HTTPS 或 SSH，调用远程列出 {@code refs/heads} 与 {@code refs/tags}。
     *
     * @param cred 已持久化的 Git 凭据（含 URL、认证方式与密钥/Token）
     * @return 分支名与 Tag 名列表（已排序、去重语义由 {@link #toResult(Collection)} 保证）
     * @throws HttpMessageException 远程不可达、认证失败或协议错误时
     */
    public GitRefsResult listRefs(GitRepositoryCredentialEntity cred) {
        GitAuthTypeEnum auth = GitAuthTypeEnum.fromString(cred.getAuthType());
        if (auth.isSsh()) {
            return listRefsSsh(cred);
        }
        return listRefsHttps(cred);
    }

    /**
     * 功能说明：对无需凭据的公开 HTTPS 远程执行 {@code ls-remote}（如 GitHub 公开仓库）。
     *
     * @param rawGitUrl 用户粘贴的克隆地址
     * @return 分支与 Tag 列表
     * @throws HttpMessageException 地址不合法（由 {@link PublicGitUrlSupport} 抛出）或 {@code ls-remote} 失败时
     */
    public GitRefsResult listRefsPublicHttps(String rawGitUrl) {
        String u = PublicGitUrlSupport.normalizePublicHttpsUrl(rawGitUrl);
        return invokeLsRemote("公开HTTPS", () -> Git.lsRemoteRepository()
                .setRemote(u)
                .setHeads(true)
                .setTags(true)
                .call());
    }

    /**
     * 功能说明：使用 {@link UsernamePasswordCredentialsProvider} 对 HTTPS 远程执行 {@code ls-remote}。
     *
     * @param cred 凭据；用户名缺省时使用 {@code oauth2}，密码域为 Token/密码
     * @return 解析后的分支与 Tag
     * @throws HttpMessageException {@code ls-remote} 失败时
     */
    private GitRefsResult listRefsHttps(GitRepositoryCredentialEntity cred) {
        String user = StringUtils.hasText(cred.getUsername()) ? cred.getUsername() : "oauth2";
        String token = cred.getSecret();
        return invokeLsRemote("HTTPS", () -> Git.lsRemoteRepository()
                .setRemote(cred.getGitUrl().trim())
                .setHeads(true)
                .setTags(true)
                .setCredentialsProvider(new UsernamePasswordCredentialsProvider(user, token))
                .call());
    }

    /**
     * 功能说明：通过 JSch 注入内存私钥（及可选 passphrase），对 SSH 远程执行 {@code ls-remote}；会话关闭 StrictHostKeyChecking。
     *
     * @param cred 凭据；{@code secret} 为私钥 PEM，{@code sshPassphrase} 可选
     * @return 解析后的分支与 Tag
     * @throws HttpMessageException {@code ls-remote} 失败时
     */
    private GitRefsResult listRefsSsh(GitRepositoryCredentialEntity cred) {
        byte[] prv = cred.getSecret().getBytes(StandardCharsets.UTF_8);
        byte[] pp = StringUtils.hasText(cred.getSshPassphrase())
                ? cred.getSshPassphrase().getBytes(StandardCharsets.UTF_8) : null;
        return invokeLsRemote("SSH", () -> {
            LsRemoteCommand cmd = Git.lsRemoteRepository()
                    .setRemote(cred.getGitUrl().trim())
                    .setHeads(true)
                    .setTags(true)
                    .setTransportConfigCallback(transport -> configureSshTransport(transport, cred.getId(), prv, pp));
            return cmd.call();
        });
    }

    /**
     * 功能说明：执行 {@code ls-remote} 并将结果转为分支/Tag 列表；统一捕获异常并转为 {@link HttpMessageException}。
     *
     * @param logLabel 日志场景标识（如 {@code HTTPS}、{@code SSH}）
     * @param supplier 调用 JGit 返回 {@link Ref} 集合
     * @return {@link GitRefsResult}
     * @throws HttpMessageException 非 {@link HttpMessageException} 的异常均包装为 {@code 400}，{@code details} 含原因
     */
    private GitRefsResult invokeLsRemote(String logLabel, LsRemoteSupplier supplier) {
        try {
            return toResult(supplier.get());
        } catch (HttpMessageException ex) {
            throw ex;
        } catch (Exception e) {
            log.warn("[GitRefs] ls-remote({}) 失败: {}", logLabel, e.getMessage());
            throw badRequest("无法列出远程分支/Tag：" + e.getMessage());
        }
    }

    @FunctionalInterface
    private interface LsRemoteSupplier {
        Collection<Ref> get() throws Exception;
    }

    private static HttpMessageException badRequest(String details) {
        return new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, details);
    }

    /**
     * 功能说明：为 {@link SshTransport} 注册 {@link JschConfigSessionFactory}，将给定私钥加入 JSch 身份列表。
     *
     * @param transport   JGit 传输实例；非 SSH 时直接返回
     * @param credId       用于 JSch identity 命名的凭据主键（仅日志/区分用）
     * @param privateKey    私钥字节（PEM 文本的 UTF-8）
     * @param passphrase    私钥口令，无则 {@code null}
     */
    private static void configureSshTransport(Transport transport, Long credId, byte[] privateKey, byte[] passphrase) {
        if (!(transport instanceof SshTransport sshTransport)) {
            return;
        }
        sshTransport.setSshSessionFactory(new JschConfigSessionFactory() {
            @Override
            protected void configure(OpenSshConfig.Host host, Session session) {
                session.setConfig("StrictHostKeyChecking", "no");
            }

            @Override
            protected JSch createDefaultJSch(FS fs) throws JSchException {
                JSch jsch = new JSch();
                String name = "lsremote-" + (credId != null ? credId : 0);
                jsch.addIdentity(name, privateKey, null, passphrase);
                return jsch;
            }
        });
    }

    /**
     * 功能说明：将 JGit {@link Ref} 集合拆分为分支与 Tag 短名，跳过 annotated tag 的 {@code ^{} peel} 行，并排序。
     *
     * @param refs {@code ls-remote} 原始结果
     * @return 不可变语义由调用方保证；内容为新建列表
     */
    private static GitRefsResult toResult(Collection<Ref> refs) {
        List<String> branches = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        for (Ref ref : refs) {
            String name = ref.getName();
            if (name.startsWith("refs/heads/")) {
                branches.add(name.substring("refs/heads/".length()));
            } else if (name.startsWith("refs/tags/")) {
                if (name.endsWith("^{}")) {
                    continue;
                }
                tags.add(name.substring("refs/tags/".length()));
            }
        }
        branches.sort(Comparator.naturalOrder());
        tags.sort(Comparator.naturalOrder());
        return new GitRefsResult(branches, tags);
    }

    /**
     * 功能说明：在 {@code ttlMs} 有效期内返回缓存的引用列表；过期则重新拉取并写回缓存。
     *
     * @param cred   与 {@link #listRefs(GitRepositoryCredentialEntity)} 相同
     * @param ttlMs  缓存存活毫秒数；{@code <= 0} 时每次均穿透查询
     * @return 分支与 Tag 列表（缓存命中时为同一实例引用）
     * @throws HttpMessageException 穿透查询时与 {@link #listRefs(GitRepositoryCredentialEntity)} 相同
     */
    public GitRefsResult listRefsCached(GitRepositoryCredentialEntity cred, long ttlMs) {
        String key = "g" + cred.getId() + ":" + GitAuthTypeEnum.fromString(cred.getAuthType()).name();
        long now = System.currentTimeMillis();
        synchronized (cache) {
            CacheEntry ce = cache.get(key);
            if (ce != null && now - ce.time < ttlMs) {
                return ce.result;
            }
        }
        GitRefsResult r = listRefs(cred);
        synchronized (cache) {
            cache.put(key, new CacheEntry(now, r));
        }
        return r;
    }

    private record CacheEntry(long time, GitRefsResult result) {
    }

    /**
     * 功能说明：Git 远程引用列表的聚合结果（分支短名与 Tag 短名，均已排序）。
     *
     * @param branches {@code refs/heads/*} 去掉前缀后的名称
     * @param tags     {@code refs/tags/*} 去掉前缀后的名称（不含 peel 行）
     */
    public record GitRefsResult(List<String> branches, List<String> tags) {
    }
}
