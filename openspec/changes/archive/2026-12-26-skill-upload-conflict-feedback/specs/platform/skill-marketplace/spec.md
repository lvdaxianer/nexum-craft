# Spec Delta

## MODIFIED Requirements

### Requirement: Same-name upload follows enabled-state replacement rules

系统 SHALL 在同一平台内按去除首尾空格且不区分大小写的名称判定同一逻辑 Skill；公共 Skill 与个人 Skill 使用不同名称作用域。公共上传只与同平台未逻辑删除的公共资源匹配并创建递增版本，个人上传只与当前用户未逻辑删除的个人资源匹配并创建递增版本；同名公共 Skill SHALL 作为更高优先级来源，不得因当前用户存在同名个人 Skill 而拒绝公共上传。

#### Scenario: Public upload coexists with same-name personal Skill

- **WHEN** 当前用户已有名为 `code-review` 的个人 Skill，管理员上传同名公共 Skill ZIP
- **THEN** 系统创建独立的公共待审核资源，个人 Skill 保持不变，上传不返回状态冲突错误

#### Scenario: Public same-name upload replaces only the public resource

- **WHEN** 同平台已有名为 `code-review` 的公共 Skill，且当前用户也有同名个人 Skill，管理员再次上传公共 ZIP
- **THEN** 系统只为公共 Skill 创建下一个待审核版本，个人 Skill 及其版本不受影响

#### Scenario: Personal upload versions only the current user's personal resource

- **WHEN** 当前用户上传与自己已有个人 Skill 同名的新 ZIP
- **THEN** 系统为该个人资源创建下一个可用版本，不影响同名公共 Skill 或其他用户的个人 Skill

#### Scenario: Same-name resources remain isolated across users

- **WHEN** 两个用户分别上传同名个人 Skill
- **THEN** 两个个人资源可以共存，且每个用户的版本更新只作用于自己的资源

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

- **WHEN** 管理员上传与已逻辑删除 Skill 规范化名称相同的新包且上传校验成功
- **THEN** 系统创建新的未删除待审核逻辑 Skill，旧 Skill、旧版本、关联文件和场景模板引用保持可追踪，且两个资源主键不同

#### Scenario: Active same-name resources remain unique

- **WHEN** 管理员上传与同平台未逻辑删除 Skill 规范化名称相同的新包
- **THEN** 系统继续按对应作用域的同名替换规则处理活动资源，不允许公共资源或同一用户的个人资源产生两个同时未删除的同名逻辑 Skill
