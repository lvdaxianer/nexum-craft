package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * Skill 全局引用的乐观锁请求。
 *
 * @param version 逻辑资源乐观锁版本
 * @author lvdaxianer@yeah.net
 */
public record SkillGlobalReferenceRequest(
        @PositiveOrZero long version) {
}
