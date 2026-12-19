package com.nexumcraft.platform.skill.service;

/**
 * Skill ZIP 中的一个安全条目。
 *
 * @param path 相对包根的路径
 * @param directory 是否为目录
 * @param content 文件字节，目录为空数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
public record SkillPackageEntry(String path, boolean directory, byte[] content) {
    /**
     * 防止调用方修改已扫描的内容。
     */
    public SkillPackageEntry {
        content = content.clone();
    }

    /**
     * 返回条目字节副本。
     *
     * @return 条目字节副本
     */
    @Override
    public byte[] content() {
        return content.clone();
    }
}
