package com.nexumcraft.platform.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshotSkill;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotSkillRepository;
import com.nexumcraft.platform.session.service.NexumSessionGateway;
import com.nexumcraft.platform.session.service.NexumSessionRequest;
import com.nexumcraft.platform.session.service.NexumSessionResult;
import com.nexumcraft.platform.session.service.NexumSkillGateway;
import com.nexumcraft.platform.workspace.service.WorkspaceSkillProvisioner;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class ProjectTemplateSessionProvisionerTest {
    @Test
    void passesEveryPreparedSkillToNewSessionAsPrivateSources() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        UUID projectId = TestIds.id(1L);
        UUID snapshotId = TestIds.id(2L);
        ProjectTemplateSnapshot snapshot = mock(ProjectTemplateSnapshot.class);
        ProjectTemplateSnapshotSkill first = new ProjectTemplateSnapshotSkill(
                snapshotId, TestIds.id(3L), 1L, "system-design", "skills/system-design.zip", 0);
        ProjectTemplateSnapshotSkill second = new ProjectTemplateSnapshotSkill(
                snapshotId, TestIds.id(4L), 1L, "commit", "skills/commit.zip", 1);
        WorkspaceSkillProvisioner.ProvisionedSkill firstDir = new WorkspaceSkillProvisioner.ProvisionedSkill(
                "system-design", Path.of("/runtime/skills/system-design"));
        WorkspaceSkillProvisioner.ProvisionedSkill secondDir = new WorkspaceSkillProvisioner.ProvisionedSkill(
                "commit", Path.of("/runtime/skills/commit"));
        when(snapshots.findByProjectId(projectId)).thenReturn(Optional.of(snapshot));
        when(snapshot.getId()).thenReturn(snapshotId);
        when(snapshot.getPromptContent()).thenReturn("模板 Prompt");
        when(snapshotSkills.findBySnapshotIdOrderBySortOrderAscIdAsc(snapshotId))
                .thenReturn(List.of(first, second));
        when(files.provision(Path.of("/runtime/workspace"), List.of(
                new WorkspaceSkillProvisioner.SkillPackageRef("system-design", "skills/system-design.zip"),
                new WorkspaceSkillProvisioner.SkillPackageRef("commit", "skills/commit.zip"))))
                .thenReturn(List.of(firstDir, secondDir));
        when(sessions.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("session-1", 0L));

        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);
        ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
                provisioner.prepare(projectId, Path.of("/runtime/workspace"));
        NexumSessionResult result = provisioner.ensureSession(
                request("模板 Prompt"), Optional.empty(), capabilities);

        assertThat(capabilities.projectPrompt()).isEqualTo("模板 Prompt");
        assertThat(result.sessionId()).isEqualTo("session-1");
        verify(sessions).getOrCreate(org.mockito.ArgumentMatchers.argThat(request ->
                request.sessionSkills().stream().map(NexumSkillGateway.SessionSkillSource::name).toList()
                        .equals(List.of("system-design", "commit"))));
        verifyNoRuntimeSkillCalls(skills);
    }

    @Test
    void existingSessionGetsPromptUpdatedBeforePrivateSkillsAreAdded() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        when(snapshots.findByProjectId(TestIds.id(1L))).thenReturn(Optional.empty());
        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);

        NexumSessionResult result = provisioner.ensureSession(
                request(null), Optional.of(new NexumSessionResult("session-old", 42L)),
                provisioner.prepare(TestIds.id(1L), Path.of("/runtime/workspace")));

        assertThat(result.sessionId()).isEqualTo("session-old");
        assertThat(result.lastEventSequence()).isEqualTo(42L);
        verify(sessions).updatePrompt("session-old", request(null));
        verify(skills, never()).addToSession(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(sessions, org.mockito.Mockito.never()).getOrCreate(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void retryReusesExistingSessionAndReconcilesItsSkill() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        WorkspaceSkillProvisioner.ProvisionedSkill prepared = new WorkspaceSkillProvisioner.ProvisionedSkill(
                "system-design", Path.of("/runtime/skills/system-design"));
        when(snapshots.findByProjectId(TestIds.id(1L))).thenReturn(Optional.empty());
        when(files.provision(Path.of("/runtime/workspace"), List.of())).thenReturn(List.of(prepared));
        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);

        NexumSessionResult existing = new NexumSessionResult("session-old", 42L);
        NexumSessionResult result = provisioner.ensureSession(
                request("模板 Prompt"), Optional.of(existing),
                provisioner.prepare(TestIds.id(1L), Path.of("/runtime/workspace")));

        assertThat(result).isEqualTo(existing);
        verify(sessions).updatePrompt("session-old", request("模板 Prompt"));
        verify(skills).addToSession("session-old", List.of(
                new NexumSkillGateway.SessionSkillSource("system-design", prepared.directory())));
        verify(sessions, never()).getOrCreate(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void createsSessionWithoutCallingRuntimeSkillGatewayWhenTemplateHasNoSkills() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        when(snapshots.findByProjectId(TestIds.id(1L))).thenReturn(Optional.empty());
        when(files.provision(Path.of("/runtime/workspace"), List.of())).thenReturn(List.of());
        when(sessions.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("session-1", 0L));
        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);

        ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
                provisioner.prepare(TestIds.id(1L), Path.of("/runtime/workspace"));
        provisioner.ensureSession(request("模板 Prompt"), Optional.empty(), capabilities);

        verify(sessions).getOrCreate(org.mockito.ArgumentMatchers.any());
        verifyNoRuntimeSkillCalls(skills);
    }

    @Test
    void stopsAfterSessionCreationWhenPrivateSkillAdditionFails() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        WorkspaceSkillProvisioner.ProvisionedSkill skill = new WorkspaceSkillProvisioner.ProvisionedSkill(
                "system-design", Path.of("/runtime/skills/system-design"));
        when(snapshots.findByProjectId(TestIds.id(1L))).thenReturn(Optional.empty());
        when(files.provision(Path.of("/runtime/workspace"), List.of())).thenReturn(List.of(skill));
        doThrow(new ProjectException(
                com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(skills).addToSession(org.mockito.ArgumentMatchers.eq("session-old"),
                        org.mockito.ArgumentMatchers.any());
        NexumSessionResult existing = new NexumSessionResult("session-old", 42L);
        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);

        assertThatThrownBy(() -> provisioner.ensureSession(
                request("模板 Prompt"), Optional.of(existing),
                provisioner.prepare(TestIds.id(1L), Path.of("/runtime/workspace"))))
                .isInstanceOf(ProjectException.class);
        verify(sessions).updatePrompt("session-old", request("模板 Prompt"));
        verify(skills).addToSession("session-old", List.of(
                new NexumSkillGateway.SessionSkillSource("system-design", skill.directory())));
        verify(sessions, never()).getOrCreate(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void passesPrivateSkillsWhenCreatingSession() {
        ProjectTemplateSnapshotRepository snapshots = mock(ProjectTemplateSnapshotRepository.class);
        ProjectTemplateSnapshotSkillRepository snapshotSkills = mock(ProjectTemplateSnapshotSkillRepository.class);
        WorkspaceSkillProvisioner files = mock(WorkspaceSkillProvisioner.class);
        NexumSessionGateway sessions = mock(NexumSessionGateway.class);
        NexumSkillGateway skills = mock(NexumSkillGateway.class);
        WorkspaceSkillProvisioner.ProvisionedSkill prepared = new WorkspaceSkillProvisioner.ProvisionedSkill(
                "system-design", Path.of("/runtime/skills/system-design"));
        when(snapshots.findByProjectId(TestIds.id(1L))).thenReturn(Optional.empty());
        when(files.provision(Path.of("/runtime/workspace"), List.of())).thenReturn(List.of(prepared));
        when(sessions.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("session-1", 0L));
        ProjectTemplateSessionProvisioner provisioner = new ProjectTemplateSessionProvisioner(
                snapshots, snapshotSkills, files, sessions, skills);

        assertThatCode(() -> provisioner.ensureSession(
                request("模板 Prompt"), Optional.empty(),
                provisioner.prepare(TestIds.id(1L), Path.of("/runtime/workspace"))))
                .doesNotThrowAnyException();
        verify(sessions).getOrCreate(org.mockito.ArgumentMatchers.any());
        verifyNoRuntimeSkillCalls(skills);
    }

    private void verifyNoRuntimeSkillCalls(NexumSkillGateway skills) {
        verify(skills, never()).registerGlobal(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        verify(skills, never()).unregisterGlobal(org.mockito.ArgumentMatchers.any());
        verify(skills, never()).addToSession(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    private NexumSessionRequest request(String prompt) {
        return new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L),
                com.nexumcraft.platform.project.domain.ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/runtime/workspace"),
                "工作区", com.nexumcraft.platform.project.domain.ProjectType.FOLDER, prompt, null);
    }
}
