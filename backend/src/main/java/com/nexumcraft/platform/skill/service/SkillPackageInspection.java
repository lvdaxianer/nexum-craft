package com.nexumcraft.platform.skill.service;

import java.util.List;

/**
 * Skill ZIP 包校验后的批量结构和元数据摘要。
 *
 * @param packages 独立 Skill 包列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
public record SkillPackageInspection(List<SkillPackage> packages) {
    /**
     * 创建不可变的批量 inspection。
     */
    public SkillPackageInspection {
        packages = List.copyOf(packages);
    }

    /**
     * 保留单 Skill 调用方的兼容构造方式。
     *
     * @param packageName Skill 名称
     * @param skillMarkdownEntry SKILL.md 条目
     * @param description 描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-19
     */
    public SkillPackageInspection(String packageName, String skillMarkdownEntry,
                                  String description) {
        this(List.of(new SkillPackage(packageName, description,
                List.of(new SkillPackageEntry(skillMarkdownEntry, false, new byte[0])),
                skillMarkdownEntry)));
    }

    /**
     * 返回单包名称。
     *
     * @return 单包名称
     */
    public String packageName() {
        return single().packageName();
    }

    /**
     * 返回单包 SKILL.md 条目。
     *
     * @return 单包 SKILL.md 条目
     */
    public String skillMarkdownEntry() {
        return single().skillMarkdownEntry();
    }

    /**
     * 返回单包描述。
     *
     * @return 单包描述
     */
    public String description() {
        return single().description();
    }

    private SkillPackage single() {
        if (packages.size() != 1) {
            throw new IllegalStateException("inspection contains multiple Skill packages");
        }
        return packages.getFirst();
    }
}
