# Spec Delta

## MODIFIED Requirements

### Requirement: Credentials support SSH and HTTPS authentication

系统 SHALL 支持 SSH 私钥认证和 HTTPS 用户名/Token 认证；不同认证类型 SHALL 只接受其对应的必填字段并进行服务端格式校验，前端 SHALL 在保存前提供字段级校验反馈。

#### Scenario: Create an HTTPS token credential
- **WHEN** 用户提交 HTTPS 地址前缀、用户名和 Token
- **THEN** 系统保存可用于该地址范围的 HTTPS 凭据，Token 不出现在响应中

#### Scenario: Create an SSH private-key credential
- **WHEN** 用户提交 SSH 地址前缀、账号和包含 `PRIVATE KEY-----` 的私钥
- **THEN** 系统保存 SSH 凭据，私钥不出现在响应中

#### Scenario: Reject an incomplete credential
- **WHEN** 用户提交缺少私钥、Token、账号或地址前缀的凭据
- **THEN** 前端阻止保存并显示对应字段错误，服务端返回稳定字段级校验错误且不创建部分记录

#### Scenario: Keep an existing secret during edit
- **WHEN** 用户编辑已配置密钥的凭据且不重新输入主密钥
- **THEN** 系统保留已有密文并允许保存其它非敏感字段变更
