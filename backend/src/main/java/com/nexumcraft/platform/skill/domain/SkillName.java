package com.nexumcraft.platform.skill.domain;

import java.util.Locale;

/**
 * Skill 展示名称及其同名判定值。
 *
 * @param value 去除首尾空格后的展示名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillName(String value) {
    /**
     * 校验并规范化展示名称。
     *
     * @param value 原始名称
     */
    public SkillName {
        if (value == null || value.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        value = value.trim();
    }

    /**
     * 返回不区分大小写的同名判定值。
     *
     * @return 规范化名称
     */
    public String normalized() {
        return value.toLowerCase(Locale.ROOT);
    }
}
