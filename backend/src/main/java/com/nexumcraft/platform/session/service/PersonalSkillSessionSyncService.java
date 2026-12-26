package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.web.PersonalSkillSyncResponse;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 将当前用户个人 Skill 集合同步到一个快速会话。 */
@Service
public class PersonalSkillSessionSyncService {
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final PlatformProperties platformProperties;
    private final PersonalSkillRuntimeSynchronizer synchronizer;

    public PersonalSkillSessionSyncService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.platformProperties = platformProperties;
        this.synchronizer = synchronizer;
    }

    /** 比较全局指纹，只有发生变化时才物化并替换 Runtime 来源。 */
    @Transactional
    public PersonalSkillSyncResponse sync(AuthenticatedUser actor, UUID sessionId) {
        ConversationSession session = sessionRepository
                .findByPlatformIdAndOwnerIdAndIdForUpdate(actor.platformId(), actor.id(), sessionId)
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
        if (session.isArchived()) {
            throw new ConversationSessionException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
        ConversationSessionWorkspace workspace = workspaceRepository
                .findByPlatformIdAndOwnerIdAndId(
                        actor.platformId(), actor.id(), session.getWorkspaceId())
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
        Path workspacePath = validateWorkspacePath(workspace, session.getWorkspaceId());
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, session.getRuntimeSessionId(), session.getPersonalSkillFingerprint(),
                        session.getPersonalSkillNames(), workspacePath));
        if (result.changed()) recordSnapshot(session, result);
        return new PersonalSkillSyncResponse(sessionId, result.fingerprint(), result.changed());
    }

    private void recordSnapshot(
            ConversationSession session, PersonalSkillRuntimeSynchronizer.SyncResult result) {
        session.recordPersonalSkillFingerprint(result.fingerprint());
        session.recordPersonalSkillNames(result.skillNames());
        sessionRepository.saveAndFlush(session);
    }

    private Path validateWorkspacePath(ConversationSessionWorkspace workspace, UUID workspaceId) {
        try {
            Path expected = new WorkspacePathBoundary(platformProperties.getRootDirectory())
                    .sessionDirectory(workspaceId.toString());
            Path actual = Path.of(workspace.getPath()).toAbsolutePath().normalize();
            if (!actual.equals(expected) || Files.isSymbolicLink(actual)) throw pathFailure();
            return actual;
        } catch (RuntimeException exception) {
            if (exception instanceof ConversationSessionException) throw exception;
            throw pathFailure();
        }
    }

    private ConversationSessionException pathFailure() {
        return new ConversationSessionException(
                ApiErrorCode.PATH_OUT_OF_BOUND);
    }
}
