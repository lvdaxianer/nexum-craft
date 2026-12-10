package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateReviewRequest;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 场景模板聚合服务，负责源资源门禁与快照固化。 */
@Service
public class ScenarioTemplateService {
    private final ScenarioTemplateRepository templateRepository;
    private final ScenarioTemplateSkillRepository templateSkillRepository;
    private final PromptResourceRepository promptRepository;
    private final PromptVersionRepository promptVersionRepository;
    private final SkillResourceRepository skillRepository;
    private final SkillResourceVersionRepository skillVersionRepository;

    /** 创建场景模板服务。 */
    public ScenarioTemplateService(ScenarioTemplateRepository templateRepository,
                                   ScenarioTemplateSkillRepository templateSkillRepository,
                                   PromptResourceRepository promptRepository,
                                   PromptVersionRepository promptVersionRepository,
                                   SkillResourceRepository skillRepository,
                                   SkillResourceVersionRepository skillVersionRepository) {
        this.templateRepository = templateRepository;
        this.templateSkillRepository = templateSkillRepository;
        this.promptRepository = promptRepository;
        this.promptVersionRepository = promptVersionRepository;
        this.skillRepository = skillRepository;
        this.skillVersionRepository = skillVersionRepository;
    }

    /** 创建模板并固化 Prompt 与 Skill 快照。 */
    @Transactional
    public ScenarioTemplateResponse create(String platformId, ScenarioTemplateRequest request) {
        String normalizedName = normalize(request.name());
        if (templateRepository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName)
                .isPresent()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.CONFLICT);
        }
        PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(
                        platformId, request.promptId())
                .orElseThrow(() -> new ScenarioTemplateDomainException(
                        ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
        PromptVersion promptVersion = validPrompt(prompt);
        List<SkillSnapshot> skills = loadValidSkills(platformId, request.skillIds());
        ScenarioTemplate template = templateRepository.saveAndFlush(ScenarioTemplate.create(
                platformId, request.name(), request.icon(), request.description(), prompt.getId(),
                promptVersion.getId(), promptVersion.getContent()));
        List<ScenarioTemplateSkill> snapshots = new ArrayList<>();
        for (int index = 0; index < skills.size(); index++) {
            SkillSnapshot skill = skills.get(index);
            snapshots.add(templateSkillRepository.save(ScenarioTemplateSkill.create(template.getId(),
                    skill.resource().getId(), skill.version().getVersion(), skill.resource().getName(),
                    skill.version().getObjectKey(), index)));
        }
        templateSkillRepository.flush();
        return response(template, snapshots, promptVersion.getVersion(), true, null);
    }

    /** 查询平台模板列表。 */
    @Transactional(readOnly = true)
    public List<ScenarioTemplateResponse> list(String platformId) {
        return templateRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(platformId).stream()
                .map(template -> optionResponse(platformId, template)).toList();
    }

    /** 查询新建项目可用性选项，并保留不可用原因。 */
    @Transactional(readOnly = true)
    public List<ScenarioTemplateResponse> listOptions(String platformId) {
        return templateRepository
                .findByPlatformIdAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                        platformId, SkillPublicationStatus.PUBLIC)
                .stream().map(template -> optionResponse(platformId, template)).toList();
    }

    /** 审核模板。 */
    @Transactional
    public ScenarioTemplateResponse review(String platformId, UUID id,
                                           ScenarioTemplateReviewRequest request, String reviewer) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, request.lockVersion());
        if ("APPROVE".equalsIgnoreCase(request.decision())) {
            template.approve(reviewer);
        } else if ("REJECT".equalsIgnoreCase(request.decision())) {
            template.reject(request.comment());
        } else {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        ScenarioTemplate saved = templateRepository.saveAndFlush(template);
        return optionResponse(platformId, saved);
    }

    /** 发布或下架模板。 */
    @Transactional
    public ScenarioTemplateResponse setPublication(String platformId, UUID id, boolean published,
                                                   long lockVersion) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, lockVersion);
        if (published) template.publish(); else template.unpublish();
        ScenarioTemplate saved = templateRepository.saveAndFlush(template);
        return optionResponse(platformId, saved);
    }

    /** 启用或停用模板。 */
    @Transactional
    public ScenarioTemplateResponse setEnabled(String platformId, UUID id, boolean enabled,
                                               long lockVersion) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, lockVersion);
        if (enabled) template.enable(); else template.disable();
        ScenarioTemplate saved = templateRepository.saveAndFlush(template);
        return optionResponse(platformId, saved);
    }

    private PromptVersion validPrompt(PromptResource prompt) {
        if (prompt.getReviewStatus() != SkillReviewStatus.APPROVED
                || prompt.getPublicationStatus() != SkillPublicationStatus.PUBLIC
                || !prompt.isEnabled()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        return promptVersionRepository.findByPromptIdAndVersion(prompt.getId(), prompt.getCurrentVersion())
                .orElseThrow(() -> new ScenarioTemplateDomainException(
                        ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
    }

    private List<SkillSnapshot> loadValidSkills(String platformId, List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        if (ids.size() != new HashSet<>(ids).size()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        List<SkillSnapshot> result = new ArrayList<>();
        for (UUID id : ids) {
            SkillResource resource = skillRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                    .orElseThrow(() -> new ScenarioTemplateDomainException(
                            ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
            if (resource.getReviewStatus() != SkillReviewStatus.APPROVED
                    || resource.getPublicationStatus() != SkillPublicationStatus.PUBLIC
                    || !resource.isEnabled()) {
                throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
            }
            SkillResourceVersion version = skillVersionRepository
                    .findBySkillResourceIdAndVersion(resource.getId(), resource.getVersion())
                    .orElseThrow(() -> new ScenarioTemplateDomainException(
                            ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
            if (version.getReviewStatus() != SkillReviewStatus.APPROVED) {
                throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
            }
            result.add(new SkillSnapshot(resource, version));
        }
        return result;
    }

    private ScenarioTemplateResponse optionResponse(String platformId, ScenarioTemplate template) {
        List<ScenarioTemplateSkill> skills = templateSkillRepository
                .findByTemplateIdOrderBySortOrderAscIdAsc(template.getId());
        String reason = null;
        PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(
                platformId, template.getPromptId()).orElse(null);
        if (prompt == null || !prompt.isEnabled()
                || prompt.getReviewStatus() != SkillReviewStatus.APPROVED
                || prompt.getPublicationStatus() != SkillPublicationStatus.PUBLIC) {
            reason = "PROMPT_UNAVAILABLE";
        } else {
            for (ScenarioTemplateSkill skill : skills) {
                SkillResource source = skillRepository.findByPlatformIdAndIdAndDeletedFalse(
                        platformId, skill.getSkillId()).orElse(null);
                if (source == null || !source.isEnabled()
                        || source.getReviewStatus() != SkillReviewStatus.APPROVED
                        || source.getPublicationStatus() != SkillPublicationStatus.PUBLIC) {
                    reason = "SKILL_DISABLED";
                    break;
                }
            }
        }
        int promptVersion = promptVersionRepository.findById(template.getPromptVersionId())
                .map(PromptVersion::getVersion).orElse(0);
        return response(template, skills, promptVersion, reason == null, reason);
    }

    private ScenarioTemplateResponse response(ScenarioTemplate template,
                                              List<ScenarioTemplateSkill> skills,
                                              int promptVersion, boolean available, String reason) {
        return new ScenarioTemplateResponse(template.getId(), template.getName(), template.getIcon(),
                template.getDescription(), template.getPromptId(), promptVersion,
                template.getPromptSnapshot(), skills.stream()
                .map(com.nexumcraft.platform.scenario.web.ScenarioTemplateSkillResponse::from).toList(),
                template.getReviewStatus(), template.getPublicationStatus(), template.isEnabled(),
                template.getLockVersion(), available, reason);
    }

    private ScenarioTemplate findForUpdate(String platformId, UUID id) {
        return templateRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_NOT_FOUND));
    }

    private void ensureLockVersion(ScenarioTemplate template, long expected) {
        if (template.getLockVersion() == null || template.getLockVersion() != expected) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.CONFLICT);
        }
    }

    private String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private record SkillSnapshot(SkillResource resource, SkillResourceVersion version) {
    }
}
