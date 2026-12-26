package com.nexumcraft.platform.session.web;

import java.util.UUID;

/** 个人 Skill 同步结果。 */
public record PersonalSkillSyncResponse(
        UUID sessionId, String fingerprint, boolean changed, long skillVersion) {
    public PersonalSkillSyncResponse(UUID sessionId, String fingerprint, boolean changed) {
        this(sessionId, fingerprint, changed, 1L);
    }
}
