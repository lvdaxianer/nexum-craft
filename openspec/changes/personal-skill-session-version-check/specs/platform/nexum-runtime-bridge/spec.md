# Spec Delta

## MODIFIED Requirements

### Requirement: Personal Session Skill synchronization is user-version guarded

系统 SHALL 为快速会话和项目工作区会话保存最近一次成功同步的个人 Skill 用户版本；进入或切换会话时 SHALL 读取当前用户版本并与会话版本比较。版本相同时 SHALL 不显示同步动作且不调用文件物化或 Runtime 变更接口；版本为空或不同时 SHALL 显示可操作的手动同步入口，只有用户明确触发后才使用同一版本快照执行个人来源对账。

#### Scenario: Matching user versions skip Runtime mutation
- **WHEN** 会话已保存的个人 Skill 版本等于当前用户版本
- **THEN** 页面不显示同步按钮，且进入/切换流程不调用文件物化、Runtime 变更或个人 Skill 同步接口

#### Scenario: Different user versions trigger replacement
- **WHEN** 会话版本为空或与当前用户版本不一致
- **THEN** 页面在不阻塞聊天恢复的情况下显示“立即同步”入口；用户点击前不调用 Runtime 变更或个人 Skill 同步接口

#### Scenario: Manual synchronization confirms the snapshot
- **WHEN** 用户点击同步且事务外 Runtime 对账成功、短写事务确认用户版本未变化
- **THEN** 页面收到 `skillVersion`、fingerprint 和名称快照，更新会话已同步状态并隐藏同步入口

#### Scenario: Manual synchronization remains retryable
- **WHEN** 用户点击同步但 Runtime 对账、文件物化或状态持久化失败
- **THEN** 页面保留已加载的聊天历史和会话上下文，显示稳定错误和重试入口，不记录或展示未确认的已同步版本
