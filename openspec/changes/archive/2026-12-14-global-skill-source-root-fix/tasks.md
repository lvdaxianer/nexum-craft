# Tasks

## 1. Runtime source root correction

- [x] 1.1 Add failing tests proving flat and single-top-level Skill ZIPs return a directory that directly contains `SKILL.md` while preserving the original package layout.
- [x] 1.2 Implement post-extraction source-root resolution in `GlobalSkillSourceProvisioner` and keep invalid layouts mapped to `SKILL_PROVISION_FAILED`.
- [x] 1.3 Run focused and full backend verification, restart the local backend, and validate both a wrapped and flat Skill through the live Runtime HTTP API.
- [x] 1.4 Perform code review, diff/secret/hygiene audit, commit the fix, merge it into `develop`, and archive this OpenSpec change.
