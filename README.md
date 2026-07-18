# AI Station Console

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![CI](https://github.com/wyvern-ai/ai-station-console/actions/workflows/ci.yml/badge.svg)](https://github.com/wyvern-ai/ai-station-console/actions/workflows/ci.yml)

轻量级 **k3s 管理控制台**：Spring Boot 后端 + Vue 3（Vite）前端。适合离线 / 局域网一体机场景，可将前端静态资源构建进后端 JAR，由同一进程提供 Web UI 与 API。

**Author:** [wyvern](https://github.com/wyvern-ai) · **License:** [MIT](LICENSE)

## Features

- 应用模板市场与可视化部署向导
- 多集群 k3s 连接、工作负载运维（日志 / 伸缩 / 重启等）
- 监控与告警、审计日志
- Git / SSH / Harbor 凭据与基于 Kaniko 的镜像构建流水线
- 单 JAR 或 Docker Compose 一键启动

## Screenshots

<p align="center">
  <img src="docs/screenshots/market.png" alt="应用市场" width="100%" />
</p>
<p align="center"><sub>应用市场</sub></p>

<p align="center">
  <img src="docs/screenshots/templates.png" alt="模板管理" width="100%" />
</p>
<p align="center"><sub>模板管理</sub></p>

<p align="center">
  <img src="docs/screenshots/monitor.png" alt="监控看板" width="100%" />
</p>
<p align="center"><sub>监控看板</sub></p>

## Quick start

### 环境要求

| 依赖 | 说明 |
|------|------|
| **JDK 17** | 与父 POM 中 `java.version` 一致 |
| **Maven 3.6+** | 用于构建 |
| **网络** | 首次构建需下载 Node 二进制及 npm 依赖；内网环境需配置代理或私服 |
| **PostgreSQL** | 默认 profile 为 postgres（也可用 sqlite profile） |

### 一键构建并运行

在仓库根目录执行：

```bash
mvn clean package -DskipTests
java -jar ai-station-service/target/ai-station-service-1.0.0-SNAPSHOT.jar
```

- 默认端口：**8000** → <http://localhost:8000/>
- Docker Compose（含 Postgres）：见 [DEPLOY.md](DEPLOY.md)；可先复制 `.env.example` 为 `.env` 并修改密码

### 开发模式（前后端分离）

```bash
# 后端
mvn spring-boot:run -pl ai-station-service -Dskip.installnodenpm=true -Dskip.npm=true

# 前端（另开终端）
cd ai-station-frontend && npm install && npm run dev
```

前端默认 <http://localhost:3000>，`/api` 与 `/ws` 已代理到后端 `8000`。

## Security warning

默认配置面向**本地演示**：

- `AUTH_ENABLED=false` 时 API 以固定 `dev-user` 运行，**请勿**在未受信任网络直接暴露
- 开启鉴权后仅信任网关注入的 `X-User-Id` / `X-User-Name` 头（无 JWT 签名）
- Git / SSH / Harbor / kubeconfig 等凭据在数据库中明文存储，请保护好数据库与备份

生产 / 共享局域网部署前请阅读 [SECURITY.md](SECURITY.md)。

## Docs

| 文档 | 说明 |
|------|------|
| [DEPLOY.md](DEPLOY.md) | 部署与 Docker Compose |
| [DESIGN.md](DESIGN.md) | 产品与技术设计 |
| [SECURITY.md](SECURITY.md) | 安全模型与漏洞报告 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 如何参与贡献 |

## 将前端打入 JAR（说明）

1. **构建输出位置**：前端 `vite.config.ts` 将 `build.outDir` 指向 `ai-station-service/target/classes/static`（由 Maven 打包进 JAR）。
2. **Maven 集成**：`ai-station-service/pom.xml` 使用 [frontend-maven-plugin](https://github.com/eirslett/frontend-maven-plugin)，在 `generate-resources` 阶段安装 Node/npm、`npm install`、`npm run build`。
3. **打包**：`mvn package` 将静态资源打进可执行 JAR；运行时与 `/api/**` 同端口提供服务。

### 跳过前端构建

```bash
mvn clean package -DskipTests -Dskip.installnodenpm=true -Dskip.npm=true
```

### 常见问题

- **首次构建较慢**：需下载 Node 与 npm 依赖；后续可复用 `ai-station-frontend/node_modules` 与 `.node` 缓存。
- **前端构建失败**：检查 Node 版本是否与父 POM 中 `node.version` / `npm.version` 兼容。
- **端口占用**：`--server.port=xxxx` 或修改 `application.yml`。

## License

MIT © [wyvern](https://github.com/wyvern-ai) — see [LICENSE](LICENSE).

## Star History

[![Star History Chart](https://api.star-history.com/svg?repos=wyvern-ai/ai-station-console&type=Date)](https://star-history.com/#wyvern-ai/ai-station-console&Date)
