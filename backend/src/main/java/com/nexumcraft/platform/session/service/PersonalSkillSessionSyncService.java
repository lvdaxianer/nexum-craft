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
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 将当前用户个人 Skill 集合同步到一个快速会话。 */
@Service
public class PersonalSkillSessionSyncService {
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final PersonalSkillLibraryService libraryService;
    private final PersonalSkillFingerprintService fingerprintService;
    private final PersonalSkillWorkspaceProvisioner provisioner;
    private final NexumSkillGateway gateway;
    private final PlatformProperties platformProperties;

    public PersonalSkillSessionSyncService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            PersonalSkillLibraryService libraryService,
            PersonalSkillFingerprintService fingerprintService,
            PersonalSkillWorkspaceProvisioner provisioner,
            NexumSkillGateway gateway,
            PlatformProperties platformProperties) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.libraryService = libraryService;
        this.fingerprintService = fingerprintService;
        this.provisioner = provisioner;
        this.gateway = gateway;
        this.platformProperties = platformProperties;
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
        List<SkillResource> resources = libraryService.list(actor.platformId(), actor.id());
        String fingerprint = fingerprintService.calculate(resources);
        if (Objects.equals(session.getPersonalSkillFingerprint(), fingerprint)) {
            return new PersonalSkillSyncResponse(sessionId, fingerprint, false);
        }
        List<PersonalSkillWorkspaceProvisioner.PersonalSkillRef> refs = resources.stream()
                .map(resource -> new PersonalSkillWorkspaceProvisioner.PersonalSkillRef(
                        resource.getId(), resource.getName(), resource.getVersion(), resource.getObjectKey()))
                .toList();
        List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> provisioned =
                provisioner.provision(workspacePath, refs);
        List<NexumSkillGateway.SessionSkillSource> sessionSkills = provisioned.stream()
                .map(skill -> new NexumSkillGateway.SessionSkillSource(skill.name(), skill.directory()))
                .toList();
        gateway.replacePersonalSessionSkills(
                session.getRuntimeSessionId(), session.getPersonalSkillNames(), sessionSkills);
        provisioner.cleanupStale(workspacePath, provisioned);
        session.recordPersonalSkillFingerprint(fingerprint);
        session.recordPersonalSkillNames(sessionSkills.stream()
                .map(NexumSkillGateway.SessionSkillSource::name)
                .distinct()
                .toList());
        sessionRepository.saveAndFlush(session);
        return new PersonalSkillSyncResponse(sessionId, fingerprint, true);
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
