# AI Station Console — 产品设计方案

> **定位**：面向客户现场离线局域网一体机的 AI 基础设施全生命周期管理平台。
> 客户无需直接操作 k3s，通过浏览器即可完成 **部署 → 运行 → 监控 → 排障** 的完整闭环。

---

## 目录

1. [背景与目标](#1-背景与目标)
2. [产品定位](#2-产品定位)
3. [功能全景](#3-功能全景)
4. [核心功能详细设计](#4-核心功能详细设计)
5. [技术架构](#5-技术架构)
6. [后端工程结构（DDD）](#6-后端工程结构ddd)
7. [前端技术选型](#7-前端技术选型)
8. [数据库设计（模块划分）](#8-数据库设计模块划分)
9. [关键技术方案](#9-关键技术方案)
10. [分阶段交付计划](#10-分阶段交付计划)

---

## 1. 背景与目标

### 背景

- 客户环境为**离线局域网一体机**，无法访问互联网
- 底层容器编排使用 **k3s**（轻量级 Kubernetes）
- 客户现场运维人员**不具备 K8s 操作能力**
- 现有系统缺少**可视化配置编辑**能力，修改 K8s 字段需直接操作集群

### 目标

| 目标 | 说明 |
|---|---|
| **操作简洁** | 3步完成任意服务的部署，无需了解 K8s 概念 |
| **功能完善** | 部署、监控、日志、告警、配置修改，形成完整闭环 |
| **离线友好** | 单 JAR 文件，内嵌前端，一条命令启动，零外部依赖 |
| **轻量稳定** | PostgreSQL 存储，Fabric8 操作 k3s，资源占用极低 |

---

## 2. 产品定位

```
目标用户：客户现场运维人员（不懂 K8s）
核心价值：在离线一体机上，通过浏览器完成 AI 服务全生命周期管理
设计原则：操作简洁、状态透明、自助排障
部署方式：java -jar ai-station-console.jar（单文件，内嵌前端）
```

---

## 3. 功能全景

```
┌─────────────────────────────────────────────────────────────────┐
│                    AI Station Console                            │
├──────────────┬──────────────┬──────────────┬────────────────────┤
│   应用市场    │   我的部署    │  监控大盘     │    系统管理          │
│              │              │              │                    │
│ 模板浏览      │ 部署向导      │ 集群总览      │ 节点管理            │
│ 一键部署      │ 运行状态      │ 资源用量      │ 镜像仓库            │
│ 版本管理      │ 实时日志      │ GPU 监控      │ 存储管理            │
│              │ 伸缩/重启     │ 告警中心      │ 网络配置            │
│              │ 配置修改      │ 历史趋势      │ 审计日志            │
└──────────────┴──────────────┴──────────────┴────────────────────┘
```

---

## 4. 核心功能详细设计

### 4.1 应用市场

预置以下应用模板，支持扩展：

| 分类 | 模板 |
|---|---|
| AI 服务 | AI 推理服务、大模型服务、MCP 服务 |
| 训练任务 | 模型训练 Job、评估 Job |
| 向量库 | Milvus |
| 搜索引擎 | Elasticsearch |
| 消息队列 | Kafka、EMQX |
| 数据库 | PostgreSQL（Zalando Operator）、MySQL |
| 缓存 | Redis（Opstree Operator）|
| 流媒体 | SRS |
| 对象存储 | MinIO |

每个模板包含：
- `schema.json`：JSON Schema，驱动前端自动生成表单
- `metadata.json`：名称、图标、描述、版本、分类
- 对应的后端资源生成器（`AbstractK8sResourceGenerator` 子类）

#### 部署向导（三步完成）

```
第一步：基础配置（由 JSON Schema 自动生成表单）
  - 实例名称、命名空间、镜像版本

第二步：资源配置
  - CPU / 内存 / GPU 类型 / GPU 数量 / 存储
  - 部署节点（从集群节点列表选择，支持亲和性）

第三步：预览 & 确认
  - 左侧：配置摘要（只读）
  - 右侧：YAML 预览（Monaco Editor，可微调）
  - 点击「确认部署」提交到 k3s
```

---

### 4.2 我的部署（运行管理）

#### 部署列表

展示所有通过本系统部署的资源实例，字段包括：
名称、类型、状态（Running/Pending/Failed/Completed）、CPU 用量、内存用量、创建时间、操作菜单

#### 部署详情页

```
┌─────────────────────────────────────────────────────────────────┐
│  实例名称  ● 运行中     [重启] [扩缩容] [修改配置] [删除]         │
├──────────────────────────┬──────────────────────────────────────┤
│  概览                     │  Pod 实例列表                        │
│  CPU:    12%    ████░░   │  pod-0  ● Running  node-1           │
│  内存:   45%    █████░   │  pod-1  ● Running  node-2           │
│  GPU:    2块             │                                      │
│  运行时长: 2天3小时        │  [查看日志] [终端] [描述信息]         │
├──────────────────────────┴──────────────────────────────────────┤
│  实时日志（WebSocket 推送）                           [下载日志]  │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ 2026-03-25 10:23:01 INFO  Server started on port 6379   │  │
│  │ 2026-03-25 10:23:05 INFO  Ready to accept connections   │  │
│  │ _                                                        │  │
│  └──────────────────────────────────────────────────────────┘  │
├──────────────────────────────────────────────────────────────────┤
│  K8s 事件记录                                                    │
│  10:23:00  Normal   Scheduled  Pod 调度到 node-1 成功            │
│  10:23:01  Normal   Pulled     镜像拉取成功                      │
└─────────────────────────────────────────────────────────────────┘
```

#### 可视化配置修改（核心亮点）

```
点击「修改配置」→ 右侧抽屉展开
┌──────────────────────────────────────────────────┐
│  修改配置：redis-main                              │
├─────────────────────┬────────────────────────────┤
│  表单视图            │  YAML 实时预览              │
│                     │                            │
│  副本数    [2 ↑↓]   │  spec:                     │
│  内存限制  [512Mi]  │    replicas: 2             │
│  CPU限制   [1000m]  │    template:               │
│  [高级模式 ▼]       │      spec:                 │
│   环境变量 +        │        containers:         │
│   挂载配置 +        │          resources: ...    │
│   健康检查 +        │                            │
│                     │                            │
├─────────────────────┴────────────────────────────┤
│                  [取消]  [应用变更]                │
└──────────────────────────────────────────────────┘
表单与 YAML 双向联动：改表单 → YAML 更新；改 YAML → 表单更新
```

---

### 4.3 监控大盘

#### 集群总览

- 节点状态：正常/异常数量
- Pod 状态：运行中/异常数量
- CPU / 内存 / GPU / 磁盘 使用率卡片（实时）

#### 节点列表

| 字段 | 说明 |
|---|---|
| 节点名 | k3s 节点名 |
| 状态 | Ready / NotReady |
| CPU | 实时使用率 |
| 内存 | 实时使用率 |
| GPU | 已分配/总数 |
| 角色 | master / worker / GPU节点 |

#### GPU 专属监控面板（AI 场景差异化功能）

```
GPU 总览：已分配 2/8 块
┌──────────────────────────────────────────────────────────────────┐
│  node-gpu-1                                                       │
│  GPU-0  ██████████ 95%  显存: 14GB/16GB  温度: 72°C  [model-gpt] │
│  GPU-1  ████░░░░░░ 40%  显存:  6GB/16GB  温度: 58°C  [train-001] │
│  GPU-2  ░░░░░░░░░░  0%  显存:  0GB/16GB  温度: 42°C  空闲        │
└──────────────────────────────────────────────────────────────────┘
```

#### 告警中心

内置告警规则（不依赖 AlertManager，服务内自实现）：

| 告警规则 | 级别 | 触发条件 |
|---|---|---|
| 容器 OOMKilled | 高 | 容器因内存不足被杀死 |
| 容器重启超阈值 | 高 | 重启次数 > 3次/小时 |
| 节点内存超限 | 中 | 内存使用率 > 85% |
| Pod 长时间 Pending | 中 | Pending > 5分钟 |
| 节点 NotReady | 高 | 节点状态异常 |
| GPU 温度过高 | 中 | 温度 > 85°C |
| Job 执行失败 | 中 | Job 状态为 Failed |

---

### 4.4 系统管理

| 功能 | 说明 |
|---|---|
| **节点管理** | 查看节点详情、标签管理（影响部署亲和性选择） |
| **本地镜像仓库** | 查看已有镜像列表，支持 tar 包上传导入（离线关键功能） |
| **存储管理** | PV/PVC 状态查看，S3/MinIO 连接配置 |
| **审计日志** | 所有部署、修改、删除操作记录，含操作人和时间 |
| **系统配置** | k3s 连接配置（kubeconfig）、告警阈值配置 |

---

## 5. 技术架构

```
┌────────────────────────────────────────────────────────────────┐
│              前端（Vue 3 + Arco Design）                        │
│  打包为静态文件，内嵌在 JAR 的 resources/static 目录             │
│  访问 http://localhost:8080 即可，无需独立部署                   │
└───────────────────────────┬────────────────────────────────────┘
                            │ REST API + WebSocket（日志/状态实时推送）
┌───────────────────────────▼────────────────────────────────────┐
│               Spring Boot 3 管理服务                             │
│                                                                 │
│  ┌─────────────┐  ┌──────────────┐  ┌───────────────────────┐ │
│  │  模板管理    │  │   部署编排    │  │ 状态同步（Watch线程）   │ │
│  └─────────────┘  └──────────────┘  └───────────────────────┘ │
│  ┌─────────────┐  ┌──────────────┐  ┌───────────────────────┐ │
│  │  日志流服务  │  │   指标采集    │  │   告警规则引擎          │ │
│  └─────────────┘  └──────────────┘  └───────────────────────┘ │
│                                                                 │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │                      PostgreSQL                               │  │
│  │  应用模板 | 部署记录 | 操作审计 | 告警规则 | 系统配置        │  │
│  └──────────────────────────────────────────────────────────┘  │
└───────────────────────────┬────────────────────────────────────┘
                            │ Fabric8 Kubernetes Client
┌───────────────────────────▼────────────────────────────────────┐
│                          k3s                                    │
│    Deployment | Service | Job | CRD（Kafka/Milvus/Redis...）    │
└────────────────────────────────────────────────────────────────┘
```

### 技术选型

| 组件 | 选型 | 理由 |
|---|---|---|
| 后端框架 | Spring Boot 3.x | 团队熟悉，生态完善 |
| K8s 客户端 | Fabric8 7.x | 已有经验，DSL 完善 |
| 数据库 | PostgreSQL | 团队规范，生态成熟，与现有体系统一 |
| ORM | MyBatis-Plus | 团队规范，与 DDD 结构匹配 |
| DB 迁移 | Flyway | 自动版本管理 |
| 日志推送 | Spring WebSocket（SockJS） | 实时日志流 |
| 前端框架 | Vue 3 + Arco Design | 字节出品，组件丰富，国内生态 |
| 表单引擎 | form-render（阿里） | JSON Schema → 自动生成表单 |
| 代码编辑 | Monaco Editor | VS Code 同款，K8s Schema 提示 |
| 打包方式 | Maven + spring-boot-maven-plugin | 前端静态文件内嵌 JAR |

---

## 6. 工程结构

采用**前后端分离子目录**方式，两个子模块共享同一个父 pom，最终由 Maven 构建为单一 JAR。

```
ai-station-console/                        # Git 根目录
├── pom.xml                                # 父 pom（packaging=pom，管理版本与模块）
├── DESIGN.md
│
├── ai-station-service/                    # Spring Boot 后端子模块
│   ├── pom.xml                            # 子 pom（继承父 pom，含 frontend-maven-plugin）
│   ├── checkstyle.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/wyvern/station/
│       │   │   ├── AiStationServiceApplication.java       # 启动类
│       │   │   │
│       │   │   ├── adapter/                               # 适配层（所有外部触发入口）
│       │   │   │   ├── controller/                        # HTTP 入口
│       │   │   │   │   ├── AppTemplateController.java     # 应用模板
│       │   │   │   │   ├── DeploymentController.java      # 部署管理
│       │   │   │   │   ├── MonitorController.java         # 监控大盘
│       │   │   │   │   ├── LogController.java             # 日志（含 WebSocket）
│       │   │   │   │   ├── NodeController.java            # 节点管理
│       │   │   │   │   ├── AlertController.java           # 告警
│       │   │   │   │   └── SystemController.java          # 系统配置
│       │   │   │   ├── schedule/                          # 定时任务入口（时间触发）
│       │   │   │   │   └── StatusSyncScheduler.java       # 定时同步 k3s 状态
│       │   │   │   └── vo/
│       │   │   │       ├── request/                       # 请求 VO
│       │   │   │       └── response/                      # 响应 VO
│       │   │   │
│       │   │   ├── app/                                   # 应用服务层
│       │   │   │   ├── service/
│       │   │   │   │   ├── AppTemplateService.java
│       │   │   │   │   ├── DeploymentService.java
│       │   │   │   │   ├── MonitorService.java
│       │   │   │   │   ├── LogService.java
│       │   │   │   │   ├── AlertService.java
│       │   │   │   │   └── impl/
│       │   │   │   └── convert/                           # MapStruct 转换器
│       │   │   │
│       │   │   ├── infrastructure/                        # 基础设施层（稳定，不随业务变）
│       │   │   │   ├── annotation/
│       │   │   │   ├── config/
│       │   │   │   │   ├── FabricK8sConfig.java           # Fabric8 客户端配置
│       │   │   │   │   ├── WebSocketConfig.java           # WebSocket 配置
│       │   │   │   │   ├── ExceptionConfig.java           # 异常枚举注册
│       │   │   │   │   ├── MybatisPlusConfig.java         # MP 自动填充
│       │   │   │   │   ├── OpenApiConfig.java             # Swagger 配置
│       │   │   │   │   └── WebMvcConfig.java              # MVC 拦截器/参数解析
│       │   │   │   ├── dao/
│       │   │   │   │   ├── entity/
│       │   │   │   │   │   ├── BaseEntity.java
│       │   │   │   │   │   ├── AppTemplateEntity.java
│       │   │   │   │   │   ├── DeploymentRecordEntity.java
│       │   │   │   │   │   ├── AlertRuleEntity.java
│       │   │   │   │   │   └── AuditLogEntity.java
│       │   │   │   │   ├── mapper/
│       │   │   │   │   └── impl/
│       │   │   │   ├── handler/
│       │   │   │   ├── interceptor/
│       │   │   │   └── k8s/                               # K8s 基础设施封装
│       │   │   │       ├── generator/                     # K8s 资源生成器（新增模板时扩展）
│       │   │   │       │   ├── AbstractK8sResourceGenerator.java  # 模板方法抽象基类
│       │   │   │       │   └── impl/
│       │   │   │       │       ├── AppServiceGenerator.java       # AI 推理服务
│       │   │   │       │       ├── BigModelGenerator.java         # 大模型服务
│       │   │   │       │       ├── TrainJobGenerator.java         # 训练 Job
│       │   │   │       │       ├── RedisGenerator.java            # Redis
│       │   │   │       │       ├── KafkaGenerator.java            # Kafka
│       │   │   │       │       ├── MilvusGenerator.java           # Milvus
│       │   │   │       │       ├── ElasticsearchGenerator.java    # ES
│       │   │   │       │       ├── PgsqlGenerator.java            # PostgreSQL Operator
│       │   │   │       │       └── ...                            # 按需扩展
│       │   │   │       ├── K8sClientFacade.java           # Fabric8 操作门面
│       │   │   │       ├── K8sResourceGeneratorRegistry.java      # 生成器自动注册
│       │   │   │       ├── K8sWatcher.java                # Watch 事件监听机制
│       │   │   │       └── K8sMetricsClient.java          # K8s Metrics API 调用客户端
│       │   │   │
│       │   │   └── common/                                # 公共层
│       │   │       ├── exception/
│       │   │       ├── filter/
│       │   │       ├── response/
│       │   │       ├── utils/
│       │   │       ├── enumeration/
│       │   │       └── template/                          # 通用模板工具
│       │   │           ├── AppTemplateLoader.java         # classpath 模板 JSON 加载
│       │   │           └── SchemaValidator.java           # JSON Schema 校验
│       │   │
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── config-dev.yaml
│       │       ├── templates/                             # 应用模板定义（JSON）
│       │       │   ├── ai-service/{metadata.json, schema.json}
│       │       │   ├── redis/
│       │       │   ├── kafka/
│       │       │   ├── milvus/
│       │       │   └── ...
│       │       ├── db/migration/                          # Flyway 迁移脚本
│       │       │   ├── V1__create_app_template_table.sql
│       │       │   ├── V2__create_deployment_record_table.sql
│       │       │   ├── V3__create_alert_rule_table.sql
│       │       │   └── V4__create_audit_log_table.sql
│       │       └── static/                               # ← 前端 npm run build 输出到此
│       │           ├── index.html
│       │           └── assets/
│       └── test/
│
└── ai-station-frontend/                   # Vue 3 前端子目录（独立开发）
    ├── package.json
    ├── vite.config.ts                     # build.outDir → ../ai-station-service/src/main/resources/static
    ├── tsconfig.json
    ├── index.html
    └── src/
        ├── main.ts
        ├── App.vue
        ├── router/                        # Vue Router（四大模块路由）
        ├── store/                         # Pinia 状态管理
        ├── api/                           # Axios 封装 + 各模块接口
        ├── views/
        │   ├── layout/BasicLayout.vue     # 整体布局（侧边栏 + 顶部栏）
        │   ├── market/                    # 应用市场
        │   ├── deployment/                # 我的部署（列表 + 详情 + 日志）
        │   ├── monitor/                   # 监控大盘
        │   └── system/                   # 系统管理
        ├── components/                    # 公共组件
        ├── assets/                        # 静态资源
        └── utils/                         # 工具函数
```

### 构建流程

```
mvn package（在 ai-station-console/ 根目录执行）
  ↓
frontend-maven-plugin（在 ai-station-service 子模块触发）
  ├── 安装 Node.js + npm
  ├── npm install（ai-station-frontend/）
  └── npm run build → 输出到 ai-station-service/src/main/resources/static/
  ↓
spring-boot-maven-plugin 将 static/ 内嵌进 JAR
  ↓
java -jar ai-station-service/target/ai-station-service-1.0.0-SNAPSHOT.jar
  → 访问 http://localhost:8080 即可使用完整 UI
```

### AbstractK8sResourceGenerator 抽象基类设计

```java
/**
 * K8s 资源生成器抽象基类（模板方法模式）。
 * 定义统一的生成骨架：buildK8sResources() → Serialization.asYaml()。
 * 每种资源类型对应一个子类，只需实现 buildK8sResources() 和 supportedType()。
 * 新增资源类型 = 新增一个 @Component 子类，无需修改任何已有代码。
 */
public abstract class AbstractK8sResourceGenerator {

    /** 模板方法：骨架固定，子类不可覆盖 */
    public final List<String> generateResources(DeploymentConfig config) {
        return buildK8sResources(config).stream()
                .map(Serialization::asYaml)
                .collect(Collectors.toList());
    }

    /** 子类实现：返回此次部署所需的全部 K8s 资源对象列表 */
    protected abstract List<HasMetadata> buildK8sResources(DeploymentConfig config);

    /** 子类声明：自己处理哪种模板类型（用于自动注册） */
    public abstract String supportedTemplateType();

    // ========== 公共工具方法（子类按需调用）==========

    /** 构建标准 Secret（stringData 自动 Base64） */
    protected Secret buildSecret(String name, String namespace, Map<String, String> data);

    /** 构建 ClusterIP Service */
    protected Service buildClusterIPService(String name, String namespace, int port, int targetPort);

    /** 构建节点亲和性 */
    protected Affinity buildNodeAffinity(List<NodeSelectorItem> nodeSelectors);

    /** 构建 CRD 通用资源（用于 Traefik / Kafka / Milvus 等） */
    protected GenericKubernetesResource buildCrd(
            String apiVersion, String kind,
            String name, String namespace,
            Map<String, Object> spec);
}
```

---

## 7. 前端技术选型

| 技术 | 用途 |
|---|---|
| **Vue 3** | 前端框架 |
| **Arco Design Vue** | UI 组件库（字节出品） |
| **form-render** | JSON Schema → 自动生成表单（核心） |
| **Monaco Editor** | YAML 编辑器，内置 K8s Schema 提示 |
| **xterm.js** | 终端模拟器，渲染实时日志流 |
| **ECharts** | 监控趋势图 |
| **Pinia** | 状态管理 |
| **Vite** | 构建工具 |

### 前端集成到 JAR 的方式

```
Maven 构建流程：
1. frontend-maven-plugin 执行 npm run build
2. 构建产物输出到 src/main/resources/static/
3. spring-boot-maven-plugin 打包时将 static/ 内嵌进 JAR
4. Spring Boot 自动提供静态文件服务
5. 最终：java -jar ai-station-console.jar 即可访问 UI
```

---

## 8. 数据库设计（模块划分）

使用 PostgreSQL，通过 Flyway 管理版本迁移。

### 核心表

| 表名 | 说明 |
|---|---|
| `app_template` | 应用模板定义（含 schema_json、metadata） |
| `deployment_record` | 部署记录（实例名、模板类型、命名空间、状态、创建时间） |
| `deployment_resource` | 每次部署创建的 K8s 资源清单（用于删除时精确清理） |
| `alert_rule` | 告警规则配置 |
| `alert_event` | 告警事件历史 |
| `audit_log` | 操作审计日志 |
| `system_config` | 系统配置（kubeconfig 路径、告警阈值等） |

---

## 9. 关键技术方案

### 9.1 实时日志推送

```
流程：
Fabric8 → Pod 日志流（watchLog）
    ↓
后端 WebSocket Handler（逐行转发）
    ↓
前端 WebSocket 接收
    ↓
xterm.js 渲染（终端效果，支持 ANSI 颜色）
```

### 9.2 状态实时同步

```
启动时：
  后台线程通过 Fabric8 Watch 监听 k3s 的 Pod/Deployment/Job 事件
      ↓
  事件触发 → 更新 PostgreSQL 中的部署状态
      ↓
  通过 WebSocket 推送状态变更到前端
      ↓
  前端实时刷新状态标签（无需手动刷新页面）
```

### 9.3 JSON Schema 驱动表单

```
每个应用模板定义 schema.json，示例：
{
  "title": "Redis",
  "type": "object",
  "properties": {
    "name":     { "title": "实例名称", "type": "string" },
    "replicas": { "title": "副本数",   "type": "integer", "default": 1 },
    "memory":   { "title": "内存限制", "type": "string",  "default": "1Gi" },
    "nodeType": { "title": "节点类型", "type": "string",
                  "enum": ["GPU节点", "CPU节点", "不限"] }
  },
  "required": ["name"]
}

前端 form-render 读取 schema.json → 自动渲染表单
新增模板类型 = 新增 schema.json + 后端 Generator 子类
无需编写任何前端组件代码
```

### 9.4 监控指标来源

- **CPU / 内存**：k3s 内置 metrics-server，通过 K8s Metrics API 获取
- **GPU**：NVIDIA → DCGM Exporter DaemonSet；华为昇腾 → 昇腾采集 DaemonSet
- **磁盘 / 网络**：Node Exporter DaemonSet（可选，MVP 阶段可延后）
- 采集频率：15秒一次，存入 PostgreSQL（保留最近 7 天）

---

## 10. 分阶段交付计划

### MVP（第 1-6 周）：能用

- [ ] 项目初始化（Spring Boot + PostgreSQL + Fabric8）
- [ ] 前端框架搭建（Vue3 + Arco Design + form-render）
- [ ] 应用市场：5 个核心模板（AI 服务、Redis、Kafka、Milvus、训练 Job）
- [ ] 部署向导：表单 → YAML 预览 → 部署
- [ ] 部署列表：状态查看（Running / Failed / Completed）
- [ ] 实时日志查看（WebSocket）
- [ ] 基础大盘：CPU / 内存 / 节点状态

### V1.0（第 7-10 周）：好用

- [ ] 可视化配置修改（表单 + YAML 双向联动）
- [ ] 扩缩容 / 重启 / 删除
- [ ] GPU 监控面板
- [ ] K8s Events 展示
- [ ] 内置告警（OOMKilled、容器重启、Pending 超时）
- [ ] 节点管理（标签查看 / 编辑）
- [ ] 完整应用模板（覆盖所有中间件）

### V2.0（第 11-14 周）：完善

- [ ] 审计日志
- [ ] 本地镜像仓库管理（tar 包导入）
- [ ] 历史监控趋势图（7天）
- [ ] 告警规则自定义配置
- [ ] 节点维护模式
- [ ] 用户认证（简单用户名/密码，离线环境无需复杂鉴权）

---

*文档版本：v0.1 | 创建时间：2026-03-27*
