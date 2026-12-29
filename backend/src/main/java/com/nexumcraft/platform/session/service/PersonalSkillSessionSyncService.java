package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.web.PersonalSkillSyncResponse;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import com.nexumcraft.platform.skill.service.PersonalSkillVersionService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/** 将当前用户个人 Skill 集合同步到一个快速会话。 */
@Service
public class PersonalSkillSessionSyncService {
    private static final String LEGACY_PENDING_PATH_PREFIX = "_pending/";
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final PlatformProperties platformProperties;
    private final PersonalSkillRuntimeSynchronizer synchronizer;
    private final PersonalSkillLibraryService libraryService;
    private final PersonalSkillVersionService versionService;
    private final PersonalSkillSyncStateService stateService;

    public PersonalSkillSessionSyncService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer) {
        this(sessionRepository, workspaceRepository, platformProperties, synchronizer, null, null, null);
    }

    public PersonalSkillSessionSyncService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer,
            PersonalSkillLibraryService libraryService,
            PersonalSkillVersionService versionService) {
        this(sessionRepository, workspaceRepository, platformProperties, synchronizer,
                libraryService, versionService, null);
    }

    @Autowired
    public PersonalSkillSessionSyncService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer,
            PersonalSkillLibraryService libraryService,
            PersonalSkillVersionService versionService,
            PersonalSkillSyncStateService stateService) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.platformProperties = platformProperties;
        this.synchronizer = synchronizer;
        this.libraryService = libraryService;
        this.versionService = versionService;
        this.stateService = stateService;
    }

    /** 比较用户 Skill 版本；Runtime 和文件操作不在数据库事务或锁内执行。 */
    public PersonalSkillSyncResponse sync(AuthenticatedUser actor, UUID sessionId) {
        if (versionService != null && stateService != null) {
            PersonalSkillSyncStateService.QuickSessionSnapshot snapshot =
                    stateService.loadQuickSession(actor, sessionId);
            return syncVersioned(actor, sessionId, snapshot);
        }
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
        Path workspacePath = validateWorkspacePath(workspace, session.getWorkspaceId());
        if (versionService == null) return legacySync(actor, sessionId, session, workspacePath);

        long currentVersion = versionService.currentVersion(actor.platformId(), actor.id());
        if (Objects.equals(session.getPersonalSkillVersion(), currentVersion)) {
            return new PersonalSkillSyncResponse(
                    sessionId, session.getPersonalSkillFingerprint(), false, currentVersion);
        }
        List<SkillResource> resources = libraryService.list(actor.platformId(), actor.id());
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, session.getRuntimeSessionId(), session.getPersonalSkillFingerprint(),
                        session.getPersonalSkillNames(), workspacePath, currentVersion), resources);
        if (!stateService.saveQuickSession(actor, sessionId, currentVersion, result)) {
            throw new ConversationSessionException(ApiErrorCode.CONFLICT);
        }
        return new PersonalSkillSyncResponse(sessionId, result.fingerprint(), result.changed(), currentVersion);
    }

    /** 使用短读事务产生的快照执行版本判断和事务外 Runtime 同步。 */
    private PersonalSkillSyncResponse syncVersioned(
            AuthenticatedUser actor, UUID sessionId,
            PersonalSkillSyncStateService.QuickSessionSnapshot snapshot) {
        Path workspacePath = validateWorkspacePath(
                snapshot.workspacePath(), snapshot.workspaceId());
        long currentVersion = versionService.currentVersion(actor.platformId(), actor.id());
        if (Objects.equals(snapshot.personalSkillVersion(), currentVersion)) {
            return new PersonalSkillSyncResponse(
                    sessionId, snapshot.personalSkillFingerprint(), false, currentVersion);
        }
        List<SkillResource> resources = libraryService.list(actor.platformId(), actor.id());
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, snapshot.runtimeSessionId(), snapshot.personalSkillFingerprint(),
                        snapshot.personalSkillNames(), workspacePath, currentVersion), resources);
        if (!stateService.saveQuickSession(actor, sessionId, currentVersion, result)) {
            throw new ConversationSessionException(ApiErrorCode.CONFLICT);
        }
        return new PersonalSkillSyncResponse(sessionId, result.fingerprint(), result.changed(), currentVersion);
    }

    /** 保持旧测试构造器和未启用版本迁移时的指纹兼容路径。 */
    private PersonalSkillSyncResponse legacySync(
            AuthenticatedUser actor, UUID sessionId, ConversationSession session, Path workspacePath) {
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, session.getRuntimeSessionId(), session.getPersonalSkillFingerprint(),
                        session.getPersonalSkillNames(), workspacePath));
        if (result.changed()) recordSnapshot(session, result, 1L);
        return new PersonalSkillSyncResponse(sessionId, result.fingerprint(), result.changed(), 1L);
    }

    private void recordSnapshot(
            ConversationSession session, PersonalSkillRuntimeSynchronizer.SyncResult result,
            long skillVersion) {
        session.recordPersonalSkillFingerprint(result.fingerprint());
        session.recordPersonalSkillNames(result.skillNames());
        session.recordPersonalSkillVersion(skillVersion);
        sessionRepository.saveAndFlush(session);
    }

    private Path validateWorkspacePath(ConversationSessionWorkspace workspace, UUID workspaceId) {
        return validateWorkspacePath(workspace.getPath(), workspaceId);
    }

    private Path validateWorkspacePath(String workspacePath, UUID workspaceId) {
        try {
            Path expected = new WorkspacePathBoundary(platformProperties.getRootDirectory())
                    .sessionDirectory(workspaceId.toString());
            // 旧记录只允许回退到按 workspace ID 计算的受控目录。
            if (workspacePath != null
                    && workspacePath.replace('\\', '/').startsWith(LEGACY_PENDING_PATH_PREFIX)) {
                // 受控目录缺失或是符号链接时保持路径越界失败。
                if (!Files.isDirectory(expected) || Files.isSymbolicLink(expected)) throw pathFailure();
                return expected;
            }
            Path actual = Path.of(workspacePath).toAbsolutePath().normalize();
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
