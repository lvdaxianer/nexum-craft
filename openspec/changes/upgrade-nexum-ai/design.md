# Design

## Context

当前 `frontend` 和 `nexum-runtime` 都直接依赖同一个精确版本的 `nexum-ai`，前者通过 npm/Vite 使用 Chat Surface 与 client，后者通过 Bun 运行 server、application、integrations 和 persistence 子路径。两个项目各自维护 npm lockfile，runtime 同时要求 Bun `>=1.4.4`。

## Goals / Non-Goals

**Goals:**

- 让两个消费者的 manifest、lockfile 和运行时 README 对 `0.3.0-beta.0` 保持一致。
- 保持精确版本锁定，避免前端和 runtime 在预发布版本范围内漂移。
- 用现有导入路径和项目脚本验证升级没有引入可见的类型、构建或测试回归。

**Non-Goals:**

- 不重构 Nexum bridge、Chat Surface、会话协议或后端 API。
- 不调整 Bun、Vue、Vite、TypeScript 或其他无关依赖版本。
- 不新增业务行为规格；本变更仅同步依赖、锁定信息和文档。

## Decisions

1. **继续使用精确版本 `0.3.0-beta.0`。**
   - 选择理由：当前项目已采用精确版本，两个消费者需要验证并保持同一上游预发布构建。
   - 替代方案：使用 `^0.3.0-beta.0` 会允许后续预发布/补丁漂移，不符合当前锁定策略；直接跟踪 Git 分支则不可复现。

2. **分别更新两个 npm 项目的 manifest 与 lockfile。**
   - 选择理由：两个目录拥有独立依赖图和 lockfile，分别更新可审计地确认解析结果，同时保留各自的包管理入口。
   - 替代方案：只改 manifest 不更新 lockfile 会导致 CI 的 frozen/clean install 仍解析旧版本；只改一个消费者会造成运行时与前端版本不一致。

3. **采用包管理器生成锁文件，禁止手工填写 integrity。**
   - 选择理由：由 npm 根据 registry 元数据生成 tarball URL、integrity 和传递依赖，降低锁文件手工错误风险。
   - 替代方案：手工替换锁文件文本只适合无包管理器的紧急修复，无法可靠处理 0.3.0-beta.0 的传递依赖变化。

4. **将兼容性验证限定在实际消费者边界。**
   - 选择理由：升级不改变平台业务契约，前端构建/单测与 runtime 类型检查/测试足以覆盖当前使用的导入子路径。
   - 替代方案：运行完整后端回归会扩大耗时和噪声，但不会提高对本次 npm 依赖边界的证据质量；若消费者验证失败，再按失败范围补充检查。

## Risks / Trade-offs

- [上游 0.3.0-beta.0 调整导出或类型] → 先运行 focused version/lockfile 检查，再运行前端 build 与 runtime typecheck/test；失败时根据具体导入错误修复兼容代码或回滚版本。
- [上游传递依赖变化导致 lockfile 差异扩大] → 只接受 npm 生成的与 nexum-ai 依赖图相关的变化，并在 diff 审查中确认未升级无关顶层依赖。
- [文档版本与实际 lockfile 再次漂移] → 在 focused check 中同时读取两个 manifest、两个 lockfile 和 README 的版本值，要求全部为 `0.3.0-beta.0`。

## Migration Plan

1. 更新两个 manifest，并使用 npm 重新生成各自 lockfile。
2. 更新 runtime README 的安装版本描述。
3. 运行 focused checks 和两个消费者的 broader verification。
4. 若验证失败，恢复本任务分支中的依赖/lockfile/README 修改后重新评估；集成分支不受影响。

## Open Questions

无。
