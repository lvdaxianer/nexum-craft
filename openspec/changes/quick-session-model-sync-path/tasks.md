# Tasks

- [x] 1.1 **任务边界与派发计划**：范围限定为 `DefaultConversationSessionRuntimeProvisioner` 的快速会话模型同步路径校验及对应后端单元测试；不修改 Runtime API、数据库、Fork/清理/Skill 文件边界或前端；采用主 Agent 直接执行，避免共享 provisioner 与测试文件发生重叠编辑。
- [x] 1.2 **RED：增加旧路径回归测试**：将模型同步测试设置为当前平台根目录之外的历史工作区路径，先运行 `mvn -q -Dtest=DefaultConversationSessionRuntimeProvisionerTest test`，确认测试因现有路径校验失败而 RED。
- [x] 1.3 **GREEN：解除模型同步误校验**：仅移除 `syncCurrentModels` 对历史工作区路径的文件边界校验，保留其他实际文件操作的校验；重新运行聚焦测试并确认通过。
- [x] 1.4 **broader verification**：执行后端全量测试、OpenSpec 严格校验、变更与实现一致性审计、代码评审和项目敏感信息检查；修复发现的问题后再标记任务完成。
