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

    /**
     * 项目创建时选择的能力来源。
     *
     * @param templateId 场景模板标识
     * @param templateVersion 场景模板发布版本
     * @param promptId 自定义 Prompt 标识
     * @param skillIds 自定义 Skill 标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public record ProjectTemplateSelection(UUID templateId, Integer templateVersion,
                                           UUID promptId, List<UUID> skillIds) {
        /** 复制不可变的 Skill 标识集合，避免调用方后续修改请求状态。 */
        public ProjectTemplateSelection {
            skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
        }
    }

    /** 仅 CUSTOM 项目克隆快照；方法必须运行在创建项目事务内。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public ProjectTemplateSnapshot cloneForProject(String platformId, ProjectConfiguration project,
                                                   ProjectTemplateSelection selection) {
        if (project.getScenario() != ProjectScenario.CUSTOM) return null;
        if (selection.templateId() != null) return clonePublishedTemplate(platformId, project, selection);
        return cloneCustomComposition(platformId, project, selection);
    }

    /** 从当前可用模板读取指定发布版本并固化项目快照。 */
    private ProjectTemplateSnapshot clonePublishedTemplate(String platformId,
                                                            ProjectConfiguration project,
                                                            ProjectTemplateSelection selection) {
        ScenarioTemplateVersion version = findPublishedVersion(platformId, selection);
        ProjectTemplateSnapshot snapshot = snapshotRepository.saveAndFlush(new ProjectTemplateSnapshot(
                new ProjectTemplateSnapshot.Binding(project.getId(), selection.templateId(), version.getVersion(),
                        version.getName(), version.getPromptId(), version.getPromptVersionId(),
                        version.getPromptContent())));
        copyVersionSkills(snapshot.getId(), version.getId());
        project.bindTemplateSnapshot(selection.templateId(), version.getPromptContent());
        return snapshot;
    }

    /** 校验模板状态并读取不可变的发布版本。 */
    private ScenarioTemplateVersion findPublishedVersion(String platformId,
                                                          ProjectTemplateSelection selection) {
        if (selection.templateVersion() == null || selection.templateVersion() < 1) {
            throw new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        ScenarioTemplate template = templateRepository
                .findByPlatformIdAndIdAndDeletedFalse(platformId, selection.templateId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
        if (template.getPublicationStatus() != SkillPublicationStatus.PUBLIC || !template.isEnabled()) {
            throw new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        return templateVersionRepository
                .findByPlatformIdAndTemplateIdAndVersion(platformId, selection.templateId(), selection.templateVersion())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
    }

    /** 批量复制模板版本中的 Skill 快照，保持原有顺序。 */
    private void copyVersionSkills(UUID snapshotId, UUID versionId) {
        List<ScenarioTemplateVersionSkill> skills = templateVersionSkillRepository
                .findByVersionIdOrderBySortOrderAscIdAsc(versionId);
        List<ProjectTemplateSnapshotSkill> snapshots = skills.stream().map(skill -> new ProjectTemplateSnapshotSkill(
                snapshotId, skill.getSkillId(), skill.getSkillVersion(), skill.getSkillName(),
                skill.getObjectKey(), skill.getSortOrder())).toList();
        snapshotSkillRepository.saveAll(snapshots);
        snapshotSkillRepository.flush();
    }

    /** 从当前可用的独立 Prompt/Skill 组合固化项目快照。 */
    private ProjectTemplateSnapshot cloneCustomComposition(String platformId,
                                                            ProjectConfiguration project,
                                                            ProjectTemplateSelection selection) {
        PromptResource prompt = null;
        PromptVersion promptVersion = null;
        if (selection.promptId() != null) {
            prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, selection.promptId())
                    .filter(candidate -> candidate.getReviewStatus() == SkillReviewStatus.APPROVED
                            && candidate.getPublicationStatus() == SkillPublicationStatus.PUBLIC
                            && candidate.isEnabled())
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
            promptVersion = promptVersionRepository
                    .findByPromptIdAndVersion(prompt.getId(), prompt.getCurrentVersion())
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
        }
        if (prompt == null && selection.skillIds().isEmpty()) return null;
        ProjectTemplateSnapshot snapshot = snapshotRepository.saveAndFlush(new ProjectTemplateSnapshot(
                project.getId(), null, "自定义场景", prompt == null ? null : prompt.getId(),
                promptVersion == null ? null : promptVersion.getId(),
                promptVersion == null ? null : promptVersion.getContent()));
        int order = 0;
        for (UUID skillId : selection.skillIds()) {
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
        project.bindTemplateSnapshot(null, promptVersion == null ? null : promptVersion.getContent());
        return snapshot;
    }
}
