package com.nexumcraft.platform.project.material.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialVersion;
import com.nexumcraft.platform.project.material.repository.ProjectMaterialRepository;
import com.nexumcraft.platform.project.material.repository.ProjectMaterialVersionRepository;
import com.nexumcraft.platform.project.material.web.ProjectMaterialCreateRequest;
import com.nexumcraft.platform.project.material.web.ProjectMaterialRequest;
import com.nexumcraft.platform.project.material.web.ProjectMaterialResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSearchResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSummaryResponse;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.service.ProjectException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 项目资料事务服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@Service
public class ProjectMaterialService {
    private final ProjectMaterialRepository repository;
    private final ProjectMaterialVersionRepository versionRepository;
    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    /** 创建项目资料服务。 */
    public ProjectMaterialService(ProjectMaterialRepository repository,
                                  ProjectMaterialVersionRepository versionRepository,
                                  ProjectRepository projectRepository,
                                  ObjectMapper objectMapper) {
        this.repository = repository;
        this.versionRepository = versionRepository;
        this.projectRepository = projectRepository;
        this.objectMapper = objectMapper;
    }

    /** 分页查询项目资料。 */
    @Transactional(readOnly = true)
    public PageResponse<ProjectMaterialSummaryResponse> list(AuthenticatedUser actor, UUID projectId,
                                                              String keyword, boolean includeDeprecated,
                                                              int page, int pageSize) {
        return list(actor, projectId, keyword, includeDeprecated, null, null, page, pageSize);
    }

    /** 按关键字、废弃状态、分组和资料类型分页查询项目资料。 */
    @Transactional(readOnly = true)
    public PageResponse<ProjectMaterialSummaryResponse> list(AuthenticatedUser actor, UUID projectId,
                                                              String keyword, boolean includeDeprecated,
                                                              String groupName, String kind,
                                                              int page, int pageSize) {
        findVisibleProject(actor, projectId);
        String normalizedKind = normalizeKind(kind);
        String normalizedGroup = normalizeGroup(groupName);
        Pageable pageable = pageable(page, pageSize);
        ProjectMaterialStatus status = includeDeprecated ? null : ProjectMaterialStatus.ACTIVE;
        Page<ProjectMaterial> materials = repository.searchFiltered(actor.platformId(), projectId, status,
                normalizeKeyword(keyword), normalizedGroup, normalizedKind, pageable);
        List<ProjectMaterialSummaryResponse> items = materials.getContent().stream()
                .map(material -> ProjectMaterialSummaryResponse.from(material, parseTags(material.getTagsJson())))
                .toList();
        return PageResponse.of(items, pageable.getPageNumber() + 1, pageable.getPageSize(),
                materials.getTotalElements());
    }

    private String normalizeKind(String kind) {
        String value = kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("all")) return "";
        if (java.util.Set.of("markdown", "pdf", "word", "excel", "image").contains(value)) return value;
        throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
    }

    /** 读取项目资料详情。 */
    @Transactional(readOnly = true)
    public ProjectMaterialResponse get(AuthenticatedUser actor, UUID projectId, UUID materialId) {
        findVisibleProject(actor, projectId);
        return toResponse(findMaterial(actor.platformId(), projectId, materialId));
    }

    /** 创建 Markdown 项目资料。 */
    @Transactional
    public ProjectMaterialResponse create(AuthenticatedUser actor, UUID projectId,
                                          ProjectMaterialCreateRequest request) {
        ProjectConfiguration project = findWritableProject(actor, projectId);
        String title = request.title().trim();
        String groupName = normalizeGroup(request.groupName());
        ensureTitleAvailable(actor.platformId(), project.getId(), groupName, title, null);
        ProjectMaterial material = ProjectMaterial.create(actor.platformId(), project.getId(),
                title, request.content());
        material.moveTo(groupName);
        material.setTagsJson(serializeTags(request.tags()));
        material.setAiSearchable(request.aiSearchable());
        ProjectMaterial saved = repository.saveAndFlush(material);
        versionRepository.saveAndFlush(ProjectMaterialVersion.create(actor.platformId(), saved.getId(),
                saved.getCurrentVersion(), saved.getTitle(), saved.getContent()));
        return toResponse(saved);
    }

    /** 保存上传的资料文件；文本文件保留正文以支持在线编辑，二进制文件仅作为附件下载。 */
    @Transactional
    public ProjectMaterialResponse upload(AuthenticatedUser actor, UUID projectId,
                                          String filename, String contentType, byte[] bytes,
                                          String groupName, List<String> tags) {
        if (filename == null || filename.isBlank() || bytes == null || bytes.length == 0) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_UPLOAD_INVALID);
        }
        ProjectConfiguration project = findWritableProject(actor, projectId);
        String title = stripExtension(filename);
        String normalizedGroup = normalizeGroup(groupName);
        ensureTitleAvailable(actor.platformId(), project.getId(), normalizedGroup, title, null);
        String normalizedContent = isTextContent(filename, contentType)
                ? new String(bytes, java.nio.charset.StandardCharsets.UTF_8) : "";
        ProjectMaterial material = ProjectMaterial.create(actor.platformId(), project.getId(),
                title, normalizedContent);
        material.moveTo(normalizedGroup);
        material.setTagsJson(serializeTags(tags));
        material.setAiSearchable(true);
        material.attachFile(filename, contentType, bytes);
        ProjectMaterial saved = repository.saveAndFlush(material);
        versionRepository.saveAndFlush(ProjectMaterialVersion.create(actor.platformId(), saved.getId(),
                saved.getCurrentVersion(), saved.getTitle(), saved.getContent()));
        return toResponse(saved);
    }

    /** 返回资料下载内容和响应头元数据。 */
    @Transactional(readOnly = true)
    public ProjectMaterialDownload download(AuthenticatedUser actor, UUID projectId, UUID materialId) {
        findVisibleProject(actor, projectId);
        ProjectMaterial material = findMaterial(actor.platformId(), projectId, materialId);
        String filename = material.getOriginalFilename() == null || material.getOriginalFilename().isBlank()
                ? material.getTitle() + ".md" : material.getOriginalFilename();
        String contentType = material.getContentType() == null || material.getContentType().isBlank()
                ? "text/markdown;charset=UTF-8" : material.getContentType();
        return new ProjectMaterialDownload(filename, contentType, material.downloadContent());
    }

    /** 更新 Markdown 项目资料并检查乐观版本。 */
    @Transactional
    public ProjectMaterialResponse update(AuthenticatedUser actor, UUID projectId, UUID materialId,
                                          ProjectMaterialRequest request) {
        findWritableProject(actor, projectId);
        ProjectMaterial material = findMaterial(actor.platformId(), projectId, materialId);
        ensureVersion(material, request.version());
        String title = request.title().trim();
        String groupName = normalizeGroup(request.groupName());
        ensureTitleAvailable(actor.platformId(), projectId, groupName, title, materialId);
        material.update(title, request.content());
        material.moveTo(groupName);
        material.setTagsJson(serializeTags(request.tags()));
        material.setAiSearchable(request.aiSearchable());
        ProjectMaterial saved = repository.saveAndFlush(material);
        versionRepository.saveAndFlush(ProjectMaterialVersion.create(actor.platformId(), saved.getId(),
                saved.getCurrentVersion(), saved.getTitle(), saved.getContent()));
        return toResponse(saved);
    }

    /** 废弃资料。 */
    @Transactional
    public ProjectMaterialResponse deprecate(AuthenticatedUser actor, UUID projectId, UUID materialId,
                                             long version) {
        findWritableProject(actor, projectId);
        ProjectMaterial material = findMaterial(actor.platformId(), projectId, materialId);
        ensureVersion(material, version);
        material.deprecate();
        return toResponse(repository.saveAndFlush(material));
    }

    /** 恢复资料。 */
    @Transactional
    public ProjectMaterialResponse restore(AuthenticatedUser actor, UUID projectId, UUID materialId,
                                           long version) {
        findWritableProject(actor, projectId);
        ProjectMaterial material = findMaterial(actor.platformId(), projectId, materialId);
        ensureVersion(material, version);
        material.restore();
        return toResponse(repository.saveAndFlush(material));
    }

    /** 搜索 AI 可读取的项目资料。 */
    @Transactional(readOnly = true)
    public PageResponse<ProjectMaterialSearchResponse> searchForAi(AuthenticatedUser actor,
                                                                    UUID projectId, String keyword,
                                                                    String groupName, List<String> tags,
                                                                    int page, int pageSize) {
        findVisibleProject(actor, projectId);
        Pageable pageable = pageable(page, pageSize);
        Page<ProjectMaterial> materials = repository.findAll(aiSearchSpecification(
                actor.platformId(), projectId, normalizeKeyword(keyword), normalizeGroup(groupName), tags), pageable);
        List<ProjectMaterialSearchResponse> matches = materials.getContent().stream()
                .map(material -> ProjectMaterialSearchResponse.from(material,
                        parseTags(material.getTagsJson()), snippet(material, keyword)))
                .toList();
        return PageResponse.of(matches, pageable.getPageNumber() + 1, pageable.getPageSize(),
                materials.getTotalElements());
    }

    /** 读取 AI 搜索结果对应的正常资料正文。 */
    @Transactional(readOnly = true)
    public ProjectMaterialResponse readForAi(AuthenticatedUser actor, UUID projectId, UUID materialId) {
        findVisibleProject(actor, projectId);
        ProjectMaterial material = findMaterial(actor.platformId(), projectId, materialId);
        if (material.getStatus() != ProjectMaterialStatus.ACTIVE || !material.isAiSearchable()) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_INVALID_STATE);
        }
        return toResponse(material);
    }

    /** 读取指定项目范围内的资料。 */
    private ProjectMaterial findMaterial(String platformId, UUID projectId, UUID materialId) {
        return repository.findByPlatformIdAndProjectIdAndId(platformId, projectId, materialId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    /** 解析当前操作者可见的项目。 */
    private ProjectConfiguration findVisibleProject(AuthenticatedUser actor, UUID projectId) {
        return (actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), projectId)
                : projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                        actor.platformId(), actor.id(), projectId))
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    /** 解析可写项目并拒绝归档项目写操作。 */
    private ProjectConfiguration findWritableProject(AuthenticatedUser actor, UUID projectId) {
        ProjectConfiguration project = findVisibleProject(actor, projectId);
        if (project.isArchived()) throw new ProjectException(ApiErrorCode.PROJECT_ARCHIVED);
        return project;
    }

    /** 校验同一项目分组内的资料标题唯一性。 */
    private void ensureTitleAvailable(String platformId, UUID projectId, String groupName,
                                      String title, UUID excludedId) {
        if (repository.existsTitleConflict(platformId, projectId, groupName, title.trim(), excludedId)) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_TITLE_CONFLICT,
                    java.util.Map.of("field", "title"));
        }
    }

    /** 校验资料的乐观锁版本。 */
    private void ensureVersion(ProjectMaterial material, long expected) {
        if (material.getLockVersion() == null || material.getLockVersion() != expected) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_VERSION_CONFLICT,
                    java.util.Map.of("currentVersion", material.getLockVersion()));
        }
    }

    /** 构造有上限的稳定分页参数。 */
    private Pageable pageable(int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        return PageRequest.of(safePage - 1, safeSize,
                Sort.by(Sort.Direction.DESC, "updatedAt").and(Sort.by(Sort.Direction.DESC, "id")));
    }

    /** 规范化搜索关键词。 */
    private String normalizeKeyword(String keyword) {
        return keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
    }

    /** 规范化资料分组名称。 */
    private String normalizeGroup(String groupName) {
        if (groupName == null || groupName.isBlank()) return null;
        if (groupName.trim().length() > 128) {
            throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
        }
        return groupName.trim();
    }

    /** 构造 AI 搜索条件，确保可见性、分组和标签过滤都在数据库分页前完成。 */
    private Specification<ProjectMaterial> aiSearchSpecification(
            String platformId, UUID projectId, String keyword, String groupName, List<String> tags) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new java.util.ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("platformId"), platformId));
            predicates.add(criteriaBuilder.equal(root.get("projectId"), projectId));
            predicates.add(criteriaBuilder.equal(root.get("status"), ProjectMaterialStatus.ACTIVE));
            predicates.add(criteriaBuilder.isTrue(root.get("aiSearchable")));
            if (!keyword.isEmpty()) {
                String pattern = "%" + keyword + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("title")), pattern),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("content")), pattern),
                        criteriaBuilder.like(criteriaBuilder.lower(
                                criteriaBuilder.coalesce(root.get("groupName"), "")), pattern),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("tagsJson")), pattern)));
            }
            if (groupName != null && !groupName.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("groupName"), groupName));
            }
            if (tags != null) {
                for (String tag : tags.stream().filter(tag -> tag != null && !tag.isBlank()).toList()) {
                    String escaped = tag.trim().replace("\\", "\\\\")
                            .replace("%", "\\%").replace("_", "\\_");
                    predicates.add(criteriaBuilder.like(root.get("tagsJson"),
                            "%\"" + escaped + "\"%", '\\'));
                }
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String stripExtension(String filename) {
        String value = filename.trim();
        int dot = value.lastIndexOf('.');
        return dot > 0 ? value.substring(0, dot) : value;
    }

    private boolean isTextContent(String filename, String contentType) {
        String lowerName = filename.toLowerCase(Locale.ROOT);
        return lowerName.endsWith(".md") || lowerName.endsWith(".markdown") || lowerName.endsWith(".txt")
                || (contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("text/"));
    }

    /** 将标签列表序列化为存储格式。 */
    private String serializeTags(List<String> tags) {
        try {
            return objectMapper.writeValueAsString(tags == null ? List.of() : tags);
        } catch (JsonProcessingException exception) {
            throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    /** 解析资料标签，损坏数据按空标签降级。 */
    private List<String> parseTags(String tagsJson) {
        try {
            return objectMapper.readValue(tagsJson, objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    /** 根据关键词生成有限长度的正文摘要。 */
    private String snippet(ProjectMaterial material, String keyword) {
        String content = material.getContent().replaceAll("\\s+", " ").trim();
        if (keyword == null || keyword.isBlank()) return content.substring(0, Math.min(content.length(), 160));
        int index = content.toLowerCase(Locale.ROOT).indexOf(keyword.trim().toLowerCase(Locale.ROOT));
        if (index < 0) return content.substring(0, Math.min(content.length(), 160));
        int start = Math.max(0, index - 60);
        int end = Math.min(content.length(), index + keyword.trim().length() + 100);
        return (start > 0 ? "…" : "") + content.substring(start, end) + (end < content.length() ? "…" : "");
    }

    /** 将资料实体转换为详情响应。 */
    private ProjectMaterialResponse toResponse(ProjectMaterial material) {
        return ProjectMaterialResponse.from(material, parseTags(material.getTagsJson()));
    }
}
