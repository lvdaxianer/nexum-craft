package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.PositiveOrZero;

/**
 * 切换当前 Skill 版本的并发校验请求。
 *
 * @param version 逻辑资源乐观锁版本
 */
public record SkillCurrentVersionRequest(
        @PositiveOrZero long version) {
}
