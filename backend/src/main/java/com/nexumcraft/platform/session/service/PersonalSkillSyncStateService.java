package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import com.nexumcraft.platform.session.domain.PersonalSkillNamesConverter;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.skill.service.PersonalSkillVersionService;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在短读和短写事务内确认用户 Skill 版本并保存会话同步快照。 */
@Service
public class PersonalSkillSyncStateService {
    private static final PersonalSkillNamesConverter NAMES_CONVERTER =
            new PersonalSkillNamesConverter();
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final SessionBindingRepository bindingRepository;
    private final PersonalSkillVersionService versionService;

    @Autowired
    public PersonalSkillSyncStateService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            SessionBindingRepository bindingRepository,
            PersonalSkillVersionService versionService) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.bindingRepository = bindingRepository;
        this.versionService = versionService;
    }

    /** 读取快速会话同步所需的不可变快照；事务只覆盖这一段数据库读取。 */
    @Transactional(readOnly = true)
    public QuickSessionSnapshot loadQuickSession(AuthenticatedUser actor, UUID sessionId) {
        ConversationSession session = sessionRepository
                .findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId)
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
        if (session.isArchived()) {
            throw new ConversationSessionException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
        ConversationSessionWorkspace workspace = workspaceRepository
                .findByPlatformIdAndOwnerIdAndId(
                        actor.platformId(), actor.id(), session.getWorkspaceId())
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
        return new QuickSessionSnapshot(
                session.getWorkspaceId(), session.getRuntimeSessionId(),
                session.getPersonalSkillVersion(), session.getPersonalSkillFingerprint(),
                session.getPersonalSkillNames(), workspace.getPath());
    }

    /** 读取工作区绑定同步所需的不可变快照；事务只覆盖这一段数据库读取。 */
    @Transactional(readOnly = true)
    public WorkspaceSessionSnapshot loadWorkspaceSession(AuthenticatedUser actor, UUID workspaceId) {
        SessionBinding binding = bindingRepository
                .findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        return new WorkspaceSessionSnapshot(
                binding.getProjectId(), binding.getSessionId(), binding.getStatus(),
                binding.getPersonalSkillVersion(), binding.getPersonalSkillFingerprint(),
                binding.getPersonalSkillNames());
    }

    /** 以条件更新快速会话，复核用户版本并保存最新个人 Skill 快照。 */
    @Transactional
    public boolean saveQuickSession(
            AuthenticatedUser actor, UUID sessionId, long expectedSkillVersion,
            PersonalSkillRuntimeSynchronizer.SyncResult result) {
        if (versionService.currentVersion(actor.platformId(), actor.id()) != expectedSkillVersion) {
            return false;
        }
        return sessionRepository.updatePersonalSkillSnapshot(
                actor.platformId(), actor.id(), sessionId, expectedSkillVersion,
                result.fingerprint(), NAMES_CONVERTER.convertToDatabaseColumn(result.skillNames())) == 1;
    }

    /** 以条件更新工作区绑定，复核用户版本并保存最新个人 Skill 快照。 */
    @Transactional
    public boolean saveWorkspaceSession(
            AuthenticatedUser actor, UUID workspaceId, long expectedSkillVersion,
            PersonalSkillRuntimeSynchronizer.SyncResult result) {
        if (versionService.currentVersion(actor.platformId(), actor.id()) != expectedSkillVersion) {
            return false;
        }
        return bindingRepository.updatePersonalSkillSnapshot(
                actor.platformId(), workspaceId, expectedSkillVersion, result.fingerprint(),
                NAMES_CONVERTER.convertToDatabaseColumn(result.skillNames())) == 1;
    }

    public record QuickSessionSnapshot(
            UUID workspaceId, String runtimeSessionId, Long personalSkillVersion,
            String personalSkillFingerprint, List<String> personalSkillNames, String workspacePath) {
        public QuickSessionSnapshot {
            personalSkillNames = personalSkillNames == null ? List.of() : List.copyOf(personalSkillNames);
        }
    }

    public record WorkspaceSessionSnapshot(
            UUID projectId, String runtimeSessionId, SessionBindingStatus status,
            Long personalSkillVersion, String personalSkillFingerprint, List<String> personalSkillNames) {
        public WorkspaceSessionSnapshot {
            personalSkillNames = personalSkillNames == null ? List.of() : List.copyOf(personalSkillNames);
        }
    }
}
