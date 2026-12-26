package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.web.WorkspacePersonalSkillSyncResponse;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    public WorkspacePersonalSkillSyncService(
            SessionBindingRepository bindingRepository,
            WorkspaceAccessPolicy accessPolicy,
            PlatformProperties platformProperties,
            PersonalSkillRuntimeSynchronizer synchronizer) {
        this.bindingRepository = bindingRepository;
        this.accessPolicy = accessPolicy;
        this.platformProperties = platformProperties;
        this.synchronizer = synchronizer;
    }

    /**
     * 在绑定级写锁下同步个人 Skill，并只在完整成功后保存快照。
     *
     * @param actor 当前认证主体
     * @param workspaceId 工作区标识
     * @return 工作区个人 Skill 同步结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Transactional
    public WorkspacePersonalSkillSyncResponse sync(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        SessionBinding binding = bindingRepository
                .findByPlatformIdAndWorkspaceIdForUpdate(actor.platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        ensureActive(binding);
        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, binding.getSessionId(), binding.getPersonalSkillFingerprint(),
                        binding.getPersonalSkillNames(), workspacePath(binding)));
        if (result.changed()) recordSnapshot(binding, result);
        return new WorkspacePersonalSkillSyncResponse(workspaceId, result.fingerprint(), result.changed());
    }

    /** 拒绝已归档的工作区会话写操作。 */
    private void ensureActive(SessionBinding binding) {
        if (binding.getStatus() == SessionBindingStatus.ARCHIVED) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
    }

    /** 仅根据服务端绑定解析工作区物理路径。 */
    private Path workspacePath(SessionBinding binding) {
        return new WorkspacePathBoundary(platformProperties.getRootDirectory())
                .workspaceDirectory(binding.getProjectId().toString(), binding.getWorkspaceId().toString());
    }

    /** 保存 Runtime 对账完成后的指纹和名称快照。 */
    private void recordSnapshot(
            SessionBinding binding, PersonalSkillRuntimeSynchronizer.SyncResult result) {
        binding.recordPersonalSkillFingerprint(result.fingerprint());
        binding.recordPersonalSkillNames(result.skillNames());
        bindingRepository.saveAndFlush(binding);
    }
}
