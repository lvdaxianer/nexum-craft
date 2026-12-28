package com.nexumcraft.platform.prompt.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.prompt.web.PromptRequest;
import com.nexumcraft.platform.prompt.web.PromptCardResponse;
import com.nexumcraft.platform.prompt.web.PromptResponse;
import com.nexumcraft.platform.prompt.web.PromptReviewRequest;
import com.nexumcraft.platform.prompt.web.PromptVersionDetailResponse;
import com.nexumcraft.platform.prompt.web.PromptVersionSummaryResponse;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prompt 资源领域服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
@Service
public class PromptResourceService {
    private final PromptResourceRepository repository;
    private final PromptVersionRepository versionRepository;
    private final ObjectMapper objectMapper;

    /** 创建 Prompt 资源服务。 */
    public PromptResourceService(PromptResourceRepository repository,
                                 PromptVersionRepository versionRepository,
                                 ObjectMapper objectMapper) {
        this.repository = repository;
        this.versionRepository = versionRepository;
        this.objectMapper = objectMapper;
    }

    /** 创建待审核 Prompt 和首个不可变版本。 */
    @Transactional
    public PromptResponse create(String platformId, PromptRequest request) {
        String normalizedName = normalizeName(request.name());
        if (repository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName).isPresent()) {
            throw new PromptDomainException(ApiErrorCode.CONFLICT);
        }
        PromptResource resource = repository.saveAndFlush(PromptResource.create(
                platformId, request.name(), request.description(), serializeTags(request.tags())));
        PromptVersion version = versionRepository.saveAndFlush(PromptVersion.create(
                platformId, resource.getId(), resource.getCurrentVersion(), request.content().trim()));
        return PromptResponse.from(resource, version, objectMapper);
    }

    /** 更新 Prompt 草稿并生成新版本。 */
    @Transactional
    public PromptResponse update(String platformId, UUID id, PromptRequest request) {
        PromptResource resource = findForUpdate(platformId, id);
        String normalizedName = normalizeName(request.name());
        repository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> { throw new PromptDomainException(ApiErrorCode.CONFLICT); });
        resource.updateDraft(request.name(), request.description(), serializeTags(request.tags()));
        PromptResource saved = repository.saveAndFlush(resource);
        PromptVersion version = versionRepository.saveAndFlush(PromptVersion.create(
                platformId, saved.getId(), saved.getCurrentVersion(), request.content().trim()));
        return PromptResponse.from(saved, version, objectMapper);
    }

    /** 按审核状态和名称关键字分页查询 Prompt。 */
    @Transactional(readOnly = true)
    public PageResponse<PromptCardResponse> list(String platformId, SkillReviewStatus reviewStatus,
                                             String keyword, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<PromptResource> resources = repository.search(platformId, reviewStatus,
                keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT), pageable);
        List<UUID> promptIds = resources.getContent().stream().map(PromptResource::getId).toList();
        if (promptIds.isEmpty()) {
            return PageResponse.of(List.of(), safePage, safeSize, resources.getTotalElements());
        }
        Map<UUID, PromptVersion> versions = versionRepository.findByPromptIdIn(promptIds).stream()
                .collect(Collectors.toMap(PromptVersion::getPromptId, version -> version,
                        (first, second) -> first.getVersion() >= second.getVersion() ? first : second));
        List<PromptCardResponse> responses = resources.getContent().stream()
                .map(resource -> PromptCardResponse.from(resource, versions.get(resource.getId()),
                        parseTags(resource.getTagsJson())))
                .toList();
        return PageResponse.of(responses, safePage, safeSize, resources.getTotalElements());
    }

    /** 查询新建项目可用的已发布 Prompt。 */
    @Transactional(readOnly = true)
    public List<PromptResponse> listOptions(String platformId) {
        List<PromptResource> resources = repository
                .findByPlatformIdAndReviewStatusAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                        platformId, SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC);
        List<UUID> promptIds = resources.stream().map(PromptResource::getId).toList();
        Map<UUID, PromptVersion> versions = currentPromptVersions(promptIds);
        return resources.stream().map(resource -> promptOption(resource, versions))
                .toList();
    }

    /** 按当前版本号从一次批量读取结果中组装 Prompt 版本映射。 */
    private Map<UUID, PromptVersion> currentPromptVersions(List<UUID> promptIds) {
        return versionRepository.findByPromptIdIn(promptIds).stream()
                .collect(Collectors.toMap(PromptVersion::getPromptId, version -> version,
                        (first, second) -> first.getVersion() >= second.getVersion() ? first : second));
    }

    /** 将单个 Prompt 资源映射为选项响应。 */
    private PromptResponse promptOption(PromptResource resource, Map<UUID, PromptVersion> versions) {
        PromptVersion version = versions.get(resource.getId());
        if (version == null) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
        return PromptResponse.from(resource, version, objectMapper);
    }

    /** 分页查询单个 Prompt 的不可变版本历史。 */
    @Transactional(readOnly = true)
    public PageResponse<PromptVersionSummaryResponse> listVersions(String platformId, UUID id,
                                                                    int page, int pageSize) {
        PromptResource resource = findForUpdate(platformId, id);
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        Page<PromptVersion> versions = versionRepository.findByPromptIdOrderByVersionDesc(
                resource.getId(), PageRequest.of(safePage - 1, safeSize));
        List<PromptVersionSummaryResponse> items = versions.getContent().stream()
                .map(version -> PromptVersionSummaryResponse.from(resource, version))
                .toList();
        return PageResponse.of(items, safePage, safeSize, versions.getTotalElements());
    }

    /** 查询单个 Prompt 版本的只读正文详情。 */
    @Transactional(readOnly = true)
    public PromptVersionDetailResponse getVersion(String platformId, UUID id, int version) {
        PromptResource resource = findForUpdate(platformId, id);
        PromptVersion promptVersion = versionRepository.findByPromptIdAndVersion(resource.getId(), version)
                .orElseThrow(() -> new PromptDomainException(ApiErrorCode.PROMPT_NOT_FOUND));
        return PromptVersionDetailResponse.from(resource, promptVersion);
    }

    /** 审核 Prompt。 */
    @Transactional
    public PromptResponse review(String platformId, UUID id, PromptReviewRequest request, String reviewer) {
        PromptResource resource = findForUpdate(platformId, id);
        ensureLockVersion(resource, request.lockVersion());
        if ("APPROVE".equalsIgnoreCase(request.decision())) {
            resource.approve(reviewer);
        } else if ("REJECT".equalsIgnoreCase(request.decision())) {
            resource.reject(request.comment());
        } else {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
        PromptResource saved = repository.saveAndFlush(resource);
        return responseFor(saved);
    }

    /** 启用或停用 Prompt。 */
    @Transactional
    public PromptResponse setEnabled(String platformId, UUID id, boolean enabled, long lockVersion) {
        PromptResource resource = findForUpdate(platformId, id);
        ensureLockVersion(resource, lockVersion);
        if (enabled) resource.enable(); else resource.disable();
        PromptResource saved = repository.saveAndFlush(resource);
        return responseFor(saved);
    }

    /** 公开发布或下架 Prompt。 */
    @Transactional
    public PromptResponse setPublication(String platformId, UUID id, boolean published, long lockVersion) {
        PromptResource resource = findForUpdate(platformId, id);
        ensureLockVersion(resource, lockVersion);
        if (published) resource.publish(); else resource.unpublish();
        PromptResource saved = repository.saveAndFlush(resource);
        return responseFor(saved);
    }

    /** 逻辑删除已停用且已下架的 Prompt，保留不可变版本与项目快照。 */
    @Transactional
    public void delete(String platformId, UUID id, long lockVersion) {
        PromptResource resource = findForUpdate(platformId, id);
        ensureLockVersion(resource, lockVersion);
        resource.delete();
        repository.saveAndFlush(resource);
    }

    private PromptResponse responseFor(PromptResource resource) {
        PromptVersion version = versionRepository.findByPromptIdAndVersion(
                        resource.getId(), resource.getCurrentVersion())
                .orElseThrow(() -> new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE));
        return PromptResponse.from(resource, version, objectMapper);
    }

    private PromptResource findForUpdate(String platformId, UUID id) {
        return repository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new PromptDomainException(ApiErrorCode.PROMPT_NOT_FOUND));
    }

    private void ensureLockVersion(PromptResource resource, long expected) {
        if (resource.getLockVersion() == null || resource.getLockVersion() != expected) {
            throw new PromptDomainException(ApiErrorCode.CONFLICT);
        }
    }

    private String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private String serializeTags(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(tags == null ? List.of() : tags);
        } catch (JsonProcessingException exception) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
    }

    private List<String> parseTags(String tagsJson) {
        try {
            return objectMapper.readValue(tagsJson, objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
