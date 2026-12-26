## ADDED Requirements

### Requirement: Personal Skill changes advance a user-scoped version

系统 SHALL 为每个 `(platform, user)` 维护一个单调递增的个人 Skill 版本；个人 Skill 集合首次建立时版本为 `1`。成功添加、移除或更新当前用户个人库中的 Skill SHALL 在同一业务事务内将该用户版本递增一次；无实际变化的重复操作或被忽略的上传项 SHALL NOT 递增版本。

#### Scenario: Personal upload advances the owner version
- **WHEN** 用户成功创建个人 Skill 或上传已有个人 Skill 的新版本
- **THEN** 当前平台用户的个人 Skill 版本递增，其他用户版本不变

#### Scenario: Add and remove advance the version once
- **WHEN** 用户成功加入一个公共 Skill 或移除一个已有公共 Skill 绑定
- **THEN** 当前用户版本各递增一次，重复加入或移除不存在绑定不得产生额外递增

#### Scenario: Public current-version change invalidates affected users
- **WHEN** 管理员切换一个已被用户加入的公共 Skill 的当前版本
- **THEN** 每个受影响用户的个人 Skill 版本递增，未加入该 Skill 的用户版本不变

### Requirement: Personal Skill version changes are committed atomically

系统 SHALL 只在个人 Skill 业务变更成功提交时提交版本递增；校验失败、对象存储失败或数据库回滚 SHALL NOT 留下孤立的版本递增。

#### Scenario: Failed upload does not advance the version
- **WHEN** 个人 Skill 上传校验、存储或持久化失败
- **THEN** 个人库和用户版本均保持原状态
