package com.nexumcraft.platform.session.web;

import java.util.UUID;

/**
 * 项目工作区个人 Skill 同步结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record WorkspacePersonalSkillSyncResponse(
        UUID workspaceId, String fingerprint, boolean changed, long skillVersion) {
    public WorkspacePersonalSkillSyncResponse(UUID workspaceId, String fingerprint, boolean changed) {
        this(workspaceId, fingerprint, changed, 1L);
    }
}
