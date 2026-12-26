package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.web.WorkspacePersonalSkillSyncResponse;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import com.nexumcraft.platform.skill.service.PersonalSkillVersionService;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 将当前用户个人 Skill 集合同步到项目工作区会话。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Service
public class WorkspacePersonalSkillSyncService {
    private final SessionBindingRepository bindingRepository;
    private final WorkspaceAccessPolicy accessPolicy;
    private final PlatformProperties platformProperties;
    private final PersonalSkillRuntimeSynchronizer synchronizer;
    private final PersonalSkillLibraryService libraryService;
    private final PersonalSkillVersionService versionService;
    private final PersonalSkillSyncStateService stateService;

    public WorkspacePersonalSkillSyncService(
            SessionBindingRepository bindingRepository,
            WorkspaceAccessPolicy accessPolicy,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer) {
        this(bindingRepository, accessPolicy, platformProperties, synchronizer, null, null, null);
    }

    public WorkspacePersonalSkillSyncService(
            SessionBindingRepository bindingRepository,
            WorkspaceAccessPolicy accessPolicy,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer,
            PersonalSkillLibraryService libraryService,
            PersonalSkillVersionService versionService) {
        this(bindingRepository, accessPolicy, platformProperties, synchronizer,
                libraryService, versionService, null);
    }

    @Autowired
    public WorkspacePersonalSkillSyncService(
            SessionBindingRepository bindingRepository,
            WorkspaceAccessPolicy accessPolicy,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer,
            PersonalSkillLibraryService libraryService,
            PersonalSkillVersionService versionService,
            PersonalSkillSyncStateService stateService) {
        this.bindingRepository = bindingRepository;
        this.accessPolicy = accessPolicy;
        this.platformProperties = platformProperties;
        this.synchronizer = synchronizer;
        this.libraryService = libraryService;
        this.versionService = versionService;
        this.stateService = stateService;
    }

    /**
     * 先读取不可变绑定快照，在事务外执行 Runtime 同步，最后在短写事务中复核版本并保存快照。
     *
     * @param actor 当前认证主体
     * @param workspaceId 工作区标识
     * @return 工作区个人 Skill 同步结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public WorkspacePersonalSkillSyncResponse sync(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        if (versionService != null && stateService != null) {
            PersonalSkillSyncStateService.WorkspaceSessionSnapshot snapshot =
                    stateService.loadWorkspaceSession(actor, workspaceId);
            ensureActive(snapshot.status());
            return syncVersioned(actor, workspaceId, snapshot);
        }
        SessionBinding binding = bindingRepository
                .findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        ensureActive(binding);
        if (versionService == null) return legacySync(actor, workspaceId, binding);
        long currentVersion = versionService.currentVersion(actor.platformId(), actor.id());
        if (Objects.equals(binding.getPersonalSkillVersion(), currentVersion)) {
            return new WorkspacePersonalSkillSyncResponse(
                    workspaceId, binding.getPersonalSkillFingerprint(), false, currentVersion);
        }
        List<SkillResource> resources = libraryService.list(actor.platformId(), actor.id());
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, binding.getSessionId(), binding.getPersonalSkillFingerprint(),
                        binding.getPersonalSkillNames(), workspacePath(binding), currentVersion), resources);
        if (!stateService.saveWorkspaceSession(actor, workspaceId, currentVersion, result)) {
            throw new WorkspaceException(ApiErrorCode.CONFLICT);
        }
        return new WorkspacePersonalSkillSyncResponse(
                workspaceId, result.fingerprint(), result.changed(), currentVersion);
    }

    /** 使用短读事务产生的快照执行版本判断和事务外 Runtime 同步。 */
    private WorkspacePersonalSkillSyncResponse syncVersioned(
            AuthenticatedUser actor, UUID workspaceId,
            PersonalSkillSyncStateService.WorkspaceSessionSnapshot snapshot) {
        long currentVersion = versionService.currentVersion(actor.platformId(), actor.id());
        if (Objects.equals(snapshot.personalSkillVersion(), currentVersion)) {
            return new WorkspacePersonalSkillSyncResponse(
                    workspaceId, snapshot.personalSkillFingerprint(), false, currentVersion);
        }
        List<SkillResource> resources = libraryService.list(actor.platformId(), actor.id());
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, snapshot.runtimeSessionId(), snapshot.personalSkillFingerprint(),
                        snapshot.personalSkillNames(), workspacePath(snapshot.projectId(), workspaceId),
                        currentVersion), resources);
        if (!stateService.saveWorkspaceSession(actor, workspaceId, currentVersion, result)) {
            throw new WorkspaceException(ApiErrorCode.CONFLICT);
        }
        return new WorkspacePersonalSkillSyncResponse(
                workspaceId, result.fingerprint(), result.changed(), currentVersion);
    }

    /** 保持旧测试构造器和未启用版本迁移时的指纹兼容路径。 */
    private WorkspacePersonalSkillSyncResponse legacySync(
            AuthenticatedUser actor, UUID workspaceId, SessionBinding binding) {
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, binding.getSessionId(), binding.getPersonalSkillFingerprint(),
                        binding.getPersonalSkillNames(), workspacePath(binding)));
        if (result.changed()) recordSnapshot(binding, result, 1L);
        return new WorkspacePersonalSkillSyncResponse(workspaceId, result.fingerprint(), result.changed(), 1L);
    }

    /** 拒绝已归档的工作区会话写操作。 */
    private void ensureActive(SessionBinding binding) {
        if (binding.getStatus() == SessionBindingStatus.ARCHIVED) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
    }

    private void ensureActive(SessionBindingStatus status) {
        if (status == SessionBindingStatus.ARCHIVED) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
    }

    /** 仅根据服务端绑定解析工作区物理路径。 */
    private Path workspacePath(SessionBinding binding) {
        return workspacePath(binding.getProjectId(), binding.getWorkspaceId());
    }

    private Path workspacePath(UUID projectId, UUID workspaceId) {
        return new WorkspacePathBoundary(platformProperties.getRootDirectory())
                .workspaceDirectory(projectId.toString(), workspaceId.toString());
    }

    /** 兼容旧构造器路径，保存 Runtime 对账完成后的指纹和名称快照。 */
    private void recordSnapshot(
            SessionBinding binding, PersonalSkillRuntimeSynchronizer.SyncResult result, long skillVersion) {
        binding.recordPersonalSkillFingerprint(result.fingerprint());
        binding.recordPersonalSkillNames(result.skillNames());
        binding.recordPersonalSkillVersion(skillVersion);
        bindingRepository.saveAndFlush(binding);
    }

}
