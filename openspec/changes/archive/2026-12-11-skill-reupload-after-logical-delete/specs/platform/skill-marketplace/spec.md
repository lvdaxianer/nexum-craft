## MODIFIED Requirements

### Requirement: Same-name upload follows enabled-state replacement rules

系统 SHALL 在同一平台内按去除首尾空格且不区分大小写的名称判定同一逻辑 Skill；上传同名合法包 SHALL 创建递增版本并重新进入待审核，不得覆盖或删除已有版本，也不得因旧版本已启用或已逻辑删除而拒绝上传。对于未逻辑删除资源，平台内规范化名称仍 SHALL 保持唯一。

#### Scenario: Enabled same-name resource rejects replacement

- **WHEN** 管理员上传与已启用 Skill 规范化名称相同的新包
- **THEN** 系统创建新的待审核版本，原当前版本、原文件和启用/发布状态保持不变

#### Scenario: Disabled same-name resource is replaced

- **WHEN** 管理员上传与未启用 Skill 规范化名称相同的新包且上传校验成功
- **THEN** 系统保留逻辑 Skill 身份，创建下一个版本并将新版本置为 `PENDING`、停用、下架，历史版本仍可读取

#### Scenario: Replacement failure preserves the old resource

- **WHEN** 同名新版本在文件写入或元数据提交阶段失败
- **THEN** 系统返回失败结果，所有旧文件和旧版本状态仍可读取，失败文件不得成为可见版本

#### Scenario: Deleted same-name resource can be uploaded again

- **WHEN** 管理员上传与已逻辑删除 Skill 规范化名称相同的新包，且新包校验成功
- **THEN** 系统创建新的未删除待审核逻辑 Skill，旧 Skill、旧版本、关联文件和场景模板引用保持可追踪，且两个资源的主键不同

#### Scenario: Active same-name resources remain unique

- **WHEN** 管理员上传与同平台未逻辑删除 Skill 规范化名称相同的新包
- **THEN** 系统继续按现有同名替换规则处理活动资源，不允许产生两个同时未删除的同名逻辑 Skill
