# Design: Prompt 广场与场景模板

## Domain Boundaries

`prompt` 负责 Prompt 资源、不可变版本和审核/发布状态；`template` 负责把一个已发布 Prompt 与多个已发布 Skill 组合为场景模板；`project` 只在创建事务内读取这些资源并写入 `project_template_snapshots`。创建完成后，项目会话只依赖快照，不支持中途换绑。

## Versioning and Immutability

Prompt 每次编辑生成新版本并回到 `PENDING/OFFLINE`；模板保存创建时的 Prompt 正文、Prompt 版本和 Skill 版本/对象键。项目快照再次复制这些值，源 Prompt、模板或 Skill 后续下架、删除、审核和发布都不影响已有项目。

## Security and Reliability

- 所有查询按 `platform_id` 和 `deleted=false` 过滤。
- 创建模板和项目快照只接受已审核、已启用、已公开的资源。
- 通过实体锁、唯一规范化名称和乐观锁避免并发状态覆盖。
- Skill ZIP 解压前后都校验规范化路径，禁止写出工作区 `.nexum/skills` 边界。
- 会话提示词固定内置规则优先级，项目 Prompt 与用户补充只能追加。

## Migration Order

V27 项目逻辑删除必须先于 V28；V28 只新增 Prompt/模板表、项目快照字段和关联表，不回写或重排已存在迁移。
