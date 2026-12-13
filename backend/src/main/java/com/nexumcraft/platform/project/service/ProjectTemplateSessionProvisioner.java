package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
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
import org.springframework.stereotype.Service;

/**
 * 统一编排项目模板 Prompt 和 Skill 到 Nexum Session 的初始化与恢复。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Service
public class ProjectTemplateSessionProvisioner {
    private final ProjectTemplateSnapshotRepository snapshotRepository;
    private final ProjectTemplateSnapshotSkillRepository snapshotSkillRepository;
    private final WorkspaceSkillProvisioner skillProvisioner;
    private final NexumSessionGateway sessionGateway;
    private final NexumSkillGateway skillGateway;

    public ProjectTemplateSessionProvisioner(
            ProjectTemplateSnapshotRepository snapshotRepository,
            ProjectTemplateSnapshotSkillRepository snapshotSkillRepository,
            WorkspaceSkillProvisioner skillProvisioner,
            NexumSessionGateway sessionGateway,
            NexumSkillGateway skillGateway) {
        this.snapshotRepository = snapshotRepository;
        this.snapshotSkillRepository = snapshotSkillRepository;
        this.skillProvisioner = skillProvisioner;
        this.sessionGateway = sessionGateway;
        this.skillGateway = skillGateway;
    }

    /**
     * 从项目快照准备工作区文件和不可变会话能力。
     *
     * @param projectId 项目 ID
     * @param workspaceDirectory 工作区目录
     * @return 已固化的 Prompt 与 Skill 目录
     */
    public PreparedCapabilities prepare(UUID projectId, Path workspaceDirectory) {
        ProjectTemplateSnapshot snapshot = snapshotRepository.findByProjectId(projectId).orElse(null);
        List<WorkspaceSkillProvisioner.SkillPackageRef> skillRefs = snapshot == null
                ? List.of()
                : snapshotSkillRepository.findBySnapshotIdOrderBySortOrderAscIdAsc(snapshot.getId()).stream()
                        .map(skill -> new WorkspaceSkillProvisioner.SkillPackageRef(
                                skill.getSkillName(), skill.getObjectKey()))
                        .toList();
        List<WorkspaceSkillProvisioner.ProvisionedSkill> skills =
                skillProvisioner.provision(workspaceDirectory, skillRefs);
        return new PreparedCapabilities(snapshot == null ? null : snapshot.getPromptContent(), skills);
    }

    /**
     * 创建新会话或修复已有会话，并确保所有模板 Skill 绑定到目标 Session。
     *
     * @param request 会话请求
     * @param existingSession 已存在的会话，可为空
     * @param capabilities 项目模板能力
     * @return Runtime 会话及其最后事件序号
     */
    public NexumSessionResult ensureSession(
            NexumSessionRequest request,
            Optional<NexumSessionResult> existingSession,
            PreparedCapabilities capabilities) {
        List<NexumSkillGateway.SessionSkillSource> sessionSkills = capabilities.skills().stream()
                .map(skill -> new NexumSkillGateway.SessionSkillSource(skill.skillName(), skill.directory()))
                .toList();
        NexumSessionRequest sessionRequest = request.withSessionSkills(sessionSkills);
        NexumSessionResult session = existingSession
                .map(existing -> updateExistingSession(existing, request, sessionSkills))
                .orElseGet(() -> sessionGateway.getOrCreate(sessionRequest));
        return session;
    }

    private NexumSessionResult updateExistingSession(
            NexumSessionResult existing,
            NexumSessionRequest request,
            List<NexumSkillGateway.SessionSkillSource> sessionSkills) {
        sessionGateway.updatePrompt(existing.sessionId(), request);
        if (!sessionSkills.isEmpty()) {
            skillGateway.addToSession(existing.sessionId(), sessionSkills);
        }
        return existing;
    }

    /** 当前项目快照对应的 Prompt 和已落盘 Skill。 */
    public record PreparedCapabilities(
            String projectPrompt,
            List<WorkspaceSkillProvisioner.ProvisionedSkill> skills) {
        public PreparedCapabilities {
            skills = skills == null ? List.of() : List.copyOf(skills);
        }
    }

}
