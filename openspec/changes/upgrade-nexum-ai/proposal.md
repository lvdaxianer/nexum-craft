# Proposal

## Why

上游 `nexum-ai` 已发布 `0.3.0-beta.0`，而系统的前端和运行时仍锁定在 `0.2.0-beta.0`。及时同步依赖版本可以让两个消费者获得同一套上游实现，并避免 README 与实际运行时版本不一致。

## What Changes

- 将 `frontend` 和 `nexum-runtime` 的 `nexum-ai` 直接依赖更新为 `0.3.0-beta.0`。
- 重新生成两个项目的 npm lockfile，确保解析版本、下载地址和完整性校验值一致。
- 同步 `nexum-runtime/README.md` 中的安装版本说明。
- 通过前端构建/单测和 runtime 类型检查/测试验证升级后的兼容性。

本次变更不新增或修改业务能力需求，不调整 Nexum bridge 的公开接口契约。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

无。此变更属于依赖与文档同步，`.openspec.yaml` 使用 `skip_specs: true`，不伪造行为规格。

## Impact

- 依赖清单：`frontend/package.json`、`nexum-runtime/package.json`。
- 依赖锁定：`frontend/package-lock.json`、`nexum-runtime/package-lock.json`。
- 文档：`nexum-runtime/README.md`。
- 验证范围：前端 Vue/TypeScript 构建与单元测试，Bun runtime 类型检查与测试。
