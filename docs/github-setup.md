# GitHub 仓库后续配置（Topics / Release）

本地网络不稳定时，可在浏览器完成下列两项（代码侧已准备好 CI / Dependabot / 模板）。

## 1. Topics（仓库标签）

打开：https://github.com/wyvern-ai/ai-station-console  

右侧 **About** → 齿轮 → **Topics**，建议添加：

```text
k3s
kubernetes
spring-boot
vue
vite
docker
devops
mit-license
offline
console
```

保存即可。

## 2. 合并本分支后创建 Release

先合并分支 `feature/oss-github-tooling` 到 `main`（PR 或你有 bypass 时直接合并）。

然后打开：https://github.com/wyvern-ai/ai-station-console/releases/new  

- Tag：`v0.1.0`（Create new tag）
- Target：`main`
- Title：`v0.1.0`
- 勾选 **Generate release notes**（可选）
- 发布 **Publish release**

或在已登录 `gh` 的机器上：

```bash
gh release create v0.1.0 --title "v0.1.0" --notes "Initial open-source release of AI Station Console (MIT)." --target main
```

## 3. Dependabot alerts（网页开关）

打开：https://github.com/wyvern-ai/ai-station-console/settings/security_analysis  

确认开启：

- Dependency graph
- Dependabot alerts
- Dependabot security updates

版本升级 PR 由仓库内 `.github/dependabot.yml` 自动创建（合并本分支后生效）。

## 4. 分支保护勾选 CI（可选）

Ruleset 编辑 `protect-main`，增加：

- **Require status checks to pass**
- 勾选 `Backend (Maven)` / `Frontend (Vite)`（名称以 Actions 首次跑完后的 check 名为准）

首次合并本分支并跑完 CI 后，这些 check 才会出现在列表里。
