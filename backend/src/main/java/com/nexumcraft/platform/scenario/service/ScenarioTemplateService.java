package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateDraft;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.web.ScenarioTemplatePublicationRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateCardResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateReviewRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateUpdateRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateVersionDetailResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateVersionSummaryResponse;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 场景模板聚合服务，负责源资源门禁与快照固化。 */
@Service
public class ScenarioTemplateService {
    private static final int MAX_PAGE_SIZE = 100;
    private final ScenarioTemplateRepository templateRepository;
    private final ScenarioTemplateSkillRepository templateSkillRepository;
    private final PromptResourceRepository promptRepository;
    private final PromptVersionRepository promptVersionRepository;
    private final SkillResourceRepository skillRepository;
    private final SkillResourceVersionRepository skillVersionRepository;
    private final SkillFileStorage skillFileStorage;
    private final ScenarioTemplateVersionService versionService;

    public ScenarioTemplateService(ScenarioTemplateRepositories repositories,
                                   ScenarioTemplateSourceRepositories sources,
                                   SkillFileStorage skillFileStorage,
                                   ScenarioTemplateVersionService versionService) {
        this.templateRepository = repositories.templateRepository();
        this.templateSkillRepository = repositories.templateSkillRepository();
        this.promptRepository = sources.promptRepository();
        this.promptVersionRepository = sources.promptVersionRepository();
        this.skillRepository = sources.skillRepository();
        this.skillVersionRepository = sources.skillVersionRepository();
        this.skillFileStorage = skillFileStorage;
        this.versionService = versionService;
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
        List<ScenarioTemplateSkill> snapshots = createSkillSnapshots(template.getId(), skills);
        templateSkillRepository.saveAll(snapshots);
        templateSkillRepository.flush();
        return response(template, snapshots, promptVersion.getVersion(), true, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<ScenarioTemplateCardResponse> list(String platformId, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), MAX_PAGE_SIZE);
        Page<ScenarioTemplate> result = templateRepository
                .findByPlatformIdAndDeletedFalseOrderByIdDesc(platformId,
                        PageRequest.of(safePage - 1, safeSize));
        List<ScenarioTemplateCardResponse> items = cardResponses(platformId, result.getContent());
        return PageResponse.of(items, safePage, safeSize, result.getTotalElements());
    }

    /** 批量装配模板卡片，列表阶段不执行对象存储读取。 */
    private List<ScenarioTemplateCardResponse> cardResponses(
            String platformId, List<ScenarioTemplate> templates) {
        if (templates.isEmpty()) return List.of();
        List<UUID> templateIds = templates.stream().map(ScenarioTemplate::getId).toList();
        Map<UUID, List<ScenarioTemplateSkill>> skillsByTemplate = templateSkillRepository
                .findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(templateIds).stream()
                .collect(Collectors.groupingBy(ScenarioTemplateSkill::getTemplateId));
        Set<UUID> promptIds = templates.stream().map(ScenarioTemplate::getPromptId).collect(Collectors.toSet());
        Map<UUID, PromptResource> prompts = promptRepository
                .findByPlatformIdAndIdInAndDeletedFalse(platformId, promptIds).stream()
                .collect(Collectors.toMap(PromptResource::getId, prompt -> prompt));
        Set<UUID> promptVersionIds = templates.stream().map(ScenarioTemplate::getPromptVersionId)
                .collect(Collectors.toSet());
        Map<UUID, PromptVersion> promptVersions = promptVersionIds.isEmpty()
                ? Map.of()
                : promptVersionRepository.findAllById(promptVersionIds).stream()
                        .collect(Collectors.toMap(PromptVersion::getId, version -> version));
        Set<UUID> skillIds = skillsByTemplate.values().stream().flatMap(List::stream)
                .map(ScenarioTemplateSkill::getSkillId).collect(Collectors.toSet());
        Map<UUID, SkillResource> skills = skillIds.isEmpty() ? Map.of() : skillRepository
                .findByPlatformIdAndIdInAndDeletedFalse(platformId, skillIds).stream()
                .collect(Collectors.toMap(SkillResource::getId, skill -> skill));
        return templates.stream().map(template -> {
            List<ScenarioTemplateSkill> templateSkills = skillsByTemplate
                    .getOrDefault(template.getId(), List.of());
            PromptResource prompt = prompts.get(template.getPromptId());
            String reason = unavailableCardReason(prompt, templateSkills, skills);
            PromptVersion promptVersion = promptVersions.get(template.getPromptVersionId());
            return ScenarioTemplateCardResponse.from(template,
                    promptVersion == null ? 0 : promptVersion.getVersion(), templateSkills.size(),
                    reason.isEmpty(), reason.isEmpty() ? null : reason);
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<ScenarioTemplateResponse> listOptions(String platformId) {
        List<ScenarioTemplate> templates = templateRepository
                .findByPlatformIdAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                        platformId, SkillPublicationStatus.PUBLIC);
        return optionResponses(platformId, templates);
    }

    /** 批量装配模板选项，列表阶段不读取对象存储。 */
    private List<ScenarioTemplateResponse> optionResponses(
            String platformId, List<ScenarioTemplate> templates) {
        if (templates.isEmpty()) return List.of();
        List<UUID> templateIds = templates.stream().map(ScenarioTemplate::getId).toList();
        Map<UUID, List<ScenarioTemplateSkill>> skillsByTemplate = templateSkillRepository
                .findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(templateIds).stream()
                .collect(Collectors.groupingBy(ScenarioTemplateSkill::getTemplateId));
        Map<UUID, PromptResource> prompts = loadPrompts(platformId, templates);
        Map<UUID, PromptVersion> promptVersions = loadPromptVersions(templates);
        Map<UUID, SkillResource> skills = loadSkills(platformId, skillsByTemplate);
        return templates.stream().map(template -> optionResponse(template, skillsByTemplate,
                prompts, promptVersions, skills)).toList();
    }

    /** 批量读取模板引用的 Prompt 源资源。 */
    private Map<UUID, PromptResource> loadPrompts(
            String platformId, List<ScenarioTemplate> templates) {
        Set<UUID> promptIds = templates.stream().map(ScenarioTemplate::getPromptId)
                .collect(Collectors.toSet());
        return promptRepository.findByPlatformIdAndIdInAndDeletedFalse(platformId, promptIds).stream()
                .collect(Collectors.toMap(PromptResource::getId, prompt -> prompt));
    }

    /** 批量读取模板固化的 Prompt 版本。 */
    private Map<UUID, PromptVersion> loadPromptVersions(List<ScenarioTemplate> templates) {
        Set<UUID> versionIds = templates.stream().map(ScenarioTemplate::getPromptVersionId)
                .collect(Collectors.toSet());
        if (versionIds.isEmpty()) return Map.of();
        return promptVersionRepository.findAllById(versionIds).stream()
                .collect(Collectors.toMap(PromptVersion::getId, version -> version));
    }

    /** 批量读取模板引用的 Skill 源资源。 */
    private Map<UUID, SkillResource> loadSkills(
            String platformId, Map<UUID, List<ScenarioTemplateSkill>> skillsByTemplate) {
        Set<UUID> skillIds = skillsByTemplate.values().stream().flatMap(List::stream)
                .map(ScenarioTemplateSkill::getSkillId).collect(Collectors.toSet());
        if (skillIds.isEmpty()) return Map.of();
        return skillRepository.findByPlatformIdAndIdInAndDeletedFalse(platformId, skillIds).stream()
                .collect(Collectors.toMap(SkillResource::getId, skill -> skill));
    }

    /** 使用已批量加载的数据创建单个模板选项。 */
    private ScenarioTemplateResponse optionResponse(ScenarioTemplate template,
            Map<UUID, List<ScenarioTemplateSkill>> skillsByTemplate,
            Map<UUID, PromptResource> prompts, Map<UUID, PromptVersion> promptVersions,
            Map<UUID, SkillResource> skills) {
        List<ScenarioTemplateSkill> templateSkills = skillsByTemplate
                .getOrDefault(template.getId(), List.of());
        String reason = unavailableCardReason(prompts.get(template.getPromptId()), templateSkills, skills);
        PromptVersion promptVersion = promptVersions.get(template.getPromptVersionId());
        return response(template, templateSkills, promptVersion == null ? 0 : promptVersion.getVersion(),
                reason.isEmpty(), reason.isEmpty() ? null : reason);
    }

    @Transactional(readOnly = true)
    public ScenarioTemplateResponse get(String platformId, UUID id) {
        return optionResponse(platformId, findVisible(platformId, id));
    }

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

    /** 发布或下架模板，确认发布时固化不可变版本。 */
    @Transactional
    public ScenarioTemplateResponse setPublication(String platformId, UUID id,
                                                   ScenarioTemplatePublicationRequest request,
                                                   String publisher) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, request.lockVersion());
        if (!request.published()) {
            template.unpublish();
            ScenarioTemplate saved = templateRepository.saveAndFlush(template);
            return responseFor(saved, platformId);
        }
        template.publish();
        versionService.publish(template, publisher);
        ScenarioTemplate saved = templateRepository.saveAndFlush(template);
        return responseFor(saved, platformId);
    }

    /** 更新模板草稿，不创建版本。 */
    @Transactional
    public ScenarioTemplateResponse update(String platformId, UUID id, ScenarioTemplateUpdateRequest request) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, request.lockVersion());
        ensureNameAvailable(platformId, id, request.name());
        PromptVersion promptVersion = loadPromptVersion(platformId, request.promptId());
        List<SkillSnapshot> skills = loadValidSkills(platformId, request.skillIds());
        template.updateDraft(new ScenarioTemplateDraft(request.name(), request.icon(), request.description(),
                request.promptId(), promptVersion.getId(), promptVersion.getContent()));
        templateSkillRepository.deleteByTemplateId(template.getId());
        templateSkillRepository.flush();
        List<ScenarioTemplateSkill> snapshots = createSkillSnapshots(template.getId(), skills);
        templateSkillRepository.saveAll(snapshots);
        templateSkillRepository.flush();
        ScenarioTemplate saved = templateRepository.saveAndFlush(template);
        return response(saved, snapshots, promptVersion.getVersion(), true, null);
    }

    /** 逻辑删除已停用且已下架的模板。 */
    @Transactional
    public void delete(String platformId, UUID id, long lockVersion) {
        ScenarioTemplate template = findForUpdate(platformId, id);
        ensureLockVersion(template, lockVersion);
        template.delete();
        templateRepository.saveAndFlush(template);
    }

    /** 分页查询模板版本历史。 */
    @Transactional(readOnly = true)
    public PageResponse<ScenarioTemplateVersionSummaryResponse> listVersions(
            String platformId, UUID id, int page, int pageSize) {
        ScenarioTemplate template = findVisible(platformId, id);
        return versionService.list(platformId, template, page, pageSize);
    }

    /** 查询指定模板版本的只读详情。 */
    @Transactional(readOnly = true)
    public ScenarioTemplateVersionDetailResponse getVersion(String platformId, UUID id, int version) {
        ScenarioTemplate template = findVisible(platformId, id);
        return versionService.get(platformId, template, version);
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
        Map<UUID, SkillResource> resources = skillRepository
                .findByPlatformIdAndIdInAndDeletedFalse(platformId, ids).stream()
                .collect(Collectors.toMap(SkillResource::getId, resource -> resource));
        Map<SkillVersionKey, SkillResourceVersion> versions = skillVersionRepository
                .findBySkillResourceIdIn(ids).stream().collect(Collectors.toMap(
                        version -> new SkillVersionKey(version.getSkillResource().getId(), version.getVersion()),
                        version -> version, (left, right) -> left));
        return ids.stream().map(id -> validSkill(id, resources.get(id), versions)).toList();
    }

    /** 校验单个已批量加载的 Skill 资源及其当前版本。 */
    private SkillSnapshot validSkill(UUID id, SkillResource resource,
                                     Map<SkillVersionKey, SkillResourceVersion> versions) {
        if (resource == null || resource.getReviewStatus() != SkillReviewStatus.APPROVED
                || resource.getPublicationStatus() != SkillPublicationStatus.PUBLIC
                || !resource.isEnabled()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        SkillResourceVersion version = versions.get(new SkillVersionKey(id, resource.getVersion()));
        if (version == null || version.getReviewStatus() != SkillReviewStatus.APPROVED
                || !isStored(version.getObjectKey())) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        return new SkillSnapshot(resource, version);
    }

    private ScenarioTemplateResponse optionResponse(String platformId, ScenarioTemplate template) {
        List<ScenarioTemplateSkill> skills = templateSkillRepository
                .findByTemplateIdOrderBySortOrderAscIdAsc(template.getId());
        PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(
                platformId, template.getPromptId()).orElse(null);
        Map<UUID, SkillResource> sources = loadSkillSources(platformId, skills);
        String reason = unavailableReason(prompt, skills, sources);
        int promptVersion = promptVersionRepository.findById(template.getPromptVersionId())
                .map(PromptVersion::getVersion).orElse(0);
        return response(template, skills, promptVersion, reason.isEmpty(),
                reason.isEmpty() ? null : reason);
    }

    /** 批量加载选项卡需要校验的源 Skill。 */
    private Map<UUID, SkillResource> loadSkillSources(String platformId,
                                                      List<ScenarioTemplateSkill> skills) {
        List<UUID> ids = skills.stream().map(ScenarioTemplateSkill::getSkillId).toList();
        if (ids.isEmpty()) return Map.of();
        return skillRepository.findByPlatformIdAndIdInAndDeletedFalse(platformId, ids).stream()
                .collect(Collectors.toMap(SkillResource::getId, source -> source));
    }

    /** 计算模板选项不可用原因。 */
    private String unavailableReason(PromptResource prompt, List<ScenarioTemplateSkill> skills,
                                    Map<UUID, SkillResource> sources) {
        if (!isAvailable(prompt)) return "PROMPT_UNAVAILABLE";
        boolean skillUnavailable = skills.stream().anyMatch(skill ->
                !isAvailable(sources.get(skill.getSkillId())) || !isStored(skill.getObjectKey()));
        return skillUnavailable ? "SKILL_DISABLED" : "";
    }

    private String unavailableCardReason(PromptResource prompt, List<ScenarioTemplateSkill> skills,
                                         Map<UUID, SkillResource> sources) {
        if (!isAvailable(prompt)) return "PROMPT_UNAVAILABLE";
        boolean skillUnavailable = skills.stream().anyMatch(skill ->
                !isAvailable(sources.get(skill.getSkillId()))
                        || skill.getObjectKey() == null || skill.getObjectKey().isBlank());
        return skillUnavailable ? "SKILL_DISABLED" : "";
    }

    /** 判断 Prompt 或 Skill 源资源是否处于可用状态。 */
    private boolean isAvailable(PromptResource resource) {
        return resource != null && resource.isEnabled()
                && resource.getReviewStatus() == SkillReviewStatus.APPROVED
                && resource.getPublicationStatus() == SkillPublicationStatus.PUBLIC;
    }

    /** 判断 Skill 源资源是否处于可用状态。 */
    private boolean isAvailable(SkillResource resource) {
        return resource != null && resource.isEnabled()
                && resource.getReviewStatus() == SkillReviewStatus.APPROVED
                && resource.getPublicationStatus() == SkillPublicationStatus.PUBLIC;
    }

    /** 判断模板快照引用的 Skill 包是否仍然存在。 */
    private boolean isStored(String objectKey) {
        return skillFileStorage != null && objectKey != null && !objectKey.isBlank()
                && skillFileStorage.exists(objectKey);
    }

    /** 创建生命周期操作后的模板响应。 */
    private ScenarioTemplateResponse responseFor(ScenarioTemplate template, String platformId) {
        return optionResponse(platformId, template);
    }

    private ScenarioTemplateResponse response(ScenarioTemplate template,
                                              List<ScenarioTemplateSkill> skills,
                                              int promptVersion, boolean available, String reason) {
        return new ScenarioTemplateResponse(template.getId(), template.getName(), template.getIcon(),
                template.getDescription(), template.getPromptId(), promptVersion,
                template.getPromptSnapshot(), skills.stream()
                .map(com.nexumcraft.platform.scenario.web.ScenarioTemplateSkillResponse::from).toList(),
                template.getReviewStatus(), template.getPublicationStatus(), template.isEnabled(),
                template.getLockVersion(), available, reason, template.getPublishedVersion());
    }

    private ScenarioTemplate findForUpdate(String platformId, UUID id) {
        return templateRepository.findByPlatformIdAndIdAndDeletedFalseForUpdate(platformId, id)
                .orElseThrow(() -> new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_NOT_FOUND));
    }

    /** 查询未删除模板，供只读版本接口使用。 */
    private ScenarioTemplate findVisible(String platformId, UUID id) {
        return templateRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_NOT_FOUND));
    }

    /** 确认模板名称没有占用其他未删除模板的唯一名额。 */
    private void ensureNameAvailable(String platformId, UUID id, String name) {
        templateRepository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalize(name))
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> { throw new ScenarioTemplateDomainException(ApiErrorCode.CONFLICT); });
    }

    /** 读取并校验可用于模板草稿的 Prompt 当前版本。 */
    private PromptVersion loadPromptVersion(String platformId, UUID promptId) {
        PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, promptId)
                .orElseThrow(() -> new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
        return validPrompt(prompt);
    }

    /** 根据有效 Skill 源资源批量创建模板草稿快照。 */
    private List<ScenarioTemplateSkill> createSkillSnapshots(UUID templateId, List<SkillSnapshot> skills) {
        List<ScenarioTemplateSkill> snapshots = new ArrayList<>(skills.size());
        for (int index = 0; index < skills.size(); index++) {
            SkillSnapshot skill = skills.get(index);
            snapshots.add(ScenarioTemplateSkill.create(templateId, skill.resource().getId(),
                    skill.version().getVersion(), skill.resource().getName(),
                    skill.version().getObjectKey(), index));
        }
        return snapshots;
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

    /** 批量匹配 Skill 逻辑资源与其版本。 */
    private record SkillVersionKey(UUID skillId, long version) {
    }
}
