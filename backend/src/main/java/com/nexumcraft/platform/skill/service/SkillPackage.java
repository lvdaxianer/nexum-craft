package com.nexumcraft.platform.skill.service;

import java.util.List;

/**
 * 一个独立 Skill 的 ZIP 条目集合。
 *
 * @param packageName Skill 名称
 * @param description SKILL.md 描述
 * @param entries 相对包根的条目
 * @param skillMarkdownEntry 原始 ZIP 中的 SKILL.md 条目路径
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
public record SkillPackage(String packageName, String description,
                           List<SkillPackageEntry> entries,
                           String skillMarkdownEntry) {
    /**
     * 创建不可变条目集合。
     */
    public SkillPackage {
        entries = List.copyOf(entries);
    }

    /**
     * 创建扁平或已重定位的 Skill 包。
     *
     * @param packageName Skill 名称
     * @param description Skill 描述
     * @param entries ZIP 条目
     */
    public SkillPackage(String packageName, String description,
                        List<SkillPackageEntry> entries) {
        this(packageName, description, entries, "SKILL.md");
    }
}
