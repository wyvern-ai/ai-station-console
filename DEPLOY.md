# AI Station Console 部署指南

## 目录

1. [环境要求](#1-环境要求)
2. [部署 K3s 集群](#2-部署-k3s-集群)
3. [构建应用](#3-构建应用)
4. [Docker Compose 启动服务](#4-docker-compose-启动服务)
5. [连接 K3s 集群](#5-连接-k3s-集群)
6. [常用运维命令](#6-常用运维命令)

---

## 1. 环境要求

| 组件 | 最低版本 | 说明 |
|------|----------|------|
| Java (JDK) | 17 | 编译和运行 |
| Maven | 3.8+ | 构建打包 |
| Docker | 20.10+ | 运行容器 |
| Docker Compose | 2.0+ | 编排服务 |
| Node.js | 20.x | 前端编译（Maven 插件会自动下载，也可手动安装） |

> **说明**：K3s 需要部署在 Linux 机器（或虚拟机）上，AI Station Console 本身可以运行在任意支持 Docker 的机器上，只要能访问 K3s API。

---

## 2. 部署 K3s 集群

> 如果已有 K8s/K3s 集群，跳过本节，直接进入第 3 步。

### 2.1 安装 K3s（Server 节点）

在需要作为控制平面的 Linux 机器上执行：

```bash
# 默认安装（会自动启动 k3s.service）
curl -sfL https://get.k3s.io | sh -

# 国内网络可使用镜像加速
curl -sfL https://rancher-mirror.rancher.cn/k3s/k3s-install.sh | \
  INSTALL_K3S_MIRROR=cn sh -
```

安装完成后验证：

```bash
sudo k3s kubectl get nodes
# 输出示例：
# NAME        STATUS   ROLES                  AGE   VERSION
# my-server   Ready    control-plane,master   1m    v1.32.x+k3s1
```

### 2.2 获取 kubeconfig

K3s 安装后会将集群配置写到 `/etc/rancher/k3s/k3s.yaml`，通常也会自动同步到当前用户的 `~/.kube/config`：

```bash
# 方式一：直接读取 K3s 默认路径
sudo cat /etc/rancher/k3s/k3s.yaml

# 方式二：读取用户 kubeconfig（若已自动同步）
cat ~/.kube/config
```

将输出内容复制保存，后续在 AI Station Console 的系统配置页面粘贴即可完成连接。

> **注意**：如果 AI Station Console 运行在**另一台机器**，需要把配置中的 `server` 地址从 `https://127.0.0.1:6443` 改为 K3s 节点的实际 IP，例如：
> ```yaml
> server: https://192.168.1.100:6443
> ```

如果 `~/.kube/config` 还不存在，可手动同步：

```bash
mkdir -p ~/.kube
sudo cp /etc/rancher/k3s/k3s.yaml ~/.kube/config
sudo chown $(id -u):$(id -g) ~/.kube/config
```

### 2.3 添加 Agent 节点（可选）

如需扩展工作节点，在其他 Linux 机器上执行：

```bash
# 获取 Server 节点的 Token
sudo cat /var/lib/rancher/k3s/server/node-token

# 在 Agent 机器上加入集群（替换 SERVER_IP 和 TOKEN）
curl -sfL https://get.k3s.io | K3S_URL=https://SERVER_IP:6443 K3S_TOKEN=TOKEN sh -
```

---

## 3. 构建应用

在**开发机**（Windows/Mac/Linux 均可）上克隆代码并打包：

```bash
git clone <仓库地址>
cd ai-station-console

# 一键打包（含前端编译，首次执行会自动下载 Node.js，约需 3~5 分钟）
mvn clean package -DskipTests
```

打包成功后，JAR 文件位于：

```
ai-station-service/target/ai-station-service-1.0.0-SNAPSHOT.jar
```

> **Windows 注意**：如果之前 Spring Boot 应用正在运行，Maven 打包会因文件被锁而失败。  
> 请先停止正在运行的服务，再执行打包命令。

---

## 4. Docker Compose 启动服务

### 4.1 启动

在项目根目录（含 `docker-compose.yml` 的目录）执行：

```bash
# 首次启动：构建镜像 + 启动 PostgreSQL + 启动应用
docker compose up -d --build

# 查看启动日志
docker compose logs -f ai-station
```

启动完成后访问：**http://localhost:8000**

### 4.2 默认数据库配置

| 参数 | 值 |
|------|----|
| 数据库名 | `ai_station` |
| 用户名 | `ai_station` |
| 密码 | `ai_station_pass` |
| 端口 | `5432` |

> **生产环境**：请复制根目录 `.env.example` 为 `.env`，修改数据库密码与鉴权配置。`docker-compose.yml` 会读取这些变量；**切勿**将真实 `.env` 提交到仓库。更多安全说明见 [SECURITY.md](SECURITY.md)。

### 4.3 自定义配置（可选）

在项目根目录创建 `.env` 文件，覆盖默认值（完整示例见 `.env.example`）：

```env
# 数据库密码（建议修改）
POSTGRES_PASSWORD=your_strong_password

# 鉴权开关（对外暴露时设为 true，并在网关注入 X-User-Id）
AUTH_ENABLED=false
```

### 4.4 首次启动说明

- **数据库初始化**：Flyway 会在应用首次启动时自动执行 `db/migration/` 下的所有 SQL 脚本，创建全部表结构和初始数据，无需手动建表。
- **启动顺序**：Docker Compose 已配置健康检查，PostgreSQL 就绪后才会启动应用，无需手动控制顺序。

---

## 5. 连接 K3s 集群

服务启动后，在页面右上角配置 K3s 连接：

1. 点击右上角 K3s 状态图标（显示"未连接"）
2. 选择 **粘贴 kubeconfig** 方式
3. 将第 2.2 节获取的 `k3s.yaml` 内容完整粘贴进去
4. 点击**保存并连接**

连接成功后状态变为"已连接"，即可使用监控大盘、集群工作负载、部署管理等功能。

> **命名空间配置**：前往**系统配置**页面，设置 `k8s.namespace` 为需要管理的默认命名空间（默认值：`platform`）。

---

## 6. 常用运维命令

```bash
# 查看所有服务状态
docker compose ps

# 实时查看应用日志
docker compose logs -f ai-station

# 重启应用（更新代码后重新打包，再执行）
mvn clean package -DskipTests
docker compose up -d --build ai-station

# 停止所有服务（数据卷保留）
docker compose down

# 停止并清除数据库数据（慎用）
docker compose down -v

# 进入 PostgreSQL 容器
docker compose exec postgres psql -U ai_station -d ai_station

# 备份数据库
docker compose exec postgres pg_dump -U ai_station ai_station > backup_$(date +%Y%m%d).sql

# 恢复数据库
cat backup_20260401.sql | docker compose exec -T postgres psql -U ai_station -d ai_station
```

---

## 附：目录结构说明

```
ai-station-console/
├── ai-station-frontend/        # Vue 3 前端源码
├── ai-station-service/         # Spring Boot 后端源码
│   └── target/
│       └── ai-station-service-*.jar   # 打包产物
├── Dockerfile                  # 镜像构建文件
├── docker-compose.yml          # 服务编排文件
└── DEPLOY.md                   # 本文档
```
