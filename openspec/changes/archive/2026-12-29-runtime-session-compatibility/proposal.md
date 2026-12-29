# Proposal

## Why

工作区绑定的 Runtime Session 被清理后，旧版 `nexum-ai` 会把“会话不存在”编码为 `500 NEXUM_SESSION_UPDATE_FAILED`，而平台只识别新版的 `404 NEXUM_SESSION_NOT_FOUND`。因此页面只能显示 `Nexum Runtime 暂不可用`，既有的自动恢复逻辑无法执行。

同时，Runtime 的依赖声明为 `nexum-ai@1.3.5`，本地实际运行的 `node_modules` 却是 `1.3.4`，导致锁文件与运行时协议不一致。

## What Changes

- 扩展 Spring Runtime Session 缺失判定，兼容旧版 `500 NEXUM_SESSION_UPDATE_FAILED` 响应，同时保留新版 404 判定。
- 保持正常 Session 更新、模型同步失败和其它 Runtime 错误不触发会话重建。
- 补充旧版/新版缺失响应和正常更新的回归测试。
- 固化 Runtime 依赖安装校验，确保实际运行的 `nexum-ai` 版本与 `package-lock.json` 一致。
- 更新 Runtime 协议说明，记录跨版本缺失会话兼容规则。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 工作区绑定的 Runtime Session 缺失时，平台兼容新版与旧版错误编码并执行既有的替代 Session 恢复流程。

## Impact

- 受影响代码：`backend` 的 Runtime HTTP gateway、Session binding recovery 及其测试。
- 受影响依赖：`nexum-runtime` 的 `nexum-ai` 安装产物与锁文件校验。
- 受影响系统：Spring Boot 与独立 Bun Runtime 之间的 Session 更新协议；不改变浏览器 API 的错误码和 URL。
