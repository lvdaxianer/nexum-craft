package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 验证 Global Skill 物化目录和 ZIP 路径边界。
 *
 * @author lvdaxianer@yeah.net
 */
class GlobalSkillSourceProvisionerTest {
    @TempDir
    Path root;

    @Test
    void returnsWrappedPackageDirectoryAsRuntimeSourceRoot() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/review.zip")).thenReturn(download(zip("review/SKILL.md", "# review")));
        GlobalSkillSourceProvisioner provisioner = new GlobalSkillSourceProvisioner(storage, root);

        Path target = provisioner.provision("platform/a", UUID.fromString("00000000-0000-0000-0000-000000000001"),
                2L, "skills/review.zip");

        assertThat(target).isEqualTo(root.resolve("platform-a/00000000-0000-0000-0000-000000000001/v2/review"));
        assertThat(Files.readString(target.resolve("SKILL.md"))).isEqualTo("# review");
    }

    @Test
    void returnsMaterializedRootForFlatPackage() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/review.zip")).thenReturn(download(zip("SKILL.md", "# review")));
        GlobalSkillSourceProvisioner provisioner = new GlobalSkillSourceProvisioner(storage, root);

        Path target = provisioner.provision("platform-a", UUID.randomUUID(), 1L, "skills/review.zip");

        assertThat(target.resolve("SKILL.md")).exists();
    }

    @Test
    void rejectsPackageWithMultipleTopLevelSkillDirectories() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/ambiguous.zip")).thenReturn(download(zip(
                "first/SKILL.md", "# first", "second/SKILL.md", "# second")));
        GlobalSkillSourceProvisioner provisioner = new GlobalSkillSourceProvisioner(storage, root);
        UUID skillId = UUID.fromString("00000000-0000-0000-0000-000000000002");

        assertThatThrownBy(() -> provisioner.provision("platform-a", skillId, 1L,
                "skills/ambiguous.zip"))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.SKILL_PROVISION_FAILED);
        assertThat(root.resolve("platform-a/00000000-0000-0000-0000-000000000002/v1")).doesNotExist();
    }

    @Test
    void rejectsZipSlipWithoutWritingOutsideGlobalRoot() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/unsafe.zip")).thenReturn(download(zip("../../outside.txt", "unsafe")));
        GlobalSkillSourceProvisioner provisioner = new GlobalSkillSourceProvisioner(storage, root);

        assertThatThrownBy(() -> provisioner.provision("platform-a", UUID.randomUUID(), 1L, "skills/unsafe.zip"))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.SKILL_PROVISION_FAILED);
        assertThat(Files.exists(root.getParent().resolve("outside.txt"))).isFalse();
    }

    private SkillFileDownload download(byte[] bytes) {
        return new SkillFileDownload(new ByteArrayInputStream(bytes), bytes.length,
                "application/zip", () -> { });
    }

    private byte[] zip(String... entries) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (int index = 0; index < entries.length; index += 2) {
                zip.putNextEntry(new ZipEntry(entries[index]));
                zip.write(entries[index + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
}
