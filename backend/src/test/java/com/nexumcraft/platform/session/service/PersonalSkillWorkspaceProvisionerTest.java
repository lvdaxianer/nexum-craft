package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** 验证个人 Skill 物化目录隔离、版本路径和旧残留清理。 */
class PersonalSkillWorkspaceProvisionerTest {
    @Test
    void shouldMaterializePersonalSkillInIsolatedVersionedDirectory() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/personal.zip")).thenReturn(download(zip("SKILL.md", "content")));
        PersonalSkillWorkspaceProvisioner provisioner = new PersonalSkillWorkspaceProvisioner(storage);
        Path workspace = Files.createTempDirectory("personal-skill-workspace");
        Path template = workspace.resolve(".nexum/skills/template");
        Files.createDirectories(template);
        Files.writeString(template.resolve("keep.txt"), "template");
        UUID skillId = UUID.randomUUID();

        List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> result =
                provisioner.provision(workspace, List.of(new PersonalSkillWorkspaceProvisioner.PersonalSkillRef(
                        skillId, "Personal Review", 2L, "skills/personal.zip")));

        Path skillDirectory = workspace.resolve(".nexum/skills/personal")
                .resolve(skillId.toString()).resolve("v2");
        assertThat(result).singleElement().extracting(
                PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill::name)
                .isEqualTo("Personal Review");
        assertThat(skillDirectory.resolve("SKILL.md")).hasContent("content");
        assertThat(template.resolve("keep.txt")).hasContent("template");
    }

    @Test
    void shouldRemoveStalePersonalDirectoriesWithoutTouchingTemplateDirectories() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        PersonalSkillWorkspaceProvisioner provisioner = new PersonalSkillWorkspaceProvisioner(storage);
        Path workspace = Files.createTempDirectory("personal-skill-cleanup");
        Path personalRoot = workspace.resolve(".nexum/skills/personal");
        Path stale = personalRoot.resolve("stale").resolve("v1");
        Path template = workspace.resolve(".nexum/skills/template");
        Files.createDirectories(stale);
        Files.writeString(stale.resolve("old.txt"), "old");
        Files.createDirectories(template);
        Files.writeString(template.resolve("keep.txt"), "keep");

        provisioner.cleanupStale(workspace, List.of());

        assertThat(stale).doesNotExist();
        assertThat(template.resolve("keep.txt")).hasContent("keep");
    }

    @Test
    void rejectsZipEntriesThatEscapePersonalSkillDirectory() throws Exception {
        SkillFileStorage storage = mock(SkillFileStorage.class);
        when(storage.open("skills/traversal.zip"))
                .thenReturn(download(zip("../escape.txt", "blocked")));
        PersonalSkillWorkspaceProvisioner provisioner = new PersonalSkillWorkspaceProvisioner(storage);

        assertThatThrownBy(() -> provisioner.provision(
                Files.createTempDirectory("personal-skill-traversal"),
                List.of(new PersonalSkillWorkspaceProvisioner.PersonalSkillRef(
                        UUID.randomUUID(), "unsafe", 1L, "skills/traversal.zip"))))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.SKILL_PROVISION_FAILED);
    }

    private SkillFileDownload download(byte[] content) {
        return new SkillFileDownload(new ByteArrayInputStream(content), content.length,
                "application/zip", () -> { });
    }

    private byte[] zip(String name, String content) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
