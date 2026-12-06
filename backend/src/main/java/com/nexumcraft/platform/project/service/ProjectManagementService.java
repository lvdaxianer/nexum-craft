package com.nexumcraft.platform.project.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.web.ModelSummary;
import com.nexumcraft.platform.project.web.ProjectRequest;
import com.nexumcraft.platform.project.web.ProjectResponse;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 项目管理事务服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Service
public class ProjectManagementService {
    private static final String PROJECT_CREATED = "PROJECT_CREATED";
    private static final String PROJECT_UPDATED = "PROJECT_UPDATED";
    private static final String PROJECT_DELETED = "PROJECT_DELETED";

    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final ModelConfigurationRepository modelRepository;
    private final ProjectAuditService auditService;

    public ProjectManagementService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            ModelConfigurationRepository modelRepository,
            ProjectAuditService auditService) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.modelRepository = modelRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(AuthenticatedUser actor) {
        return projectRepository.findByPlatformIdOrderByIdDesc(platformId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthenticatedUser actor, UUID id) {
        return toResponse(findProject(actor, id));
    }

    @Transactional
    public ProjectResponse create(AuthenticatedUser actor, ProjectRequest request) {
        new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        String name = request.name().trim();
        ensureUniqueName(null, name);
        ModelPair models = validateModels(request.textModelId(), request.multimodalModelId());
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                platformId(), name, request.description().trim(), request.scenario(), request.type(),
                request.source().trim(),
                models.text().getId(), models.multimodal().getId()));
        auditService.record(actor, PROJECT_CREATED, project.getId(),
                "textModelId=" + models.text().getId() + ",multimodalModelId=" + models.multimodal().getId());
        return toResponse(project, models);
    }

    @Transactional
    public ProjectResponse update(AuthenticatedUser actor, UUID id, ProjectRequest request) {
        ProjectConfiguration project = findProject(actor, id);
        String name = request.name().trim();
        ensureUniqueName(id, name);
        ModelPair models = validateModels(request.textModelId(), request.multimodalModelId());
        project.updateFields(
                name, request.description().trim(), request.scenario(), request.type(),
                request.source().trim(), models.text().getId(), models.multimodal().getId());
        ProjectConfiguration saved = projectRepository.saveAndFlush(project);
        auditService.record(actor, PROJECT_UPDATED, id,
                "textModelId=" + models.text().getId() + ",multimodalModelId=" + models.multimodal().getId());
        return toResponse(saved, models);
    }

    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        ProjectConfiguration project = findProject(actor, id);
        projectRepository.delete(project);
        auditService.record(actor, PROJECT_DELETED, id, "project=" + project.getName());
    }

    private ProjectResponse toResponse(ProjectConfiguration project) {
        ModelConfiguration text = findModel(project.getTextModelId());
        ModelConfiguration multimodal = findModel(project.getMultimodalModelId());
        return ProjectResponse.from(project, ModelSummary.from(text), ModelSummary.from(multimodal));
    }

    private ProjectResponse toResponse(ProjectConfiguration project, ModelPair models) {
        return ProjectResponse.from(
                project, ModelSummary.from(models.text()), ModelSummary.from(models.multimodal()));
    }

    private ProjectConfiguration findProject(AuthenticatedUser actor, UUID id) {
        return projectRepository.findByPlatformIdAndId(platformId(), id)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private ModelConfiguration findModel(UUID id) {
        return modelRepository.findByPlatformIdAndId(platformId(), id)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private void ensureUniqueName(UUID currentId, String name) {
        projectRepository.findByPlatformIdAndNameIgnoreCase(platformId(), name)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new ProjectException(ApiErrorCode.CONFLICT, Map.of("field", "name"));
                });
    }

    private ModelPair validateModels(UUID textModelId, UUID multimodalModelId) {
        ModelConfiguration text = findModel(textModelId);
        ModelConfiguration multimodal = findModel(multimodalModelId);
        if (text.getType() != ModelType.TEXT_GENERATION
                || multimodal.getType() != ModelType.MULTIMODAL
                || !text.isEnabled() || !multimodal.isEnabled()) {
            throw new ProjectException(ApiErrorCode.PROJECT_MODEL_INVALID);
        }
        return new ModelPair(text, multimodal);
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private record ModelPair(ModelConfiguration text, ModelConfiguration multimodal) {
    }
}
