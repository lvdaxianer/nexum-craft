package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshotSkill;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotSkillRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersion;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersionSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionSkillRepository;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 在项目创建事务内克隆并固化 Prompt/Skill 快照。 */
@Service
public class ProjectTemplateSnapshotService {
    private final ProjectTemplateSnapshotRepository snapshotRepository;
    private final ProjectTemplateSnapshotSkillRepository snapshotSkillRepository;
    private final ScenarioTemplateRepository templateRepository;
    private final ScenarioTemplateVersionRepository templateVersionRepository;
    private final ScenarioTemplateVersionSkillRepository templateVersionSkillRepository;
    private final PromptResourceRepository promptRepository;
    private final PromptVersionRepository promptVersionRepository;
    private final SkillResourceRepository skillRepository;

    /** 创建项目模板快照服务。 */
    public ProjectTemplateSnapshotService(ProjectTemplateSnapshotRepository snapshotRepository,
                                          ProjectTemplateSnapshotSkillRepository snapshotSkillRepository,
                                          ScenarioTemplateRepository templateRepository,
                                          ScenarioTemplateVersionRepository templateVersionRepository,
                                          ScenarioTemplateVersionSkillRepository templateVersionSkillRepository,
                                          PromptResourceRepository promptRepository,
                                          PromptVersionRepository promptVersionRepository,
                                          SkillResourceRepository skillRepository) {
        this.snapshotRepository = snapshotRepository;
        this.snapshotSkillRepository = snapshotSkillRepository;
        this.templateRepository = templateRepository;
        this.templateVersionRepository = templateVersionRepository;
        this.templateVersionSkillRepository = templateVersionSkillRepository;
        this.promptRepository = promptRepository;
        this.promptVersionRepository = promptVersionRepository;
        this.skillRepository = skillRepository;
    }

    /** 仅 CUSTOM 项目克隆快照；方法必须运行在创建项目事务内。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public ProjectTemplateSnapshot cloneForProject(String platformId, ProjectConfiguration project,
                                                   UUID templateId, Integer templateVersion, UUID promptId,
                                                   List<UUID> skillIds) {
        if (project.getScenario() != ProjectScenario.CUSTOM) return null;
        String templateName = "自定义场景";
        if (templateId != null) {
            if (templateVersion == null || templateVersion < 1) {
                throw new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
            }
            ScenarioTemplate template = templateRepository
                    .findByPlatformIdAndIdAndDeletedFalse(platformId, templateId)
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
            if (template.getPublicationStatus() != SkillPublicationStatus.PUBLIC
                    || !template.isEnabled()) {
                throw new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
            }
            templateName = template.getName();
            ScenarioTemplateVersion version = templateVersionRepository
                    .findByPlatformIdAndTemplateIdAndVersion(platformId, templateId, templateVersion)
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
            List<ScenarioTemplateVersionSkill> skills = templateVersionSkillRepository
                    .findByVersionIdOrderBySortOrderAscIdAsc(version.getId());
            ProjectTemplateSnapshot snapshot = snapshotRepository.saveAndFlush(new ProjectTemplateSnapshot(
                    new ProjectTemplateSnapshot.Binding(project.getId(), templateId, version.getVersion(),
                            version.getName(), version.getPromptId(), version.getPromptVersionId(),
                            version.getPromptContent())));
            int order = 0;
            for (ScenarioTemplateVersionSkill skill : skills) {
                snapshotSkillRepository.save(new ProjectTemplateSnapshotSkill(
                        snapshot.getId(), skill.getSkillId(), skill.getSkillVersion(), skill.getSkillName(),
                        skill.getObjectKey(), order++));
            }
            snapshotSkillRepository.flush();
            project.bindTemplateSnapshot(templateId, version.getPromptContent());
            return snapshot;
        }
        if (promptId == null) {
            throw new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED);
        }
        PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, promptId)
                .filter(candidate -> candidate.getReviewStatus() == SkillReviewStatus.APPROVED
                        && candidate.getPublicationStatus() == SkillPublicationStatus.PUBLIC
                        && candidate.isEnabled())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
        PromptVersion promptVersion = promptVersionRepository
                .findByPromptIdAndVersion(prompt.getId(), prompt.getCurrentVersion())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
        ProjectTemplateSnapshot snapshot = snapshotRepository.saveAndFlush(new ProjectTemplateSnapshot(
                project.getId(), templateId, templateName, prompt.getId(), promptVersion.getId(),
                promptVersion.getContent()));
        int order = 0;
        for (UUID skillId : skillIds == null ? List.<UUID>of() : skillIds) {
            SkillResource skill = skillRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, skillId)
                    .filter(candidate -> candidate.getReviewStatus() == SkillReviewStatus.APPROVED
                            && candidate.getPublicationStatus() == SkillPublicationStatus.PUBLIC
                            && candidate.isEnabled())
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
            snapshotSkillRepository.save(new ProjectTemplateSnapshotSkill(
                    snapshot.getId(), skill.getId(), skill.getVersion(), skill.getName(),
                    skill.getObjectKey(), order++));
        }
        snapshotSkillRepository.flush();
        project.bindTemplateSnapshot(templateId, promptVersion.getContent());
        return snapshot;
    }
}
