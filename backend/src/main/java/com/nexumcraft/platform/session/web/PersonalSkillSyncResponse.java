package com.nexumcraft.platform.session.web;

import java.util.UUID;

/** 个人 Skill 同步结果。 */
public record PersonalSkillSyncResponse(UUID sessionId, String fingerprint, boolean changed) {
}
