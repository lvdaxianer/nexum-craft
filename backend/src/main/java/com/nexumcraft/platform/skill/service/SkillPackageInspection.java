package com.nexumcraft.platform.skill.service;

/**
 * Skill ZIP 包校验后的结构和元数据摘要。
 *
 * @param packageName 从 ZIP 文件名或唯一顶层目录生成的名称
 * @param skillMarkdownEntry 包内 SKILL.md 的条目路径
 * @param description 从 SKILL.md frontmatter 提取的描述
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillPackageInspection(
        String packageName,
        String skillMarkdownEntry,
        String description) {
}
