package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.repository.ConversationTagRepository;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import com.nexumcraft.platform.session.web.ConversationSessionResponse;
import com.nexumcraft.platform.session.web.ConversationSessionBatchRequest;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository.SessionTagLink;
import com.nexumcraft.platform.session.domain.ConversationTag;
import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.mockito.InOrder;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.transaction.annotation.Transactional;

class ConversationSessionServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final ConversationSessionRepository sessionRepository = mock(ConversationSessionRepository.class);
    private final ConversationSessionWorkspaceRepository workspaceRepository =
            mock(ConversationSessionWorkspaceRepository.class);
    private final ConversationTagRepository tagRepository = mock(ConversationTagRepository.class);
    private final ConversationSessionTagRepository sessionTagRepository =
            mock(ConversationSessionTagRepository.class);
    private final ConversationSessionRuntimeProvisioner runtimeProvisioner =
            mock(ConversationSessionRuntimeProvisioner.class);
    private final ConversationSessionService service = new ConversationSessionService(
            sessionRepository, workspaceRepository, tagRepository, sessionTagRepository, runtimeProvisioner);

    @Test
    void assemblesSessionCardTagsWithFixedBatchReads() {
        UUID firstId = TestIds.id(101L);
        UUID secondId = TestIds.id(102L);
        UUID tagId = TestIds.id(103L);
        ConversationSession first = mock(ConversationSession.class);
        ConversationSession second = mock(ConversationSession.class);
        ConversationTag tag = mock(ConversationTag.class);
        SessionTagLink link = mock(SessionTagLink.class);
        when(first.getId()).thenReturn(firstId);
        when(first.getPlatformId()).thenReturn(actor.platformId());
        when(first.getOwnerId()).thenReturn(actor.id());
        when(second.getId()).thenReturn(secondId);
        when(second.getPlatformId()).thenReturn(actor.platformId());
        when(second.getOwnerId()).thenReturn(actor.id());
        when(link.getSessionId()).thenReturn(firstId);
        when(link.getTagId()).thenReturn(tagId);
        when(tag.getId()).thenReturn(tagId);
        when(tag.getName()).thenReturn("产品");
        when(tag.getColor()).thenReturn("#7c3aed");
        when(sessionRepository.findPageByUpdatedAt(
                eq(actor.platformId()), eq(actor.id()), eq("ACTIVE"), eq(""), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(first, second)));
        when(sessionTagRepository.findTagLinksBySessionIdIn(List.of(firstId, secondId)))
                .thenReturn(List.of(link));
        when(tagRepository.findByPlatformIdAndOwnerIdAndIdIn(
                actor.platformId(), actor.id(), Set.of(tagId))).thenReturn(List.of(tag));

        var page = service.list(actor, null, null, ConversationSessionStatus.ACTIVE,
                0, 20, "updatedAt", "desc");

        assertThat(page.items()).hasSize(2);
        assertThat(page.items().get(0).tags()).extracting("name").containsExactly("产品");
        assertThat(page.items().get(1).tags()).isEmpty();
        verify(sessionTagRepository).findTagLinksBySessionIdIn(List.of(firstId, secondId));
        verify(sessionTagRepository, never()).findTagIdsBySessionId(any());
        verify(tagRepository).findByPlatformIdAndOwnerIdAndIdIn(
                actor.platformId(), actor.id(), Set.of(tagId));
    }

    @Test
    void emptySessionPageDoesNotReadTags() {
        when(sessionRepository.findPageByUpdatedAt(
                eq(actor.platformId()), eq(actor.id()), eq("ACTIVE"), eq(""), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of()));

        var page = service.list(actor, null, null, ConversationSessionStatus.ACTIVE,
                0, 20, "updatedAt", "desc");

        assertThat(page.items()).isEmpty();
        verifyNoInteractions(sessionTagRepository, tagRepository);
    }

    @Test
    void platformAdminUsesPlatformScopedBatchTags() {
        AuthenticatedUser admin = new AuthenticatedUser(
                TestIds.id(8L), actor.platformId(), "admin", Set.of("platform-admin"), Set.of());
        UUID sessionId = TestIds.id(104L);
        UUID tagId = TestIds.id(105L);
        ConversationSession session = mock(ConversationSession.class);
        SessionTagLink link = mock(SessionTagLink.class);
        ConversationTag tag = mock(ConversationTag.class);
        when(session.getId()).thenReturn(sessionId);
        when(link.getSessionId()).thenReturn(sessionId);
        when(link.getTagId()).thenReturn(tagId);
        when(tag.getId()).thenReturn(tagId);
        when(tag.getName()).thenReturn("平台标签");
        when(tag.getColor()).thenReturn("#18a058");
        when(sessionRepository.findPageByPlatformUpdatedAt(
                eq(actor.platformId()), eq("ACTIVE"), eq(""), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(session)));
        when(sessionTagRepository.findTagLinksBySessionIdIn(List.of(sessionId)))
                .thenReturn(List.of(link));
        when(tagRepository.findByPlatformIdAndIdIn(actor.platformId(), Set.of(tagId)))
                .thenReturn(List.of(tag));

        var page = service.list(admin, null, null, ConversationSessionStatus.ACTIVE,
                0, 20, "updatedAt", "desc");

        assertThat(page.items().get(0).tags()).extracting("name").containsExactly("平台标签");
        verify(tagRepository).findByPlatformIdAndIdIn(actor.platformId(), Set.of(tagId));
        verify(tagRepository, never()).findByPlatformIdAndOwnerIdAndIdIn(any(), any(), any());
    }

    @Test
    void repeatedCreateWithSameKeyReturnsTheOriginalSession() {
        UUID sessionId = TestIds.id(11L);
        ConversationSession existing = mock(ConversationSession.class);
        when(existing.getId()).thenReturn(sessionId);
        when(existing.getOwnerId()).thenReturn(actor.id());
        when(existing.getPlatformId()).thenReturn(actor.platformId());
        when(existing.getIdempotencyKey()).thenReturn("create-1");
        when(existing.getRequestFingerprint()).thenReturn(
                "ed038e25d15d566c342f973d635cbc7f3a93412f7a9cb105aca37295bf7e1aa0");
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
                actor.platformId(), actor.id(), "CREATE", "create-1")).thenReturn(Optional.of(existing));
        when(sessionTagRepository.findTagIdsBySessionId(sessionId)).thenReturn(Set.of());

        ConversationSessionResponse response = service.create(
                actor, new ConversationSessionCreateRequest(null, null, null), "create-1");

        assertThat(response.id()).isEqualTo(sessionId);
        verify(runtimeProvisioner, never()).provision(any(), any(), any());
        verify(workspaceRepository, never()).saveAndFlush(any());
    }

    @Test
    void keepsRuntimeProvisioningOutsideTheCreateTransaction() throws NoSuchMethodException {
        assertThat(ConversationSessionService.class
                .getDeclaredMethod("create", AuthenticatedUser.class,
                        ConversationSessionCreateRequest.class, String.class)
                .isAnnotationPresent(Transactional.class))
                .as("Runtime provisioning must not hold the create transaction open")
                .isFalse();
    }

    @Test
    void persistsWorkspaceBeforeRuntimeProvisioningAndSessionMetadataAfterIt() {
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
                actor.platformId(), actor.id(), "CREATE", "create-ordered")).thenReturn(Optional.empty());
        when(workspaceRepository.saveAndFlush(any(ConversationSessionWorkspace.class)))
                .thenReturn(workspace);
        when(runtimeProvisioner.provision(any(), eq(workspace), any()))
                .thenReturn(new ConversationSessionRuntimeProvisioner.ProvisionedSession("runtime-ordered"));
        when(sessionRepository.saveAndFlush(any(ConversationSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(sessionTagRepository.findTagIdsBySessionId(any())).thenReturn(Set.of());

        service.create(actor, new ConversationSessionCreateRequest(null, null, null), "create-ordered");

        InOrder order = inOrder(workspaceRepository, runtimeProvisioner, sessionRepository);
        order.verify(workspaceRepository).saveAndFlush(any(ConversationSessionWorkspace.class));
        order.verify(runtimeProvisioner).provision(any(), eq(workspace), any());
        order.verify(workspaceRepository).saveAndFlush(workspace);
        order.verify(sessionRepository).saveAndFlush(any(ConversationSession.class));
    }

    @Test
    void createCompensatesWorkspaceWhenRuntimeProvisioningFails() {
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        UUID workspaceId = TestIds.id(12L);
        when(workspace.getId()).thenReturn(workspaceId);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
                actor.platformId(), actor.id(), "CREATE", "create-2")).thenReturn(Optional.empty());
        when(workspaceRepository.saveAndFlush(any())).thenReturn(workspace);
        when(runtimeProvisioner.provision(any(), eq(workspace), any()))
                .thenThrow(new ConversationSessionException(
                        com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE));

        assertThatThrownBy(() -> service.create(
                actor, new ConversationSessionCreateRequest(null, null, null), "create-2"))
                .isInstanceOf(ConversationSessionException.class);

        verify(runtimeProvisioner).cleanup(actor, workspace, null);
        verify(workspaceRepository).delete(workspace);
        verify(sessionRepository, never()).saveAndFlush(any(ConversationSession.class));
    }

    @Test
    void rejectsSessionThatBelongsToAnotherUser() {
        UUID sessionId = TestIds.id(13L);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(actor, sessionId))
                .isInstanceOf(ConversationSessionException.class);
    }

    @Test
    void rejectsPermanentDeletionOfActiveSession() {
        UUID sessionId = TestIds.id(19L);
        ConversationSession session = mock(ConversationSession.class);
        when(session.isArchived()).thenReturn(false);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.delete(actor, sessionId))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.CONFLICT);

        verify(runtimeProvisioner, never()).cleanup(any(), any(), any());
        verify(sessionRepository, never()).delete(any(ConversationSession.class));
    }

    @Test
    void batchArchivesOnlyActiveSessionsInScopeAndReportsMissingItems() {
        UUID archivedId = TestIds.id(190L);
        UUID missingId = TestIds.id(191L);
        ConversationSession active = mock(ConversationSession.class);
        when(active.getId()).thenReturn(archivedId);
        when(active.getStatus()).thenReturn(ConversationSessionStatus.ACTIVE);
        when(sessionRepository.findBatchForUpdate(
                actor.platformId(), actor.id(), false, List.of(archivedId, missingId)))
                .thenReturn(List.of(active));

        var result = service.batchArchive(actor,
                new ConversationSessionBatchRequest(List.of(archivedId, missingId)));

        assertThat(result.successIds()).containsExactly(archivedId);
        assertThat(result.failed()).singleElement()
                .extracting("id", "errorCode")
                .containsExactly(missingId, ApiErrorCode.NOT_FOUND.code());
        verify(active).archive();
        verify(sessionRepository).saveAll(List.of(active));
    }

    @Test
    void rejectsEmptyAndOverLimitBatchRequestsBeforeReadingRepositories() {
        assertThatThrownBy(() -> service.batchArchive(actor,
                new ConversationSessionBatchRequest(List.of())))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.VALIDATION_ERROR);

        List<UUID> overLimit = java.util.stream.IntStream.range(0, 51)
                .mapToObj(index -> TestIds.id(200L + index)).toList();
        assertThatThrownBy(() -> service.batchArchive(actor,
                new ConversationSessionBatchRequest(overLimit)))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.VALIDATION_ERROR);

        verifyNoInteractions(sessionRepository);
    }

    @Test
    void batchDeletesSuccessfulRuntimeCleanupAndKeepsFailedMetadata() {
        UUID successId = TestIds.id(192L);
        UUID failedId = TestIds.id(193L);
        UUID successWorkspaceId = TestIds.id(194L);
        UUID failedWorkspaceId = TestIds.id(195L);
        ConversationSession success = mock(ConversationSession.class);
        ConversationSession failed = mock(ConversationSession.class);
        ConversationSessionWorkspace successWorkspace = mock(ConversationSessionWorkspace.class);
        ConversationSessionWorkspace failedWorkspace = mock(ConversationSessionWorkspace.class);
        when(success.getId()).thenReturn(successId);
        when(success.isArchived()).thenReturn(true);
        when(success.getWorkspaceId()).thenReturn(successWorkspaceId);
        when(success.getRuntimeSessionId()).thenReturn("runtime-success");
        when(failed.getId()).thenReturn(failedId);
        when(failed.isArchived()).thenReturn(true);
        when(failed.getWorkspaceId()).thenReturn(failedWorkspaceId);
        when(failed.getRuntimeSessionId()).thenReturn("runtime-failed");
        when(successWorkspace.getId()).thenReturn(successWorkspaceId);
        when(failedWorkspace.getId()).thenReturn(failedWorkspaceId);
        when(sessionRepository.findBatchByScope(
                actor.platformId(), actor.id(), false, List.of(successId, failedId)))
                .thenReturn(List.of(success, failed));
        when(workspaceRepository.findByPlatformIdAndIdIn(
                actor.platformId(), List.of(successWorkspaceId, failedWorkspaceId)))
                .thenReturn(List.of(successWorkspace, failedWorkspace));
        doThrow(new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(runtimeProvisioner).cleanup(actor, failedWorkspace, "runtime-failed");

        var result = service.batchDelete(actor,
                new ConversationSessionBatchRequest(List.of(successId, failedId)));

        assertThat(result.successIds()).containsExactly(successId);
        assertThat(result.failed()).singleElement()
                .extracting("id", "errorCode")
                .containsExactly(failedId, ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE.code());
        verify(runtimeProvisioner).cleanup(actor, successWorkspace, "runtime-success");
        verify(runtimeProvisioner).cleanup(actor, failedWorkspace, "runtime-failed");
        verify(sessionTagRepository).deleteBySessionIdIn(List.of(successId));
        verify(sessionRepository).deleteAllInBatch(List.of(success));
        verify(workspaceRepository).deleteAllInBatch(List.of(successWorkspace));
    }

    @Test
    void permanentlyDeletesArchivedSessionAfterRuntimeCleanup() {
        UUID sessionId = TestIds.id(20L);
        UUID workspaceId = TestIds.id(21L);
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.isArchived()).thenReturn(true);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getRuntimeSessionId()).thenReturn("runtime-archived");
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), workspaceId)).thenReturn(Optional.of(workspace));

        service.delete(actor, sessionId);

        verify(runtimeProvisioner).cleanup(actor, workspace, "runtime-archived");
        verify(sessionTagRepository).deleteBySessionId(sessionId);
        verify(sessionRepository).delete(session);
        verify(workspaceRepository).delete(workspace);
    }

    @Test
    void preservesArchivedMetadataWhenCleanupFails() {
        UUID sessionId = TestIds.id(22L);
        UUID workspaceId = TestIds.id(23L);
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.isArchived()).thenReturn(true);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getRuntimeSessionId()).thenReturn("runtime-failed");
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), workspaceId)).thenReturn(Optional.of(workspace));
        doThrow(new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(runtimeProvisioner).cleanup(actor, workspace, "runtime-failed");

        assertThatThrownBy(() -> service.delete(actor, sessionId))
                .isInstanceOf(ConversationSessionException.class);

        verify(sessionTagRepository, never()).deleteBySessionId(sessionId);
        verify(sessionRepository, never()).delete(any(ConversationSession.class));
        verify(workspaceRepository, never()).delete(workspace);
    }

    @Test
    void repeatedDeleteReturnsNotFoundWithoutCleanup() {
        UUID sessionId = TestIds.id(24L);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(actor, sessionId))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.NOT_FOUND);

        verifyNoInteractions(runtimeProvisioner, workspaceRepository, sessionTagRepository);
    }

    @Test
    void forksRuntimeWorkspaceAndCopiesSourceTags() {
        UUID sourceId = TestIds.id(14L);
        UUID targetWorkspaceId = TestIds.id(15L);
        UUID targetId = TestIds.id(16L);
        ConversationSession source = mock(ConversationSession.class);
        ConversationSessionWorkspace sourceWorkspace = mock(ConversationSessionWorkspace.class);
        ConversationSessionWorkspace targetWorkspace = mock(ConversationSessionWorkspace.class);
        ConversationSession saved = mock(ConversationSession.class);
        when(source.getWorkspaceId()).thenReturn(TestIds.id(17L));
        when(source.getRuntimeSessionId()).thenReturn("runtime-source");
        when(source.isArchived()).thenReturn(false);
        when(sourceWorkspace.getName()).thenReturn("源会话");
        when(sourceWorkspace.getType()).thenReturn(com.nexumcraft.platform.project.domain.ProjectType.BLANK);
        when(sourceWorkspace.getBranch()).thenReturn("main");
        when(sourceWorkspace.getTags()).thenReturn(List.of());
        when(targetWorkspace.getId()).thenReturn(targetWorkspaceId);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sourceId))
                .thenReturn(Optional.of(source));
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
                actor.platformId(), actor.id(), "FORK", "fork-1")).thenReturn(Optional.empty());
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), TestIds.id(17L))).thenReturn(Optional.of(sourceWorkspace));
        when(workspaceRepository.saveAndFlush(any(ConversationSessionWorkspace.class)))
                .thenReturn(targetWorkspace);
        when(runtimeProvisioner.fork(actor, sourceWorkspace, targetWorkspace, "runtime-source"))
                .thenReturn(new ConversationSessionRuntimeProvisioner.ProvisionedSession("runtime-target"));
        when(sessionRepository.saveAndFlush(any(ConversationSession.class))).thenReturn(saved);
        when(saved.getId()).thenReturn(targetId);
        when(saved.getPlatformId()).thenReturn(actor.platformId());
        when(saved.getOwnerId()).thenReturn(actor.id());
        when(saved.getWorkspaceId()).thenReturn(targetWorkspaceId);
        when(saved.getStatus()).thenReturn(ConversationSessionStatus.ACTIVE);
        when(saved.getTitle()).thenReturn("新会话");
        when(saved.getTitleSource()).thenReturn(null);
        when(sessionTagRepository.findTagIdsBySessionId(sourceId)).thenReturn(Set.of(TestIds.id(18L)));
        when(sessionTagRepository.findTagIdsBySessionId(targetId)).thenReturn(Set.of(TestIds.id(18L)));
        when(tagRepository.findByPlatformIdAndOwnerIdAndIdIn(
                actor.platformId(), actor.id(), Set.of(TestIds.id(18L)))).thenReturn(List.of());

        ConversationSessionResponse response = service.fork(actor, sourceId, "fork-1");

        assertThat(response.id()).isEqualTo(targetId);
        verify(runtimeProvisioner).fork(actor, sourceWorkspace, targetWorkspace, "runtime-source");
        verify(sessionTagRepository).copyBySessionId(sourceId, targetId);
        verify(sessionTagRepository, never()).add(any(), any());
    }

    @Test
    void synchronizesTheSessionBoundModelIdsAndDoesNotRebindThem() {
        UUID sessionId = TestIds.id(25L);
        UUID workspaceId = TestIds.id(26L);
        UUID textModelId = TestIds.id(27L);
        UUID multimodalModelId = TestIds.id(28L);
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getTextModelId()).thenReturn(textModelId);
        when(session.getMultimodalModelId()).thenReturn(multimodalModelId);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), workspaceId)).thenReturn(Optional.of(workspace));
        when(runtimeProvisioner.syncCurrentModels(actor, workspace, textModelId, multimodalModelId))
                .thenReturn(new ConversationSessionRuntimeProvisioner.ModelSelection(
                        textModelId, multimodalModelId));

        service.syncRuntimeModels(actor, sessionId);

        verify(runtimeProvisioner).syncCurrentModels(actor, workspace, textModelId, multimodalModelId);
        verify(session, never()).bindModels(any(), any());
        verify(sessionRepository, never()).saveAndFlush(session);
    }
}
