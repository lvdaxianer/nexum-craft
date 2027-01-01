# Nexum Craft（CloudDesk · 云工位）

> 私有化、自托管的一体化 AI 工作与编程平台：**浏览器只是客户端，项目、会话、工作区、产物与执行证据全部由服务端持久化。**

[English](README.md) | **简体中文** | [日本語](README.ja.md) | [한국어](README.ko.md)

![Vue 3](https://img.shields.io/badge/Frontend-Vue%203%20%2B%20Vite-42b883)
![Spring Boot](https://img.shields.io/badge/Backend-Spring%20Boot%203.5%20%2F%20Java%2021-6db33f)
![Nexum Runtime](https://img.shields.io/badge/Agent%20Runtime-Bun%20%2B%20nexum--ai%201.4-black)
![Database](https://img.shields.io/badge/Storage-PostgreSQL%20%2F%20SQLite-blue)

Nexum Craft（前端产品品牌：**CloudDesk / 云工位**）是基于 **Vue 3 + Spring Boot + Nexum Runtime（Bun / nexum-ai）** 构建的可私有化部署的云端一体化 AI 工作平台。用户在浏览器里即可完成 **项目管理 → 资料问答 → 需求分析 → PRD → OpenSpec → 开发 → 测试 → 部署验收** 的完整闭环。刷新页面、断网重连、重新登录或更换电脑后一切照旧，因为所有状态都保存在服务端。

---

## 目录

- [能解决什么问题](#problems)
- [核心功能](#features)
- [界面截图](#screenshots)
- [怎么使用（用户操作流程）](#usage)
- [系统架构](#architecture)
- [技术栈](#stack)
- [快速开始（本地部署）](#quickstart)
  - [方式 A：完整本地栈（PostgreSQL + Runtime + Spring Boot + 前端）](#quickstart-full)
  - [方式 B：Spring Boot SQLite POC 模式（业务库无需 PostgreSQL）](#quickstart-poc)
- [环境变量与配置说明](#config)
- [交付 POC 与流水线规则](#delivery)
- [构建、测试与冒烟验证](#testing)
- [仓库目录结构](#layout)
- [文档导航](#docs)
- [安全与生产上线检查清单](#security)

---

## 能解决什么问题 <a id="problems"></a>

| 传统 / 本地 AI 工具的痛点 | Nexum Craft 的解决方案 |
|---|---|
| AI 对话与编码进度绑死在某台电脑或浏览器标签页，刷新、崩溃、换设备就丢上下文 | **服务端权威持久化**：项目、工作区、消息、Agent 事件、产物和会话绑定全部存在服务端（PostgreSQL / 文件系统）。重新打开 `/sessions` 是恢复现场，而不是重复创建会话。 |
| AI 一上来就改代码，缺少需求、设计约束和人工把关 | **阶段门禁交付流水线**：`需求 → PRD → OpenSpec → 开发 → 测试 → 部署验收`。每阶段产物都是不可变版本，审核通过才能进入下一阶段，驳回则原地升版本（`v1 → v2`），已审版本永不被覆盖。 |
| Shell 命令失控、模型 API Key 泄露，或浏览器直接持有内部 Agent Token | **受控执行与服务端密钥托管**：工作区目录物理隔离、白名单终端解释器、权限策略（`Ask every time` / `Full Access`，显式 `deny` 优先）、服务端加密存储模型密钥，并通过 Spring Boot Bridge 转发请求——**浏览器永远不持有 Nexum Runtime Token，也看不到模型原始密钥**。 |
| 测试/部署脚本任意执行，交付结果缺乏可核验证据 | **白名单构建测试 + 证据归档**：交付只允许执行服务端固定的命令（如 `mvn test`、`npm run build`），记录退出码与日志，将 jar、`dist` 与 manifest 打包到 `.delivery-runs/{roundId}`，通过文件健康检查并人工验收后才算完成。 |
| Prompt、Skill、MCP 服务、模型配置分散，没有审核和版本管理 | **受治理的能力广场**：模型、Skill、MCP、Prompt、场景模板全部具备「审核 → 启用 → 发布」生命周期、历史版本管理和作用域控制（平台 / 项目 / 工作区）。 |
| 大模型 Token 花费是黑盒，操作缺乏审计 | **Token 计量与全链路审计**：Runtime 通过 `run.usage` Hook 触发 Token 用量插件上报到 Spring Boot，按项目 / 个人和日 / 月 / 年统计；所有关键操作写入带 `traceId` 的审计日志。 |
| 好流程难沉淀复用，工作区改坏了难恢复 | **场景模板复用、工作区 Fork 与非 Git 版本快照**：把 Prompt + Skill 组合成已发布模板；基于内容寻址的 manifest/blob 存储做快照，支持异步同步到 Dinghai 文件存储、差异对比（diff）与恢复。 |
| 代码和内部数据不能出内网 | **100% 私有化部署**：运行在企业自有网络内，对接自有的 OpenAI 兼容模型网关，数据落在自有 PostgreSQL 或 SQLite 和本地文件存储中，不依赖外部 SaaS。 |

---

## 核心功能 <a id="features"></a>

### 1. 场景化项目：一个入口，一套工作台外壳
- **唯一主入口「新建项目」**：选择场景模板 → 配置代码来源（`Git 仓库`、`普通目录`、`空白探索`）→ 选择模型 → 确认创建。系统自动完成目录初始化、资源准备和首个工作区 + 会话创建。
- **当前界面已开放**：`代码交付`、`AI 问答`、`自定义场景`（复用已发布的 Prompt + Skill 组合）。
- **向导中展示为「Coming soon」的规划场景**：代码分析、文档创作、原型验证、数据分析、定时巡检、Skill 开发工坊。
- **工作区属于项目**：每个工作区拥有独立的代码、分支、资源与 Agent 执行环境，支持 Git 克隆 / Fork 以及项目资料库（上传引用 PDF、Word、Excel、CSV、文本等资料）。

### 2. 统一云端会话工作台
- **SSE 流式持久会话**：完整消息历史、工具调用展示、任务耗时计时，刷新或断线后自动恢复状态（`Recovering state`）。
- **Plan / Build 双模式**：先出方案评审（Plan），再执行改动（Build），也可直接 Build。
- **Goal 目标模式（自主循环）**：在显式 `deny` 规则之外自动批准权限请求，并由模型驱动的 **Goal Verifier**（`createDeliveryGoalVerifier`）检查目标是否达成；未完成或可恢复异常会通过 `session.recovery.pending` 自动续跑。
- **围绕对话的内置工具**：
  - 浏览器内置**终端**（xterm.js + 白名单解释器 + 虚拟根路径沙箱）
  - **Monaco 代码编辑器**与 `dinghai-diff-viewer` 差异对比、版本历史
  - 分块附件上传（`Idempotency-Key` + `x-chunk-sha256` 校验）、CSV 采样解析、大文件通过 `attachment_search` / `attachment_read` 按需检索
  - 输入框级模型切换、权限策略设置（如 `Ask every time`）、会话分享链接（`Shared links`）、会话归档（`/sessions/archive`）
  - 独立 **会话模式**页（`/sessions`），支持跨项目的日常问答与长期主会话

### 3. 交付流水线、人工审核与证据
- 固定阶段顺序：创建轮次时自动生成 `requirement` v1（`APPROVED`），之后依次为 `prd` → `openspec` → `development` → `testing` → `deployment`。
- 只有前一阶段存在 `APPROVED` 产物时才能生成下一阶段；审核是显式人工门，带乐观锁版本校验和 `Idempotency-Key` 幂等支持。
- 测试与部署只执行服务端白名单命令；部署产物复制到 `.delivery-runs/{roundId}` 并通过文件健康检查。

### 4. 工作区版本、差异对比与恢复
- 不依赖 Git 的版本快照（`v1` 基线 + 可配置保留上限），底层为内容寻址的 manifest/blob 存储。
- 异步同步至 Dinghai 文件存储，提供同步状态面板、快照 diff 对比、一键恢复和启动时磁盘恢复检查。
- 详细运维 RPO 与恢复手册见 [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md)。

### 5. 受治理的能力广场
- **模型广场**：接入 OpenAI 兼容的文本 / 多模态模型，配置上下文窗口、最大输出、能力标签，支持一键**连通性探测（Probe）**，API Key 由平台加密统一管理（`NEXUM_MODEL_CREDENTIAL_KEY`）。审核通过的模型由服务端同步到 Nexum Runtime（接口不对浏览器开放）。
- **Skill 广场**：上传包含 `SKILL.md` 的 ZIP 包（上限：压缩包 100 MB / 解压后 500 MB / 2000 个条目，拒绝不安全路径）。流程：`待审核` → 审核通过 → 启用 → 发布（并可提升为 Runtime 全局可用）。同名已启用 Skill 拒绝覆盖。
- **MCP 广场**：登记 MCP 工具服务（如 STDIO 传输），支持审核状态与作用域管理；Runtime 启动后从受保护的 `active-config` 接口同步已审核的全局 MCP，失败时保留 last-known-good 集合。
- **Prompt 与场景模板广场**：创建和版本化管理 Prompt，经审核发布后，可将 Prompt + Skills 打包成可复用的自定义场景模板。

### 6. 企业级治理与安全
- **组织与 RBAC 权限**：部门、人员、角色与细粒度菜单权限（`platform-admin`、项目、会话、广场、审计等），路由与导航按权限过滤。
- **加固登录**：SVG 图形验证码（带次数限制）、RSA 加密密码传输（`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY`）、登录限流、短时 Access Token + HttpOnly Refresh Cookie（「记住我」7 天免登录）。
- **审计与 Token 洞察**：带 `traceId` 的操作审计日志，以及按项目排行的 Token 消耗看板（日 / 月 / 年维度）。
- **Git 凭据管理**：每个用户在「账号设置 → Git 凭据」维护自己的私有仓库拉取凭据。
- **文章分享**：将生成的文章通过带签名的公开链接分享（`/share/articles/:token`）。
- **界面多语言**：Web 界面本身支持顶栏一键切换 **中文** 与 **English**。

---

## 界面截图 <a id="screenshots"></a>

以下截图和录屏均来自本地真实运行的完整栈（Spring Boot `dev` + Nexum Runtime + Vue 3 前端），非静态原型图。GIF 动图会在页面内自动循环播放；点击每张动图下方的 MP4 链接可查看更流畅的高帧率版本。

### 录屏演示

**1. 场景化新建项目向导——切换不同场景会动态改变资源配置项（代码来源三选一 vs. Prompt + Skill 能力组合），全程未提交创建：**

![新建项目向导演示（GIF）](docs/screenshots/demos/demo-wizard.gif)

[▶ 查看更流畅的 MP4 视频（约 18 秒）](docs/screenshots/demos/demo-wizard.mp4)

**2. 云端会话工作台——打开内置沙箱终端执行白名单命令（`help`、`ls`、`pwd`），再打开 Monaco 工作区编辑器与版本时间线：**

![会话工作台终端与编辑器演示（GIF）](docs/screenshots/demos/demo-workbench.gif)

[▶ 查看更流畅的 MP4 视频（约 20 秒）](docs/screenshots/demos/demo-workbench.mp4)

**3. 受治理的能力广场——模型实时连通性探测与延迟提示、`New model` 新建抽屉、Prompt 审核标签页切换：**

![模型与 Prompt 广场演示（GIF）](docs/screenshots/demos/demo-market.gif)

[▶ 查看更流畅的 MP4 视频（约 17 秒）](docs/screenshots/demos/demo-market.mp4)

### 静态截图

以下截图均来自本地真实运行的完整栈（Spring Boot `dev` + Nexum Runtime + Vue 3 前端），非静态原型图。

| 登录页（CloudDesk / 云工位） | 工作台首页（Dashboard） |
|---|---|
| ![登录页](docs/screenshots/login.png) | ![Dashboard](docs/screenshots/dashboard.png) |

**新建项目向导——选择工作场景与代码来源（Git / 目录 / 空白）：**

![新建项目场景向导](docs/screenshots/project-create.png)

**云端会话工作台——持久化 Agent 对话、分支上下文、Plan/Build 与 Goal 模式、模型切换、终端与编辑器入口：**

![云端会话工作台](docs/screenshots/session-workbench.png)

**项目列表与模型广场（集中模型管理 + 实时连通性探测）：**

| 项目列表 | 模型广场 |
|---|---|
| ![项目列表](docs/screenshots/projects.png) | ![模型广场](docs/screenshots/model-marketplace.png) |

**受治理的 MCP 与 Prompt 广场（审核、版本与作用域控制）：**

| MCP 广场 | Prompt 广场 |
|---|---|
| ![MCP 广场](docs/screenshots/mcp-marketplace.png) | ![Prompt 广场](docs/screenshots/prompt-marketplace.png) |

领域模型与存储边界（业务库 vs. Runtime 会话存储 vs. 平台文件系统）：

![领域模型关系图](docs/product/assets/domain-relations.png)

---

## 怎么使用（用户操作流程） <a id="usage"></a>

1. **登录平台**：浏览器打开 `http://localhost:11112/login`，输入平台管理员分配的账号（本地 `dev`/`poc` 默认账号：`admin` / `Thing@123456`）和验证码。如需英文界面，可在顶栏切换。
2. **配置模型（管理员）**：进入 **广场 → 模型广场 → New model（新建模型）**：
   - 填写 OpenAI 兼容的 Base URL、模型名称 / ID 和 API Key。
   - 点击 **Probe** 测试连通性后启用。审核通过的全局模型会自动同步到 Nexum Runtime（或在创建会话前同步），之后浏览器端不再接触明文密钥。
3. **（可选）准备公共能力**：在对应广场上传 Skill（含 `SKILL.md` 的 ZIP）、MCP 配置、Prompt 或场景模板。新上传内容默认为 `待审核`，管理员审核通过并启用后生效。
4. **新建项目**：点击右上角 **New project**（`/projects/new`）：
   - 选场景：`代码交付`（阶段门禁流水线）、`AI 问答`（围绕资料长期问答）或 `自定义场景`。
   - 选代码来源：远程 Git 仓库（自动使用你的 **Git 凭据**）、服务器已有目录，或全新空白目录。
   - 填写名称和描述并提交，系统一次性完成项目、首个工作区和绑定会话的初始化，直接进入会话。
5. **按需添加工作区 / 资料**：在项目卡片上点击 **New workspace** 新建或 Fork 分支工作区；在 **Project materials（项目资料库）** 上传参考资料。
6. **在会话中干活**：进入工作区会话（`/workspaces/:id/session`）或顶部 **Sessions**（`/sessions`）：
   - 用 **Plan / Build** 切换「先评审方案 / 直接执行」，或开启 **Goal mode** 进行多步自主执行与自动验收。
   - 在输入框工具栏切换模型（如 `deepseek-v4-pro`）、调整权限策略（每次询问 / 完全访问）。
   - 点击工作台顶部的 **终端** 或 **Editor** 运行白名单命令、查看或修改文件与 diff。
7. **跑交付轮次与产物审核（代码交付）**：
   - 提交需求材料创建交付轮次，按顺序生成 `PRD → OpenSpec → 开发 → 测试 → 部署` 各阶段产物。
   - 在产物/交付面板中审核：**通过** 解锁下一阶段；**驳回并填写意见** 让 AI 在原阶段升版本重做。
   - 从界面（或 `POST /api/v1/deliveries/{roundId}/testing/run`、`/deployment/run`）触发测试与部署，查看日志与执行证据，最后人工验收。
8. **版本保护与分享归档**：
   - 在工作区版本页（`/workspaces/:id/versions`）创建快照、对比差异或回滚恢复。
   - 使用 **Shared links** 生成会话分享链接，或用 **Archive session** 归档已结束的会话（归档列表在 `/sessions/archive`）。
9. **查看用量与审计**：在 **Audit Logs → Token Ranking** 查看各项目 Token 消耗排行，在 **Audit Logs** 查看操作审计记录。

---

## 系统架构 <a id="architecture"></a>

```text
┌───────────────────────────────────────────────────────────────────────┐
│ 浏览器（Vue 3 + TypeScript + Vite + Pinia + Element Plus，支持 PWA）    │
│  - 不持有 Runtime Token，也不持有模型原始 API Key                       │
│  - 只请求 Spring Boot `/api/v1`（REST + SSE 代理）                      │
└───────────────────────────────┬───────────────────────────────────────┘
                                │ HTTP / SSE（Bearer Access Token）
                                ▼
┌───────────────────────────────────────────────────────────────────────┐
│ Spring Boot 3.5 业务后端（Java 21，端口 8080）                          │
│  - 认证（JWT + 刷新 Cookie + 验证码 + RSA）、RBAC、组织角色权限         │
│  - 项目、工作区、资料库、会话、交付轮次                                │
│  - 产物审核（乐观锁）、受控测试/部署与证据归档                          │
│  - Skill / MCP / Prompt / 模型 / 场景模板广场（审核流）                 │
│  - 工作区快照与 Dinghai 文件存储同步、审计、Token 用量接收              │
│  - 轮次级 Nexum Bridge（在服务端注入 NEXUM_BRIDGE_TOKEN）               │
└───────────────┬───────────────────────────────┬───────────────────────┘
                │ JDBC / JPA / Flyway           │ 内部 HTTP + SSE 桥接
                ▼                               ▼（127.0.0.1:4317，仅本机回环）
┌──────────────────────────────┐  ┌─────────────────────────────────────┐
│ 业务数据库                   │  │ Nexum Runtime（Bun >= 1.4.4，        │
│  - PostgreSQL（dev / prod）  │  │ nexum-ai 1.4.0，仅监听回环地址）      │
│  - SQLite（`poc` profile）   │  │  - OpenAI 兼容模型端口               │
└──────────────────────────────┘  │  - 插件：token-usage（用量上报）      │
                                  │    + requirement-orchestration 编排  │
┌──────────────────────────────┐  │  - Goal 验收器与 GoalRun 自动恢复    │
│ PostgreSQL（`nexum_*` 表）   │◄─┤  - 从平台 active-config 同步模型/MCP │
│  - Runtime 会话、消息、事件、│  │  - 只读写自己的 `nexum_*` 表         │
│    执行与幂等记录            │  └─────────────────────────────────────┘
└──────────────────────────────┘   （dev/prod 中 Runtime 与 Spring 必须连
                                    同一个 PostgreSQL）
┌───────────────────────────────────────────────────────────────────────┐
│ 服务端文件系统与本地对象存储（默认根目录 `runtime/`）                   │
│  - workspaces/  skill-files/  workspace-version-blobs/  data/  logs/   │
│  - `.delivery-runs/{roundId}` 部署产物包                               │
└───────────────────────────────────────────────────────────────────────┘
```

核心架构约束：
- **数据库身份一致**：`dev`/`prod` 下 Spring Boot 与 Nexum Runtime 必须连接同一套 PostgreSQL，以便 Runtime 读取平台保存的 Session 绑定。`start-local-runtime.sh` 与 Runtime 启动时都会校验主机、端口、库名一致性，不一致则拒绝监听端口。
- **表归属隔离**：Runtime 只管理自己的 `nexum_*` 表；业务事实由 Spring Boot 业务表持有，平台表结构通过 Flyway 迁移。
- **一致性三件套**：创建与执行入口支持幂等键（`Idempotency-Key`），审核使用乐观锁校验版本，Session 绑定对账业务库与 Runtime 状态。
- **Runtime 仅对内**：浏览器绝不直接请求 `4317` 端口，所有 Runtime 流量都经过 Spring Boot 鉴权后的 Bridge 转发。

---

## 技术栈 <a id="stack"></a>

| 层次 | 技术选型 |
|---|---|
| 前端 | Vue 3.5、TypeScript 6、Vite 8、Pinia 4、Vue Router、Element Plus 2.14、SCSS |
| 浏览器编辑器与解析 | Monaco Editor 0.58、xterm.js 6、`dinghai-diff-viewer`、`nexum-ai` ChatSurface、PDF.js、Mammoth（Word）、SheetJS（Excel） |
| 前端工程化 | `vite-plugin-pwa`、Vitest（单测）、Playwright（E2E） |
| 业务后端 | Spring Boot 3.5.7、Java 21、Spring Security、Spring Data JPA、Flyway、Actuator、Maven |
| 存储 | PostgreSQL（dev/prod 业务库 + Runtime 持久化）、SQLite（`poc` 模式，测试用 H2）、Dinghai File Storage（默认 `local` provider） |
| Agent Runtime | Bun >= 1.4.4、`nexum-ai@1.4.0`、OpenAI 兼容模型网关、MCP（Model Context Protocol） |

---

## 快速开始（本地部署） <a id="quickstart"></a>

### 前置依赖

- **JDK 21+** 与 **Maven 3.8+**
- **Node.js 22.12+**（或 >= 20.19；维护者本地使用 Node 24 LTS）及 npm
- **Bun >= 1.4.4**（`nexum-runtime` 中 `nexum-ai@1.4.0` 的硬性要求）
- **PostgreSQL 15+**（完整 Agent 会话需要，请先建空库，如 `nexum_craft`）。若只想跑 Spring 侧业务闭环，可用下方的 [SQLite POC 方式](#quickstart-poc)。

### 方式 A：完整本地栈（PostgreSQL + Runtime + Spring Boot + 前端） <a id="quickstart-full"></a>

需要启动 **3 个进程**：Spring Boot（`:8080`）、Nexum Runtime（`127.0.0.1:4317`）、Vite 前端（`:11112`）。

#### 1. 准备环境变量与令牌

请在仓库外的本地环境文件或终端中导出以下变量，切勿把真实密钥和令牌提交进 Git：

```bash
# 平台标识与数据库（Spring 和 Runtime 指向同一个 PostgreSQL）
export NEXUM_PLATFORM_ID='company-demo'
export DB_NAME='nexum_craft'
export DB_USER='nexum_craft'
export DB_PASSWORD='CHANGE_ME_DB_PASSWORD'
export SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5432/${DB_NAME}"
export SPRING_DATASOURCE_USERNAME="$DB_USER"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"
export NEXUM_DATABASE_URL="postgresql://${DB_USER}:${DB_PASSWORD}@127.0.0.1:5432/${DB_NAME}"

# Runtime 桥接令牌：NEXUM_AUTH_TOKEN（Runtime）必须与 NEXUM_BRIDGE_TOKEN（Spring）完全一致
export NEXUM_AUTH_TOKEN='local-runtime-token-change-me'
export NEXUM_BRIDGE_TOKEN="$NEXUM_AUTH_TOKEN"
export NEXUM_PORT=4317
export NEXUM_HOST=127.0.0.1

# 可选：Runtime 启动引导模型（也可以不配——在模型广场配置后由 Spring 在创建会话前同步）
export NEXUM_MODEL_ID='poc-model'
export NEXUM_MODEL_BASE_URL='https://api.openai.com/v1'   # 任意 OpenAI 兼容 /v1 地址
export NEXUM_MODEL_NAME='your-model-name'
export NEXUM_MODEL_API_KEY='your-model-api-key'

# 可选：本地存储根目录（默认解析到 <仓库根>/runtime/...）
export NEXUM_RUNTIME_ROOT="$(pwd)/runtime"
```

> 数据库一致性校验：`start-local-runtime.sh` 会比对 `SPRING_DATASOURCE_URL` 与 `NEXUM_DATABASE_URL` 的主机、端口和库名；Runtime 启动前也会校验 `NEXUM_PLATFORM_DATABASE_URL`。另外 `NEXUM_BRIDGE_TOKEN` 不能为空——缺失或纯空白时 Spring Boot 启动阶段直接拒绝加载。

#### 2. 启动 Spring Boot 后端（`dev` profile，端口 `8080`）

```bash
# 终端 1（仓库根目录）
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL SPRING_DATASOURCE_USERNAME SPRING_DATASOURCE_PASSWORD NEXUM_PLATFORM_ID
export NEXUM_BRIDGE_TOKEN
mvn -f backend/pom.xml spring-boot:run
```

- Flyway 会自动执行数据库迁移。
- `dev` profile 默认初始化管理员：用户名 `admin`、密码 `Thing@123456`（可通过 `NEXUM_AUTH_ADMIN_PASSWORD` 覆盖；非本机开发环境请立即修改）。
- 健康检查：`curl http://127.0.0.1:8080/actuator/health` 返回 `{"status":"UP"}`。

#### 3. 启动 Nexum Runtime（Bun，端口 `4317`）

```bash
# 终端 2（仓库根目录；确保已导出上面同一组环境变量）
cd nexum-runtime
npm ci
npm ls nexum-ai --depth=0   # 必须显示唯一的 nexum-ai@1.4.0
cd ..
./scripts/start-local-runtime.sh
```

- `start-local-runtime.sh` 会自动把平台 API 指向 `http://127.0.0.1:8080` 并传入 Spring 数据库地址做一致性校验。
- Runtime 仅监听 `127.0.0.1:4317`，不要对外暴露，也不要让浏览器直连。
- Token 用量回传（可选）：设置 `NEXUM_USAGE_SINK_URL=http://127.0.0.1:8080/api/internal/nexum/token-usage` 和 `NEXUM_USAGE_SINK_TOKEN=$NEXUM_BRIDGE_TOKEN`（Spring 的 `nexum.bridge.sink-token` 默认取 `NEXUM_BRIDGE_TOKEN`）。

#### 4. 启动前端（Vite，端口 `11112`）

```bash
# 终端 3（仓库根目录）
cd frontend
npm ci
# 默认 VITE_API_MODE=http，/api 代理到 http://localhost:8080
npm run dev
```

浏览器打开 `http://localhost:11112` 即可。Vite 会把 `/api` 代理到 `VITE_DEV_API_ORIGIN`（默认 `http://localhost:8080`）。

### 方式 B：Spring Boot SQLite POC 模式（业务库无需 PostgreSQL） <a id="quickstart-poc"></a>

如果只想快速验证 Spring 侧 **模型 → 项目 → 工作区 → 工作台 → Coding / 交付 API** 的最小闭环，不想起 PostgreSQL：

```bash
SPRING_PROFILES_ACTIVE=poc mvn -f backend/pom.xml spring-boot:run
# 然后按上面第 4 步启动前端（cd frontend && npm ci && npm run dev）
```

- 业务数据默认写入仓库根目录 `runtime/nexum-craft.sqlite`；工作区文件写入 `runtime/workspaces`；Skill 文件写入 `runtime/skill-files`。删除 `runtime/` 即可清理本地 POC 数据。
- `poc` 默认管理员同样是 `admin` / `Thing@123456`，Actuator 管理端口为 `127.0.0.1:8081`。
- `poc` 使用单连接 Hikari 连接池保证 SQLite 事务一致，仅适合本地验证，不适合生产并发。
- **注意**：独立的 Nexum Runtime 本身要求 `NEXUM_DATABASE_URL`（PostgreSQL）保存会话。SQLite `poc` 免掉的是 Spring 业务库的 PostgreSQL 依赖；若要接通真实 Nexum Agent 对话，Runtime 侧仍需 PostgreSQL。从 Git worktree 启动时，建议显式把 `NEXUM_RUNTIME_ROOT` 指向主仓库的绝对 `runtime/` 路径。

---

## 环境变量与配置说明 <a id="config"></a>

常用环境变量（完整模板见 [`.env.example`](.env.example)）：

| 变量名 | 默认值 / 适用 Profile | 说明 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev`（PostgreSQL）、`poc`（SQLite）、`prod`（生产加固）、`test`（H2） |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | dev/prod 必填 | 业务数据库 JDBC 连接信息 |
| `NEXUM_PLATFORM_ID` | poc 默认 `poc-platform` | 平台逻辑标识（多租户隔离边界） |
| `NEXUM_RUNTIME_ROOT` | `<repo>/runtime` | 工作区、Skill、版本 blob、日志的根目录 |
| `NEXUM_WORKSPACE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspaces` | 工作区物理根目录 |
| `NEXUM_SKILL_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/skill-files` | Skill ZIP 本地存储目录 |
| `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` | `${NEXUM_RUNTIME_ROOT}/workspace-version-blobs` | 快照内容寻址 blob 存储目录 |
| `NEXUM_AUTH_ADMIN_USERNAME` / `NEXUM_AUTH_ADMIN_PASSWORD` | dev/poc 默认 `admin` / `Thing@123456`；**prod 必须提供密码** | 初始平台管理员引导；prod 未提供密码会启动失败 |
| `NEXUM_BRIDGE_TOKEN` | **必填（非空白）** | Spring → Runtime 桥接令牌 |
| `NEXUM_AUTH_TOKEN` | Runtime 必填 | Runtime 的 Bearer 令牌；本地桥接时必须等于 `NEXUM_BRIDGE_TOKEN` |
| `NEXUM_DATABASE_URL` | Runtime 必填 | Runtime PostgreSQL 连接串（`postgresql://user:pass@host:5432/db`） |
| `NEXUM_HOST` / `NEXUM_PORT` | `127.0.0.1` / 必填 | Runtime 监听地址和端口（本地示例用 `4317`） |
| `NEXUM_MODEL_ID` / `NEXUM_MODEL_BASE_URL` / `NEXUM_MODEL_NAME` / `NEXUM_MODEL_API_KEY` | 可选引导项 | Runtime 启动时的初始模型；可省略，改由 Spring 模型广场同步 |
| `NEXUM_MODEL_CREDENTIAL_KEY` | dev/poc 本地默认值 | 模型密钥落库加密密钥——生产必须更换 |
| `NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` | 本地可选 | 登录密码解密用 PKCS#8 Base64 RSA 私钥 |
| `NEXUM_ARTICLE_SHARE_TOKEN_KEY` | 本地默认值 | 文章公开分享链接签名密钥——生产必须更换 |
| `NEXUM_ATTACHMENT_ROOT` / `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` | 默认上限 `100 MiB` | 附件缓存目录与单文件上限（分块默认 `8 MiB`） |
| `NEXUM_USAGE_SINK_URL` / `NEXUM_USAGE_SINK_TOKEN` | 可选 | Runtime Token 用量插件上报地址与令牌 |
| `VITE_API_MODE` / `VITE_DEV_API_ORIGIN` | `http` / `http://localhost:8080` | 前端 API 适配模式与 Vite `/api` 代理目标（纯页面开发可设 `mock` 使用 Mock 传输层） |
| `MANAGEMENT_SERVER_ADDRESS` / `MANAGEMENT_SERVER_PORT` | prod 默认 `127.0.0.1` / `8081` | Actuator 管理端点绑定地址（生产保持回环监听） |

---

## 交付 POC 与流水线规则 <a id="delivery"></a>

交付模块在 REST `/api/v1` 上建模了完整的 **「需求材料 → PRD → OpenSpec → 开发 → 测试 → 部署验收」** 流程：

1. **创建交付轮次**：`POST /api/v1/workspaces/{workspaceId}/deliveries`，请求头带 `Idempotency-Key`，正文为 `{ "title", "content" }`。每个工作区只有一份源材料：重复提交相同内容幂等返回，内容冲突返回 `409`；创建时自动生成 `requirement` v1（状态 `APPROVED`）。
2. **生成阶段产物**：`POST /api/v1/deliveries/{roundId}/artifacts`，传 `{ "stage": "prd", "content": "..." }`。阶段严格固定为：`requirement`、`prd`、`openspec`、`development`、`testing`、`deployment`。新产物状态为 `PENDING_REVIEW`；被驳回的阶段重新生成时版本号递增，并通过 `previousArtifactId` 关联上一版。
3. **人工审核产物**：`POST /api/v1/deliveries/{roundId}/artifacts/{stage}/review`，传 `{ "version", "approved", "comment" }`。已审核版本不可覆盖或重复审核（返回 `409 DELIVERY_INVALID_STATE`）。
4. **测试与部署执行**：
   - `POST /api/v1/deliveries/{roundId}/testing/run`
   - `POST /api/v1/deliveries/{roundId}/deployment/run`
   - 客户端不能传任意命令字符串。POC 只跑固定命令：后端 `mvn test` / `mvn package -DskipTests`，前端 `npm run test:unit` / `npm run build`。
   - 部署会把后端 jar、前端 `dist` 和 manifest 复制到 `.delivery-runs/{roundId}`，只有文件健康检查通过才把 deployment execution 标记为 `SUCCEEDED`。
- **权限与租户边界**：所有交付接口都要求登录且具备 `menu:projects` 权限；`platformId` 一律从认证主体解析，拒绝客户端传入。

完整字段与错误码见 [`apis/delivery.md`](apis/delivery.md)。

---

## 构建、测试与冒烟验证 <a id="testing"></a>

```bash
# 后端（使用独立 H2 内存库 + test profile，不连开发/生产库）
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package

# 前端
cd frontend
npm run typecheck          # vue-tsc --noEmit
npm run test:unit          # vitest run
npm run build              # 类型检查 + 生产构建到 frontend/dist
npm run test:e2e           # Playwright E2E

# Nexum Runtime
cd nexum-runtime
npm run typecheck          # tsc --noEmit
npm test                   # bun test
```

端到端交付冒烟脚本（需要 `NEXUM_DATABASE_URL` 指向可用的 PostgreSQL）：

```bash
NEXUM_DATABASE_URL='postgresql://user:pass@127.0.0.1:5432/nexum_craft' ./scripts/delivery-poc-smoke.sh
```

脚本会自动拉起绑定测试模型的 Nexum Runtime，验证认证、Capabilities、Session 与 PostgreSQL 恢复，再执行 Spring/H2 交付闭环和前端生产构建。

---

## 仓库目录结构 <a id="layout"></a>

```text
.
├── backend/                 # Spring Boot 3.5（Java 21）业务平台、Flyway 迁移、交付与 RBAC
├── frontend/                # Vue 3 + Vite + TypeScript 前端（CloudDesk UI、各广场、会话工作台）
├── nexum-runtime/           # 独立 Bun + nexum-ai Runtime（回环 HTTP/SSE、插件、持久化）
├── scripts/                 # start-local-runtime.sh、delivery-poc-smoke.sh、浏览器诊断脚本
├── apis/                    # 各模块 REST API 文档（认证、交付、模型、Skill、MCP 等 18 个模块）
├── docs/
│   ├── product/             # 产品设计文档与架构/领域模型图
│   ├── operations/          # 部署、TLS、工作区版本与灾难恢复运维手册
│   ├── screenshots/         # README 真实运行截图
│   └── nexum-runtime-springboot-protocol.md
├── openspec/                # OpenSpec 变更提案与规格
├── runtime/                 # 本地运行数据（已 gitignore：SQLite、工作区、Skill 文件、日志）
├── .env.example             # 环境变量模板
└── README*.md               # 多语言 README（默认英语）
```

---

## 文档导航 <a id="docs"></a>

| 文档 | 内容 |
|---|---|
| [`docs/product/README.md`](docs/product/README.md) | 产品定位、场景模板体系、三插槽工作台骨架、生命周期设计 |
| [`docs/product/01-scenarios-and-interaction.md`](docs/product/01-scenarios-and-interaction.md) | 各场景交互细节与原型图 |
| [`docs/nexum-runtime-springboot-protocol.md`](docs/nexum-runtime-springboot-protocol.md) | Spring Boot ↔ Nexum Runtime 桥接协议 |
| [`nexum-runtime/README.md`](nexum-runtime/README.md) | Runtime 环境变量、Goal 模式验收与恢复、附件机制、`nexum-ai` 升级注意事项 |
| [`backend/README.md`](backend/README.md) | 后端 profile、生产启动要求、Skill ZIP 校验规则 |
| [`apis/delivery.md`](apis/delivery.md) · [`apis/auth.md`](apis/auth.md) · [`apis/model-management.md`](apis/model-management.md) | 模块接口契约（全部 18 个模块见 `apis/` 目录） |
| [`docs/operations/workspace-versioning-recovery.md`](docs/operations/workspace-versioning-recovery.md) | 工作区版本存储、RPO 与恢复手册 |
| [`docs/operations/physical-machine-deployment.md`](docs/operations/physical-machine-deployment.md) | 物理机 / 裸机部署指南 |

---

## 安全与生产上线检查清单 <a id="security"></a>

- 生产使用 `SPRING_PROFILES_ACTIVE=prod`，并通过 Secret 管理系统注入 `NEXUM_AUTH_ADMIN_PASSWORD`——生产环境**未提供该变量会直接启动失败**，不存在默认密码。
- 为 `NEXUM_BRIDGE_TOKEN`、`NEXUM_AUTH_TOKEN`、`NEXUM_MODEL_CREDENTIAL_KEY`、`NEXUM_ARTICLE_SHARE_TOKEN_KEY`、Dinghai 签名密钥、`NEXUM_AUTH_PASSWORD_ENCRYPTION_PRIVATE_KEY` 配置独立强随机值；本地桥接时保持 `NEXUM_BRIDGE_TOKEN == NEXUM_AUTH_TOKEN`。
- Nexum Runtime 保持绑定 `127.0.0.1`（或受防火墙保护的内网地址），绝不对浏览器开放 `4317` 端口。
- 生产环境 Actuator 管理端点保持 `127.0.0.1:8081`，如需远程排查必须走受控运维代理，排查完恢复日志级别。
- 不要把 `.env`、真实 API Key、数据库密码或 Token 提交进仓库；也不要写进 `VITE_*` 变量——所有 `VITE_` 前缀变量都会被打进前端浏览器包。
- 生产环境把 `NEXUM_RUNTIME_ROOT`（及 `NEXUM_ATTACHMENT_ROOT`）指向持久化并纳入备份的磁盘卷。

---

[English](README.md) | **简体中文** | [日本語](README.ja.md) | [한국어](README.ko.md)
