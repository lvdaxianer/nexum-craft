# Tasks

## 1. 组织和同步状态查询边界

- [x] 1.1 为部门分页增加直属子部门 `parentId in` 批量查询，先写失败测试，再按当前页在内存组装 children；`OrganizationQueryServiceTest`、`OrganizationQueryEndpointTest` 通过
- [x] 1.2 为同步状态增加 pending/failed 计数和最近 DONE 聚合查询，先写失败测试，再移除 scope 全量列表读取；`WorkspaceSyncStatusServiceTest`、`WorkspaceControllerTest` 通过
- [x] 1.3 将用户部门筛选的后代范围改为按 frontier 批量查询，禁止为分页接口加载平台全部部门；`OrganizationQueryServiceTest`、`OrganizationQueryEndpointTest` 通过

## 2. Coding 文件内容惰性加载

- [x] 2.1 为单文件读取接口和元数据文件树补充失败的后端测试，再实现安全复用的单文件读取逻辑；`CodingWorkspaceControllerTest` 通过
- [x] 2.2 更新 Coding 前端 API/store，在选中文件时惰性加载并缓存正文，补充前端测试；Coding 模块单元测试和类型检查通过

## 3. 文档、审计和回归

- [x] 3.1 更新 REST API 文档、OpenSpec 能力说明和查询边界清单；`QueryBoundaryInventoryTest` 通过
- [x] 3.2 完成 TDD、代码规范、后端可靠性、REST 文档、计划一致性审计，并运行后端全量测试、前端类型检查与构建；后端 685 tests、0 failures、0 errors，前端 678 tests、类型检查和构建通过，OpenSpec 严格校验通过
