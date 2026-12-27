# Nexum Craft Backend

Spring Boot 业务后端，负责私有化平台的认证、组织、权限、项目和工作区业务边界。nexum-ai Agent Runtime 由独立服务承载，后续通过 Bridge 接入。

## 本地运行

后端默认使用 `dev` profile，启动前需要提供 PostgreSQL 连接信息和平台标识：

```bash
export SPRING_PROFILES_ACTIVE=dev
export SPRING_DATASOURCE_URL='jdbc:postgresql://localhost:5432/nexum_craft'
export SPRING_DATASOURCE_USERNAME='nexum_craft'
export SPRING_DATASOURCE_PASSWORD='CHANGE_ME'
export NEXUM_PLATFORM_ID='company-demo'
mvn spring-boot:run
```

本地 Runtime 必须使用同一套 PostgreSQL 数据库，才能读取平台保存的 Nexum Session 绑定。配置
`NEXUM_DATABASE_URL` 后，推荐从仓库根目录执行 `./scripts/start-local-runtime.sh`；该入口会把
`SPRING_DATASOURCE_URL` 传给 Runtime 做启动前的主机、端口和数据库名校验。数据库不一致时 Runtime
不会监听端口，也不会创建替代 Session。

生产 profile 会把 `/actuator/loggers` 绑定到独立的管理地址，默认仅监听
`127.0.0.1:8081`；如需远程调试，必须通过受控运维代理暴露，并在完成诊断后恢复日志级别。
生产日志默认写入 `LOG_DIRECTORY`，由归档任务按 `LOGGING_TIME_ZONE` 生成固定结构的日归档包。

工作区版本、独立 blob 存储、启动恢复检查和 RPO 运维要求见
[`docs/operations/workspace-versioning-recovery.md`](../docs/operations/workspace-versioning-recovery.md)。

## 测试与构建

```bash
mvn test
mvn package
```

测试使用独立 H2 内存数据库和 `test` profile，不连接开发或生产数据库。生产 profile 要求通过部署环境注入数据库连接、连接池上限和平台标识。

生产启动还必须注入首个管理员密码：

```bash
export NEXUM_AUTH_ADMIN_PASSWORD='CHANGE_ME_TO_A_SECRET'
# 可选：覆盖默认的 admin 用户名
export NEXUM_AUTH_ADMIN_USERNAME='admin'
```

生产环境会在启动事务中幂等创建管理员、绑定 `platform-admin` 角色并补齐权限；未提供
`NEXUM_AUTH_ADMIN_PASSWORD`（或覆盖后的用户名为空）时会直接启动失败，不会静默运行成无法登录的实例。
修复密钥配置后重启即可，无需手工执行数据库修复脚本。生产环境不提供默认密码，密码必须由部署平台的
Secret 注入。

## Skill 文件存储

开发环境默认使用 Dinghai File Storage 的 `local` provider，Skill 包写入
`NEXUM_SKILL_STORAGE_ROOT`（默认 `./runtime/skill-files`），测试环境使用独立的临时目录。
上传内容必须是 ZIP，支持根目录直接包含 `SKILL.md`，或所有内容位于唯一顶层目录且该目录包含 `SKILL.md`；对象 Key 由服务端生成，不使用用户上传路径。
扁平包使用 ZIP 文件名（去掉 `.zip`）作为 Skill 名称，单目录包使用顶层目录名作为 Skill 名称；描述从 `SKILL.md` frontmatter 的 `description` 字段提取。
压缩包原始大小上限为 100 MB，解压后总大小上限为 500 MB，最多 2000 个条目；多顶层目录、混入顶层文件和不安全路径会被拒绝。

Skill 首次上传进入“待审核”。审核通过后才能启用或发布；同平台同名的已启用 Skill 拒绝覆盖，
未启用 Skill 可以覆盖，覆盖后的资源会回到待审核且保持停用/下架。删除前必须先停用并下架；
如果需要回滚，重新上传已知可用的 ZIP，或在审核通过前删除当前待审核资源，不直接操作存储目录。
