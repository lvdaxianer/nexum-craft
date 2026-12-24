## 1. Error guidance and local package repair

- [x] 1.1 先写失败测试，验证元数据超限异常包含具体用户提示且 HTTP 响应 message 可见；再实现异常和统一错误响应改造
- [x] 1.2 将本地 ZIP 的超长 description 压缩到 500 字符以内，运行 Skill 定向测试、后端回归、OpenSpec 校验和代码审查

## Workflow follow-up

- 通过 OpenSpec verify change 检查实现与规范一致后归档变更。
