package com.nexumcraft.platform.skill.domain;

/**
 * Skill 包及其业务元数据的写入值对象。
 *
 * @param name 展示名称
 * @param description 描述
 * @param tagsJson 标签 JSON
 * @param originalFilename 原始文件名
 * @param objectKey Dinghai 对象 Key
 * @param contentType 文件媒体类型
 * @param fileSize 文件字节数
 * @param sha256 文件摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillResourceDraft(
        String name,
        String description,
        String tagsJson,
        String originalFilename,
        String objectKey,
        String contentType,
        long fileSize,
        String sha256) {
    /**
     * 校验文件摘要元数据的基础边界。
     */
    public SkillResourceDraft {
        new SkillName(name);
        if (fileSize < 0 || isBlank(originalFilename) || isBlank(objectKey)
                || isBlank(contentType) || isBlank(sha256)) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
