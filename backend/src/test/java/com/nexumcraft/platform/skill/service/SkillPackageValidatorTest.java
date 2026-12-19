package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/**
 * 验证 Skill ZIP 包布局、元数据和安全边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
class SkillPackageValidatorTest {
    private final SkillPackageValidator validator = new SkillPackageValidator(1024, 8, 2048);

    /**
     * 缺少根目录 SKILL.md 的压缩包必须被拒绝。
     */
    @Test
    void shouldRejectPackageWithoutSkillMarkdown() throws IOException {
        byte[] zip = zip("docs/readme.md", "content");

        assertThatThrownBy(() -> validator.validate(new ByteArrayInputStream(zip)))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(
                        ((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_RESOURCE));
    }

    /**
     * 扁平包应使用 ZIP 文件名作为 Skill 名称并提取描述。
     */
    @Test
    void shouldInspectFlatPackageUsingZipFilename() throws IOException {
        byte[] zip = zipEntries(
                entry("SKILL.md", "---\ndescription: 检查代码质量\n---\n# Skill"),
                entry("scripts/check.sh", "echo ok"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "code-review.zip");

        assertThat(inspection.packageName()).isEqualTo("code-review");
        assertThat(inspection.skillMarkdownEntry()).isEqualTo("SKILL.md");
        assertThat(inspection.description()).isEqualTo("检查代码质量");
    }

    /**
     * 扁平包中的根目录普通文件应被忽略。
     */
    @Test
    void shouldIgnoreRootFilesWhenInspectingFlatPackage() throws IOException {
        byte[] zip = zipEntries(
                entry("SKILL.md", "content"),
                entry("MANIFEST.md", "not assigned"),
                entry("scripts/check.sh", "echo ok"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "code-review.zip");

        assertThat(inspection.packages().getFirst().entries())
                .extracting(SkillPackageEntry::path)
                .containsExactly("SKILL.md", "scripts/check.sh");
    }

    /**
     * 单顶层目录包应使用目录名作为 Skill 名称。
     */
    @Test
    void shouldInspectSingleDirectoryPackageUsingDirectoryName() throws IOException {
        byte[] zip = zipEntries(
                entry("code-review/SKILL.md", "---\ndescription: 目录包\n---\n# Skill"),
                entry("code-review/scripts/check.sh", "echo ok"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "download.zip");

        assertThat(inspection.packageName()).isEqualTo("code-review");
        assertThat(inspection.skillMarkdownEntry()).isEqualTo("code-review/SKILL.md");
        assertThat(inspection.description()).isEqualTo("目录包");
    }

    /**
     * 没有根目录 SKILL.md 时不能存在多个顶层目录。
     */
    @Test
    void shouldRejectMultipleTopLevelDirectoriesWithoutRootSkillMarkdown() throws IOException {
        byte[] zip = zipEntries(
                entry("first/SKILL.md", "content"),
                entry("second/readme.md", "content"));

        assertThatThrownBy(() -> validator.inspect(
                new ByteArrayInputStream(zip), "multiple.zip"))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_RESOURCE));
    }

    /**
     * 多顶层目录包应拆分为多个独立 Skill inspection。
     */
    @Test
    void shouldInspectMultipleSkillDirectories() throws IOException {
        byte[] zip = zipEntries(
                entry("A/SKILL.md", "---\ndescription: A desc\n---"),
                entry("A/scripts/a.sh", "echo A"),
                entry("B/SKILL.md", "---\ndescription: B desc\n---"),
                entry("B/scripts/b.sh", "echo B"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "zz.zip");

        assertThat(inspection.packages()).extracting(SkillPackage::packageName)
                .containsExactly("A", "B");
        assertThat(inspection.packages().getFirst().entries())
                .extracting(SkillPackageEntry::path)
                .containsExactly("SKILL.md", "scripts/a.sh");
        assertThat(inspection.packages()).extracting(SkillPackage::description)
                .containsExactly("A desc", "B desc");
    }

    /**
     * 多 Skill 包中的顶层普通文件应被忽略，只处理顶层 Skill 文件夹。
     */
    @Test
    void shouldIgnoreRootFilesWhenInspectingMultipleSkillDirectories() throws IOException {
        byte[] zip = zipEntries(
                entry("A/SKILL.md", "content"),
                entry("B/SKILL.md", "content"),
                entry("MANIFEST.md", "not assigned"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "zz.zip");

        assertThat(inspection.packages()).extracting(SkillPackage::packageName)
                .containsExactly("A", "B");
        assertThat(inspection.packages()).allSatisfy(skill -> assertThat(skill.entries())
                .extracting(SkillPackageEntry::path)
                .containsExactly("SKILL.md"));
    }

    /**
     * 多 Skill 包中缺失 SKILL.md 的目录必须整体拒绝。
     */
    @Test
    void shouldRejectMultipleSkillDirectoriesWhenOneIsMissingSkillMarkdown() throws IOException {
        byte[] zip = zipEntries(
                entry("A/SKILL.md", "content"),
                entry("B/readme.md", "missing entry"));

        assertThatThrownBy(() -> validator.inspect(
                new ByteArrayInputStream(zip), "zz.zip"))
                .isInstanceOf(SkillDomainException.class);
    }

    /**
     * 单目录包中的顶层普通文件应被忽略。
     */
    @Test
    void shouldIgnoreRootFilesWhenInspectingSingleDirectoryPackage() throws IOException {
        byte[] zip = zipEntries(
                entry("README.md", "content"),
                entry("code-review/SKILL.md", "content"));

        SkillPackageInspection inspection = validator.inspect(
                new ByteArrayInputStream(zip), "mixed.zip");

        assertThat(inspection.packageName()).isEqualTo("code-review");
        assertThat(inspection.packages().getFirst().entries())
                .extracting(SkillPackageEntry::path)
                .containsExactly("SKILL.md");
    }

    /**
     * 同一个包不能同时声明扁平和单目录两个 SKILL.md。
     */
    @Test
    void shouldRejectPackageWithMultipleSkillMarkdownFiles() throws IOException {
        byte[] zip = zipEntries(
                entry("SKILL.md", "---\ndescription: root\n---"),
                entry("nested/SKILL.md", "---\ndescription: nested\n---"));

        assertThatThrownBy(() -> validator.inspect(
                new ByteArrayInputStream(zip), "ambiguous.zip"))
                .isInstanceOf(SkillDomainException.class);
    }

    /**
     * 包含路径穿越条目的压缩包必须被拒绝。
     */
    @Test
    void shouldRejectUnsafeZipPath() throws IOException {
        byte[] zip = zip("../SKILL.md", "content");

        assertThatThrownBy(() -> validator.validate(new ByteArrayInputStream(zip)))
                .isInstanceOf(SkillDomainException.class);
    }

    /**
     * 超出压缩包原始字节上限的上传必须被拒绝。
     */
    @Test
    void shouldRejectArchiveExceedingCompressedLimit() throws IOException {
        SkillPackageValidator boundedValidator = new SkillPackageValidator(64, 8, 2048);
        byte[] zip = zip("SKILL.md", "content");

        assertThatThrownBy(() -> boundedValidator.validate(new ByteArrayInputStream(zip)))
                .isInstanceOf(SkillDomainException.class);
    }

    /**
     * 超出解压后字节上限的上传必须被拒绝。
     */
    @Test
    void shouldRejectArchiveExceedingExpandedLimit() throws IOException {
        SkillPackageValidator boundedValidator = new SkillPackageValidator(1024, 8, 4);
        byte[] zip = zip("SKILL.md", "12345");

        assertThatThrownBy(() -> boundedValidator.validate(new ByteArrayInputStream(zip)))
                .isInstanceOf(SkillDomainException.class);
    }

    private byte[] zip(String name, String content) throws IOException {
        return zipEntries(entry(name, content));
    }

    private byte[] zipEntries(ZipEntryContent... entries) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (ZipEntryContent item : entries) {
                zip.putNextEntry(new ZipEntry(item.name()));
                zip.write(item.content().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }

    private ZipEntryContent entry(String name, String content) {
        return new ZipEntryContent(name, content);
    }

    private record ZipEntryContent(String name, String content) { }
}
