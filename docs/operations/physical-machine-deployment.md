# Nexum Craft 物理机部署手册

本文用于在 Linux 物理机上部署 Nexum Craft（Spring Boot Backend + Nexum Runtime + PostgreSQL + Nginx）。内容基于 `10.100.30.251` 的实际部署复盘，重点记录容易漏掉的配置和验证步骤。

> 文档中的主机地址、密码、Token、密钥和证书均使用占位符。生产密钥只能通过受控的 secret 文件或部署系统注入，不能提交到 Git、写入日志或复制到聊天记录。

## 1. 部署拓扑和目录约定

生产机上的推荐布局：

```text
/opt/nexum-craft/
├── conf/
│   ├── nexum-craft.env              # 非敏感配置
│   ├── nexum-craft.secret.env       # 敏感配置，权限 0600
│   └── admin-credentials.txt        # 仅交接时临时保留，权限 0600
├── releases/
│   └── <release-id>/                # 不可变发布目录
├── current -> releases/<release-id>  # 当前生效版本
├── runtime/                         # Runtime 工作数据/必要的本地运行数据
└── backup/                          # 数据库和配置备份
```

本次部署使用的服务和端口：

| 组件 | systemd 服务 | 监听地址 | 用途 |
|---|---|---|---|
| PostgreSQL | `nexum-craft-postgres` 容器 | `127.0.0.1:5432` | Backend 和 Runtime 共用的 PostgreSQL 实例 |
| Nexum Runtime | `nexum-craft-runtime.service` | `127.0.0.1:4317` | Agent/Runtime 执行和会话持久化 |
| Spring Boot Backend | `nexum-craft-backend.service` | `*:18080` | 登录、组织、项目、会话 API |
| Backend 管理端口 | 同上 | `127.0.0.1:18081` | Actuator readiness/health，仅供运维检查 |
| Nginx | `nexum-craft-nginx.service` | `*:80`, `*:443` | 对外 HTTP/HTTPS 入口和反向代理 |

浏览器只访问 Nginx；不要把 Runtime 的 `4317` 端口暴露给浏览器或公网。Backend 负责向 Runtime 注入服务端 Token。

## 2. 部署前检查

### 2.1 磁盘和目录

先确认 `/opt` 是空间最大的可用挂载点；不要只看根分区：

```bash
df -hT
df -hT /opt
du -xhd1 /opt 2>/dev/null | sort -h
findmnt /opt
```

至少预留以下空间：

- 发布包、解压目录和回滚版本；
- PostgreSQL 数据、WAL、备份；
- Runtime session/message/event 数据；
- 工作区文件、Skill 文件和 workspace version blob；
- 日志及日志归档。

如果 `/opt` 不是独立大盘，应把 PostgreSQL 数据目录、工作区文件和备份目录迁移到有明确容量和故障域的挂载点，并在配置中使用绝对路径。不要把所有数据、备份和发布包堆在系统根分区。

### 2.2 基础软件

在目标机逐项检查：

```bash
java -version          # Backend 要求 JDK 21
mvn -version           # 仅在目标机编译时需要
bun --version          # Runtime 要求 Bun >= 1.4.4
docker --version       # PostgreSQL 容器和镜像管理
nginx -v
systemctl --version
curl --version
```

Backend 使用 Spring Boot `3.5.7`，编译级别为 Java 21；Runtime 的 `package.json` 声明 Bun `>=1.4.4`。生产部署建议构建机完成 Maven/Bun 构建，目标机只接收已验证的发布物。

### 2.3 端口和权限

```bash
ss -lntp
id root
getent passwd nexum-craft || true
```

确认 80/443、18080、18081、4317、5432 没有被无关服务占用。服务进程应使用专用低权限账号运行；只有部署、配置和 systemd 管理需要 root。敏感配置文件应为 `root` 或服务账号可读，权限不高于 `0600`。

## 3. 发布和配置

### 3.1 发布目录

每次发布创建新的不可变目录，不要直接覆盖正在运行的版本：

```bash
RELEASE_ID="nexum-craft-$(date +%Y%m%d%H%M%S)"
mkdir -p "/opt/nexum-craft/releases/$RELEASE_ID"
# 将 backend jar、nexum-runtime 构建物和前端静态文件复制到该目录
ln -sfn "/opt/nexum-craft/releases/$RELEASE_ID" /opt/nexum-craft/current
```

切换 `current` 前先完成配置检查；保留最近一个可用 release 以便回滚。不要在发布目录中保存生产密码、Token 或私钥。

### 3.2 必须一致的 Runtime 桥接配置

Backend 的配置键来自 `NEXUM_BRIDGE_URL` 和 `NEXUM_BRIDGE_TOKEN`；Runtime 的鉴权来自 `NEXUM_AUTH_TOKEN`。生产环境必须满足：

```text
NEXUM_BRIDGE_URL=http://127.0.0.1:4317
NEXUM_BRIDGE_TOKEN=<同一个 Runtime Token>
NEXUM_AUTH_TOKEN=<同一个 Runtime Token>
```

这两个变量必须复制同一个值，不能分别随机生成。可以在不打印 Token 的情况下检查：

```bash
set -a
. /opt/nexum-craft/conf/nexum-craft.env
. /opt/nexum-craft/conf/nexum-craft.secret.env
set +a
test -n "${NEXUM_AUTH_TOKEN:-}" \
  && test "${NEXUM_AUTH_TOKEN}" = "${NEXUM_BRIDGE_TOKEN:-}" \
  && echo 'Runtime/Backend token aligned'
```

Backend 对 `NEXUM_BRIDGE_TOKEN` 启用启动前非空校验。缺失或仅包含空白的值会使
`nexum.bridge` 配置绑定失败，Backend 不会进入可服务状态；systemd 发布或重启前必须先完成上述
不泄露令牌的检查。令牌只能通过受限权限的环境文件或密钥管理系统注入，不能写入 release 目录、Git、浏览器或日志。

本次最典型的坑就是安装脚本为两个变量独立生成 Token。结果是 Runtime 进程看起来是 `active`，但 Backend 调用 Runtime 返回 `401`，页面最终只显示 `Nexum Runtime 暂不可用`，容易误判为 Agent 没有启动。

### 3.3 Backend 生产配置

至少检查以下配置已经注入：

| 配置 | 说明 |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | 使用 PostgreSQL 和生产存储配置 |
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | Backend 数据库连接 |
| `NEXUM_PLATFORM_ID` | 当前私有化平台标识 |
| `NEXUM_BRIDGE_URL` / `NEXUM_BRIDGE_TOKEN` | Backend → Runtime 桥接 |
| `NEXUM_SKILL_STORAGE_ROOT` | Skill 文件存储绝对路径 |
| `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` | workspace version blob 绝对路径 |
| `DINGHAI_FILE_STORAGE_SIGNING_KEY` / `DINGHAI_FILE_STORAGE_STABLE_ID_KEY` | Skill 存储签名和稳定 ID 密钥 |
| `DINGHAI_WORKSPACE_VERSION_SIGNING_KEY` / `DINGHAI_WORKSPACE_VERSION_STABLE_ID_KEY` | workspace version 独立存储密钥 |
| `MANAGEMENT_SERVER_ADDRESS=127.0.0.1` / `MANAGEMENT_SERVER_PORT=18081` | 只在本机开放 Actuator |
| `LOG_DIRECTORY` / `LOG_ARCHIVE_DIRECTORY` | 日志及归档目录 |

生产 profile 默认要求管理员密码通过外部配置注入。不要把开发环境的默认密码和开发环境的 `NEXUM_AUTH_ADMIN_SYNC_PASSWORD=true` 带到生产。

### 3.4 Nginx 和证书

Nginx 对外提供 80/443，反向代理到 Backend `18080`。HTTPS 使用正式证书时应配置正确的证书链、域名和自动续期；临时自签名证书只适合内网验收。浏览器看到“不安全”不代表 Backend 或 Runtime 没启动，但正式环境必须更换可信证书。

升级前端或 Runtime 的 `nexum-ai` 依赖时，构建机上统一使用 `npm ci` 而不是复用旧 `node_modules` 做普通安装：`npm ci` 会删除整个 `node_modules` 后按 lockfile 重建，同时清掉 Vite 的 `node_modules/.vite` / `.vite-temp` 预打包缓存和旧版包残留，避免构建产物混入旧版 `nexum-ai`。

### 3.5 Runtime 附件存储目录

当前 `nexum-ai@1.4.0` 的大附件（含大 CSV）会写入 Runtime 附件目录，默认按 `NEXUM_ATTACHMENT_ROOT` → `${NEXUM_RUNTIME_ROOT}/attachments` → `~/.nexum/attachments` 解析。建议在 `nexum-craft-runtime.service` 的环境文件中显式设置持久化磁盘目录：

```text
NEXUM_ATTACHMENT_ROOT=/opt/nexum-craft/data/attachments
```

上游附件默认 24 小时过期（读取时标记为 `expired`）。修改该目录后按 **Runtime → Backend → Nginx** 顺序重启并做健康检查。

当前内网实例 `10.100.30.251` 使用项目本地根 CA 签发的证书（证书与私钥位于 `/opt/nexum-craft/conf/tls/`）。客户端导入根证书公钥的步骤、指纹校验与 PWA 安装说明见 [内网 HTTPS 根证书与 PWA 安装说明](./internal-https-ca.md)。

## 4. 数据库和初始化数据

### 4.1 PostgreSQL

本项目生产 profile 使用 PostgreSQL，Backend 启动时由 Flyway 执行 `classpath:db/migration` 和 `classpath:db/migration-postgresql`。数据库账号需要迁移权限；不要在应用已经启动后随意删除或重建数据库。

基本检查：

```bash
docker ps --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
docker exec nexum-craft-postgres pg_isready -U nexum_craft -d nexum_craft
```

### 4.2 组织、角色、权限和管理员

初始化定义位于：

```text
backend/src/main/resources/organization/bootstrap.json
```

当前默认定义包括：

- 部门：`lvdaxianer`；
- 角色：`platform-admin`（内置角色）；
- 权限：角色的 `*` 通配权限会展开为当前菜单和用户管理权限；
- 用户：凭据键为 `admin`，绑定部门 `lvdaxianer` 和角色 `platform-admin`。

`OrganizationBootstrapService` 在 Backend 启动时幂等补齐部门、角色、权限和关系，不删除已有业务数据。管理员用户只有在 `NEXUM_AUTH_ADMIN_USERNAME`、`NEXUM_AUTH_ADMIN_PASSWORD` 等生产凭据配置完整且通过密码策略时才会创建；凭据不完整时，部门和角色可能已经存在，但 `platform_users` 仍为 0，这不是 Runtime 问题。

首次部署时配置管理员账号，例如：

```text
NEXUM_AUTH_ADMIN_USERNAME=admin
NEXUM_AUTH_ADMIN_PASSWORD=<首次管理员密码>
NEXUM_AUTH_ADMIN_REQUIRED=true
```

首次登录成功后，建议关闭启动时同步密码的开关（如果部署模板提供该开关）：

```text
NEXUM_AUTH_ADMIN_SYNC_PASSWORD=false
```

不要把真实密码写入本手册或 Git。初始化后用数据库只核对数量和关系，不直接输出密码或密码摘要：

```bash
docker exec nexum-craft-postgres psql -U nexum_craft -d nexum_craft -c \
  "select 'departments' as item, count(*) from departments
   union all select 'roles', count(*) from roles
   union all select 'permissions', count(*) from permissions
   union all select 'platform_users', count(*) from platform_users
   union all select 'user_roles', count(*) from user_roles;"
```

至少应看到部门、角色、权限、管理员用户和用户角色关系均已初始化。若只有部门/角色没有用户，先检查管理员环境变量、密码策略和 Backend 启动日志，再重启 Backend；不要手工向用户表写入明文密码。

## 5. 启动顺序和验收

### 5.1 启动顺序

```bash
systemctl daemon-reload
systemctl enable nexum-craft-runtime.service nexum-craft-backend.service nexum-craft-nginx.service
systemctl restart nexum-craft-runtime.service
systemctl restart nexum-craft-backend.service
systemctl restart nexum-craft-nginx.service
```

Runtime 必须先能连接 PostgreSQL 并监听 `127.0.0.1:4317`，Backend 才能完成 Runtime 模型同步和会话创建。若只重启 Backend 而没有同步修复 Runtime 配置，页面错误不会消失。

> 注意：本次物理机上的 systemd 单元通过 `Requires=` 关联 Runtime、Backend 和 Nginx。重启或停止 Runtime 可能会连带停止后两个服务。修改 Runtime bundle、插件文件或环境变量后，必须按 **Runtime → Backend → Nginx** 的顺序启动，并逐级等待健康检查通过；不要只启动最外层 Nginx。

### 5.1.1 会话创建超时的 Runtime 插件检查

创建会话时，Backend 会调用 Runtime 激活平台自带的 `token-usage` 插件。如果该插件没有被打进 Runtime bundle 的自动激活列表，Runtime 会等待浏览器权限回复；Backend 默认约 30 秒后超时，页面会显示“请求超时”，但会话记录可能已经写入数据库。这类问题不是 Agent 进程未启动。

部署时同时检查以下三项：

1. 运行时自动插件列表包含 `token-usage`（平台自带插件不应等待用户逐次授权）。
2. 插件文件随发布物存在于 Runtime 旁的 `plugins/token-usage/` 目录，至少包括 `plugin.json` 和 `index.ts`；仅有清单而没有文件会导致激活失败。
3. `NEXUM_USAGE_SINK_URL` 和 `NEXUM_USAGE_SINK_TOKEN` 出现在 Runtime 实际加载的 `EnvironmentFile` 中。本机服务使用 `/opt/nexum-craft/conf/nexum-craft.env`，只写入 secret 文件但未写入该文件不会生效。

在 `nexum-ai@1.4.0` 下必须在 `createLocalRuntime({ skillRoot })` 构造 Runtime 时传入 `NEXUM_SKILL_STORAGE_ROOT`；仅把它传给随后接收已有 Runtime 的 `startNexumServer` 不会重建 Skill Registry。只在 Backend 配置该变量、而 Runtime Registry 没有使用它时，Runtime 进程和插件都可能正常，但创建会话后的个人 Skill 同步会返回 `NEXUM_SKILL_ACTIVATION_FAILED`（HTTP 500）。部署验收必须包含一次带个人 Skill 的真实会话创建，不能只检查 `/health/ready`。

`NEXUM_SKILL_STORAGE_ROOT` 及其 `.nexum/` 子目录必须由 Runtime 的运行账号（本机为 `nexum:nexum`）可写。若目录由 root 预先创建且不可写，Runtime 仍会 ready，但 Session Skill 复制到受控目录时会返回 `NEXUM_SKILL_ACTIVATION_FAILED`（HTTP 500）。修复后检查 `stat -c '%U:%G %a %n' "$NEXUM_SKILL_STORAGE_ROOT/.nexum"`，并重新执行真实 Skill 同步验收。

可用以下方式验证，不要回显 Token：

```bash
grep -E '^NEXUM_USAGE_SINK_URL=' /opt/nexum-craft/conf/nexum-craft.env
test -n "$(sed -n 's/^NEXUM_USAGE_SINK_TOKEN=//p' /opt/nexum-craft/conf/nexum-craft.env)" \
  && echo 'Runtime usage sink token configured'
journalctl -u nexum-craft-runtime.service --since '-5 min' --no-pager \
  | grep 'POST.*token-usage/activate.*status":200' || true
```

修复后，`POST /api/nexum/plugins/token-usage/activate` 应快速返回 `200`，创建会话接口应在数百毫秒内返回 `201`。如果仍然接近 30 秒，先检查实际生效的 bundle 和插件目录，再检查 Backend → Runtime Token 是否一致。

### 5.2 进程和健康检查

```bash
systemctl is-active nexum-craft-runtime.service \
  nexum-craft-backend.service nexum-craft-nginx.service

curl --fail-with-body http://127.0.0.1:18081/actuator/health
curl --fail-with-body http://127.0.0.1:18081/actuator/health/readiness

ss -lntp | grep -E ':(4317|18080|18081|5432|80|443)\\b'
```

`active` 只证明进程存在，不证明桥接可用。必须继续做下面的鉴权和业务链路检查。

### 5.3 Runtime 鉴权检查

在不回显 Token 的情况下，对一个需要 Runtime 鉴权的内部接口做检查：

```bash
set -a
. /opt/nexum-craft/conf/nexum-craft.env
. /opt/nexum-craft/conf/nexum-craft.secret.env
set +a
RUNTIME_CODE=$(curl -sS -o /dev/null -w '%{http_code}' \
  -H "Authorization: Bearer ${NEXUM_AUTH_TOKEN}" \
  http://127.0.0.1:4317/api/experimental/nexum/models)
test "$RUNTIME_CODE" != 401 && echo "Runtime auth response: $RUNTIME_CODE"

NOAUTH_CODE=$(curl -sS -o /dev/null -w '%{http_code}' \
  http://127.0.0.1:4317/api/experimental/nexum/models)
test "$NOAUTH_CODE" = 401 && echo 'Runtime rejects unauthenticated request as expected'
```

如果带 Token 的请求是 `401`，先回到第 3.2 节检查两个 Token 是否相同；不要先反复重启或修改前端。

### 5.4 登录和端到端 Smoke Test

1. 通过 `https://<host>/login` 登录管理员账号；验证码和密码按页面要求填写。
2. 确认组织管理页面能看到默认部门、角色和管理员。
3. 创建一个临时会话，确认返回 HTTP `201` 或页面进入工作区。
4. 归档并删除临时会话，确认测试数据已清理。

后端就绪但创建会话返回 `503 DELIVERY_NEXUM_UNAVAILABLE` 时，优先检查 Runtime 日志和 Token，而不是重置数据库：

```bash
journalctl -u nexum-craft-runtime.service -n 100 --no-pager
journalctl -u nexum-craft-backend.service -n 100 --no-pager
```

Smoke Test 完成后检查没有留下临时会话：

```bash
docker exec nexum-craft-postgres psql -U nexum_craft -d nexum_craft -Atc \
  "select count(*) from conversation_sessions;"
```

## 6. 常见故障排查

| 现象 | 先看什么 | 常见根因 | 修复 |
|---|---|---|---|
| 页面显示 `Nexum Runtime 暂不可用` | Backend/Runtime 日志，Runtime 请求是否 401 | `NEXUM_BRIDGE_TOKEN` 与 `NEXUM_AUTH_TOKEN` 不一致 | 对齐两个 Token，重启 Runtime 和 Backend，刷新页面 |
| `systemctl` 显示 Runtime active，但不能创建会话 | `curl` 鉴权码、`journalctl -u nexum-craft-runtime` | 只验证了进程存活，没有验证服务端鉴权和数据库 | 做 5.3、5.4 的完整检查 |
| Backend readiness UP，但会话创建 503 | Backend 日志中的 `DELIVERY_NEXUM_UNAVAILABLE` | Runtime 地址错误、Token 错误、Runtime 数据库不可用 | 检查 `NEXUM_BRIDGE_URL`、Token、4317 监听和 Runtime 数据库 |
| 能登录但看不到组织/角色 | `bootstrap.json`、数据库数量、Backend 启动日志 | 连接了错误数据库或迁移/初始化未完成 | 核对 datasource、`NEXUM_PLATFORM_ID`，重启后重新查询 |
| 有部门和角色但不能登录 admin | `platform_users`、`user_roles` 数量和管理员配置 | 管理员密码未注入、密码策略失败，用户初始化被跳过 | 补齐管理员配置，按策略设置密码，重启 Backend 后重新登录 |
| 浏览器提示“不安全” | Nginx 证书和访问域名 | 使用了自签名证书或证书域名不匹配 | 验收环境可临时接受；生产替换正式证书 |
| 端口冲突或服务启动失败 | `ss -lntp`、`systemctl status` | 旧进程、错误的端口或配置文件权限 | 停止占用者，修正配置/权限后再启动 |
| `/opt` 快满 | `df -hT`、`du -xhd1 /opt`、日志目录 | 发布包、日志、数据库和工作区共用小分区 | 清理可回滚的旧版本，迁移数据/日志到大盘，设置归档策略 |

## 7. 升级、回滚和备份

升级前：

```bash
systemctl stop nexum-craft-nginx.service nexum-craft-backend.service nexum-craft-runtime.service
pg_dump --format=custom --file=/opt/nexum-craft/backup/nexum-craft-<timestamp>.dump \
  --dbname='postgresql://<user>:<password>@127.0.0.1:5432/<database>'
cp -a /opt/nexum-craft/conf /opt/nexum-craft/backup/conf-<timestamp>
```

启动新版本前核对数据库迁移、Token、存储绝对路径和服务单元。若健康检查或端到端 Smoke Test 失败，将 `current` 指回上一个已验证 release，恢复配置后按第 5 节重新启动和验收。不要在未备份的情况下删除旧 release 或数据库目录。

## 8. 交付前检查清单

- [ ] `/opt` 或承载数据的挂载点容量足够，并已记录 `df -hT` 结果。
- [ ] JDK 21、Bun `>=1.4.4`、Docker、Nginx 和 systemd 可用。
- [ ] PostgreSQL 容器健康，Backend Flyway migration 成功。
- [ ] `NEXUM_AUTH_TOKEN` 与 `NEXUM_BRIDGE_TOKEN` 已对齐且未写入日志。
- [ ] Runtime、Backend、Nginx 均为 `active`，readiness 为 `UP`。
- [ ] Runtime 正确 Token 可鉴权，未带 Token 的请求被拒绝。
- [ ] 组织、角色、权限、管理员和用户角色关系已初始化并核验。
- [ ] 管理员可以登录，创建会话返回成功，测试会话已归档/删除。
- [ ] HTTPS 证书、systemd 自启动、日志归档和备份策略已确认。
- [ ] 生产密码、Token、私钥和真实数据库连接串没有提交到仓库或手册。
