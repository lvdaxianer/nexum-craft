# Proposal

## Why

Skill 上传失败时，后端只返回“Skill 资源无效”，用户无法知道是哪个 Skill、哪个元数据字段触发了校验。实际个人 Skill 包中的 `backend-reliability-guidelines` 描述长度超过 500 字符，排查成本过高。

## What Changes

- 对 Skill 元数据超限返回具体的中文提示，至少包含 Skill 名称、字段和允许长度。
- 通过统一错误响应的 `message` 字段把安全、可操作的提示展示给前端。
- 将本地 `skills-workflow-pack.zip` 中 `backend-reliability-guidelines` 的描述压缩到 500 字符以内，并保留原 ZIP 备份。

## Impact

- Backend: Skill 上传元数据校验和 Skill 领域错误响应。
- User artifact: `/Users/lvdaxianer/Downloads/skills-workflow-pack.zip`。
- API: 错误码保持 `SKILL_INVALID_RESOURCE`，仅改善错误 message，不改变成功响应结构。
