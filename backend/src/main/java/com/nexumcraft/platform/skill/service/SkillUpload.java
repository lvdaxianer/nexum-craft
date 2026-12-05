package com.nexumcraft.platform.skill.service;

import java.io.InputStream;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Skill 上传命令，内容通过供应器支持重复打开以完成校验和存储。
 *
 * @param name Skill 名称
 * @param description 描述
 * @param tagsJson 标签 JSON
 * @param originalFilename 原始文件名
 * @param contentType 内容类型
 * @param contentLength 内容长度
 * @param contentSupplier 内容流供应器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillUpload(
        String name,
        String description,
        String tagsJson,
        String originalFilename,
        String contentType,
        long contentLength,
        Supplier<InputStream> contentSupplier) {
    /**
     * 校验上传命令的基础字段。
     */
    public SkillUpload {
        contentSupplier = Objects.requireNonNull(contentSupplier, "contentSupplier");
        if (contentLength < 0 || originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("invalid skill upload");
        }
    }

    /**
     * 打开一次上传内容流。
     *
     * @return 内容流
     */
    public InputStream openContent() {
        return Objects.requireNonNull(contentSupplier.get(), "contentSupplier returned null");
    }
}
