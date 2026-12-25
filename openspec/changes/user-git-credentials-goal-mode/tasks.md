# Tasks

## 1. Runtime Goal Mode

- [x] 1.1 在所有平台 Runtime Session 创建入口强制发送 `goalMode: true`，覆盖客户端的 `false`，并为 Gateway/Delivery Bridge 增加契约测试；验证命令：`cd backend && mvn -q -Dstyle.color=never -Dtest=HttpNexumSessionGatewayTest,DeliveryNexumBridgeServiceTest test`。
  - Task boundary：模块代理为 Runtime Session Gateway；允许修改 `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java`、`backend/src/main/java/com/nexumcraft/platform/delivery/service/DeliveryNexumBridgeService.java` 及其测试；不修改 Git 凭据和项目 Clone 模块；依赖现有 Runtime JSON 协议；交付证据为请求体断言和 focused test 输出。

## 2. Personal Git Credential Backend

- [x] 2.1 新增用户级 Git 凭据持久化、AES-GCM 密文服务、SSH/HTTPS 校验和地址前缀匹配；验证 Repository/Service 测试覆盖租户用户隔离、最长前缀、同级冲突、无明文响应和无主密钥拒绝。
- [x] 2.2 新增当前用户 Git 凭据 CRUD/启停 REST API、稳定错误码和 API 文档；验证 Controller 合约测试覆盖认证、越权、字段校验、脱敏响应和删除确认所需的后端状态。

## 3. Server-side Git Source Preparation

- [x] 3.1 将用户凭据解析接入项目多仓库初始化，由平台使用短生命周期 SSH/HTTPS 凭据执行安全 Clone；验证参数化进程、临时文件清理、严格 SSH 主机校验、凭据缺失/认证失败和秘密不进日志测试。
- [x] 3.2 持久化逐仓库准备状态并接入项目初始化幂等重试，确保只重试失败仓库且 Runtime 只收到非敏感准备结果；验证多仓库部分成功、重复请求、失败恢复和项目会话绑定测试。

## 4. Personal Git Credential Frontend

- [x] 4.1 在头像 Popover 增加“账号能力 → Git 凭据”入口与独立路由页面；验证普通登录用户可进入，平台设置仍保持管理员菜单边界。
- [x] 4.2 实现 SSH/HTTPS 凭据列表、表单、启停、删除确认、脱敏字段和错误/重试状态；验证前端 API、页面交互、加载禁用、失败保留输入、无障碍状态和中英文文案测试。

## 5. Integration Verification

- [ ] 5.1 更新受影响的 Runtime、项目初始化和 Git 凭据接口文档，执行 OpenSpec 严格校验、后端测试、前端单元测试、类型检查和生产构建；验证 `git ls-files` 不包含凭据或本地工具产物。

## Workflow follow-up

- 完成每个任务的 RED/GREEN、领域审查、计划一致性审计和提交后，按 `SOURCE_BRANCH=develop` 逐任务合并并执行 worktree closure gate。
- 所有任务完成后执行最终审计并归档 `user-git-credentials-goal-mode` OpenSpec change。
