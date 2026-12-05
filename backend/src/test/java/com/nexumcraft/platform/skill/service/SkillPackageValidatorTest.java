package com.nexumcraft.platform.skill.service;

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
 * 验证 Skill ZIP 包必须安全且包含根目录 SKILL.md。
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
    void shouldRejectPackageWithoutRootSkillMarkdown() throws IOException {
        byte[] zip = zip("docs/SKILL.md", "content");

        assertThatThrownBy(() -> validator.validate(new ByteArrayInputStream(zip)))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(
                        ((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_RESOURCE));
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
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
