package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** 验证项目 Skill 快照的安全解压与失败边界。 */
class WorkspaceSkillProvisionerTest {
    @Test
    void shouldProvisionSkillPackageInsideWorkspace() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/arch-design-v3.zip"))
                .thenReturn(download(zip("SKILL.md", "# 架构设计\n")));
        WorkspaceSkillProvisioner provisioner = new WorkspaceSkillProvisioner(storage);
        Path workspace = Files.createTempDirectory("workspace-skill-");

        provisioner.provision(workspace, List.of(new WorkspaceSkillProvisioner.SkillPackageRef(
                "arch-design", "skills/arch-design-v3.zip")));

        assertThat(Files.readString(workspace.resolve(".nexum/skills/arch-design/SKILL.md")))
                .isEqualTo("# 架构设计\n");
    }

    @Test
    void shouldRejectZipPathTraversalWithoutWritingOutsideWorkspace() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/unsafe.zip"))
                .thenReturn(download(zip("../evil.sh", "touch hacked\n")));
        WorkspaceSkillProvisioner provisioner = new WorkspaceSkillProvisioner(storage);
        Path workspace = Files.createTempDirectory("workspace-skill-");

        assertThatThrownBy(() -> provisioner.provision(workspace,
                List.of(new WorkspaceSkillProvisioner.SkillPackageRef("arch-design", "skills/unsafe.zip"))))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.SKILL_PROVISION_FAILED);
        assertThat(Files.exists(workspace.getParent().resolve("evil.sh"))).isFalse();
    }

    private static SkillFileDownload download(byte[] content) {
        return new SkillFileDownload(new ByteArrayInputStream(content), content.length,
                "application/zip", () -> { });
    }

    private static byte[] zip(String name, String content) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
