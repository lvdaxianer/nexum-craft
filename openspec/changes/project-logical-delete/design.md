# Design

## Context

`projects` 当前通过数据库唯一约束保证同平台名称唯一，删除服务调用 JPA 物理删除；工作区、Token 统计和审计数据通过外键引用项目，因此关联数据存在时删除会失败。项目归档能力已经存在，本变更只改变删除边界和可见性，不改变归档/恢复的既有语义。

## Decisions

### 逻辑删除模型

在 `projects` 增加 `deleted`、`deleted_at`、`deleted_by`，以 `deleted=false` 作为所有正常项目访问的仓储边界。移除 `(platform_id, name)` 数据库唯一约束，由服务层在未删除项目范围内校验名称；已删除项目保留名称历史但不阻止复用。

### 删除事务与不可恢复

`ProjectManagementService.delete` 在事务中读取未删除项目，要求项目已归档，然后标记删除并保存审计字段。重复删除按未找到处理；恢复、详情、列表、进入和会话重试均只读取未删除项目，因此删除后不可恢复、不可进入，但不会删除任何关联行或磁盘文件。

### 前端交互

仅归档项目抽屉展示危险区。用户第一次点击只进入确认状态；确认按钮保持 loading 并阻止重复提交，只有服务端成功后才清理列表/详情缓存、关闭抽屉并发出 `deleted` 事件。失败时保留项目和确认上下文，展示可重试错误。

## Scope Boundaries

- 本变更不实现项目物理清理、回收站、删除后恢复、工作区磁盘删除或已有项目中途换绑 Prompt/Skill 模板。
- V27 必须先于后续 Prompt/模板能力的 V28 迁移。

## Verification

- Task 1 focused: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test`
- Task 2 focused/broader: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest,WorkspaceControllerTest test`
- Task 3 focused: `cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts src/modules/project/components/ProjectDrawer.spec.ts`
- Final: 后端全量测试、前端 typecheck/unit/build、`openspec validate project-logical-delete --strict`。
