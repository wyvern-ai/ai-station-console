package com.wyvern.station.infrastructure.imagebuild;

import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 功能说明：根据 Git/ZIP 来源与 Harbor 配置推导镜像在 Registry 中的 repository path（不含 registry 域名与 tag）。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public final class ImageRepositoryPathResolver {

    private static final Pattern SAFE = Pattern.compile("[^a-z0-9._-]+");

    private ImageRepositoryPathResolver() {
    }

    /**
     * 功能说明：从 Git 远程 URL 推导用作镜像名的仓库基名（经 {@link #sanitizeSegment(String)} 规范化）。
     * <p>支持带 {@code ://} 的 HTTPS/SSH URL，以及 SCP 形式（例如 {@code git@github.com:org/repo.git}）。</p>
     *
     * @param gitUrl Git 克隆地址；为空或无法解析时返回默认名
     * @return 用于组装 repository path 的片段；缺省时为 {@code app}
     */
    public static String repoBaseNameFromGitUrl(String gitUrl) {
        if (!StringUtils.hasText(gitUrl)) {
            return "app";
        }
        String trimmed = gitUrl.trim();
        if (trimmed.contains("@") && trimmed.contains(":") && !trimmed.contains("://")) {
            int colon = trimmed.lastIndexOf(':');
            if (colon > 0 && colon < trimmed.length() - 1) {
                return baseNameFromRepoPath(trimmed.substring(colon + 1));
            }
        }
        String path = gitUrl;
        try {
            URI u = URI.create(gitUrl.replace(" ", "%20"));
            path = u.getPath();
        } catch (Exception ignored) {
            int idx = gitUrl.indexOf("://");
            if (idx > 0) {
                int slash = gitUrl.indexOf('/', idx + 3);
                if (slash > 0) {
                    path = gitUrl.substring(slash);
                }
            }
        }
        return baseNameFromRepoPath(path);
    }

    private static String baseNameFromRepoPath(String path) {
        if (!StringUtils.hasText(path) || "/".equals(path)) {
            return "app";
        }
        String last = path;
        if (last.endsWith("/")) {
            last = last.substring(0, last.length() - 1);
        }
        int p = last.lastIndexOf('/');
        if (p >= 0) {
            last = last.substring(p + 1);
        }
        if (last.endsWith(".git")) {
            last = last.substring(0, last.length() - 4);
        }
        return sanitizeSegment(last);
    }

    /**
     * 功能说明：将片段规范为 Harbor/OCI 仓库路径中安全的名称段（小写、替换非法字符、限制长度）。
     *
     * @param raw 原始名称或路径末段
     * @return 仅含小写字母、数字与 {@code ._-}，两侧连字符去除，最长 200；无效时返回 {@code app}
     */
    public static String sanitizeSegment(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "app";
        }
        String s = SAFE.matcher(raw.toLowerCase(Locale.ROOT)).replaceAll("-");
        s = s.replaceAll("^-+|-+$", "");
        if (!StringUtils.hasText(s)) {
            return "app";
        }
        if (s.length() > 200) {
            s = s.substring(0, 200);
        }
        return s;
    }

    /**
     * 功能说明：合并 Harbor 默认 project 前缀、用户覆盖 path 与推导出的镜像名，得到最终 repository path。
     * <ul>
     *   <li>留空：使用 Harbor 默认 project 前缀 + 推导服务名，如 {@code default/flask-helloworld}</li>
     *   <li>只填项目（不含 {@code /}）：将其作为 project 前缀，服务名仍取自推导结果，如 {@code myproject/flask-helloworld}</li>
     *   <li>完整路径（含 {@code /}）：原样使用，如 {@code myproject/my-service}</li>
     * </ul>
     *
     * @param defaultProjectPrefix Harbor 凭据中的 project/路径前缀，可为空
     * @param userPath             用户指定的路径；含斜杠时原样使用，不含斜杠时作为 project 前缀
     * @param derivedImageName     从 Git URL 或 ZIP 文件名推导的镜像名
     * @return 不含 registry 与 tag 的 repository path
     */
    public static String resolve(String defaultProjectPrefix, String userPath, String derivedImageName) {
        String name = sanitizeSegment(derivedImageName);
        if (StringUtils.hasText(userPath)) {
            String cleaned = userPath.replaceAll("^/+|/+$", "");
            // 含斜杠：完整路径，原样使用
            if (cleaned.contains("/")) {
                return cleaned;
            }
            // 不含斜杠：视为 project 前缀，拼接推导服务名
            return cleaned + "/" + name;
        }
        String prefix = defaultProjectPrefix != null ? defaultProjectPrefix.replaceAll("^/+|/+$", "") : "";
        if (!StringUtils.hasText(prefix)) {
            return name;
        }
        return prefix + "/" + name;
    }
}
