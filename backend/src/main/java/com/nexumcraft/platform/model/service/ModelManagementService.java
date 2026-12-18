package com.nexumcraft.platform.model.service;

import java.util.UUID;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.model.web.ModelEnabledRequest;
import com.nexumcraft.platform.model.web.ModelQuery;
import com.nexumcraft.platform.model.web.ModelRequest;
import com.nexumcraft.platform.model.web.ModelResponse;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 平台模型管理事务服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Service
public class ModelManagementService {
    private static final String MODEL_CREATED = "MODEL_CREATED";
    private static final String MODEL_UPDATED = "MODEL_UPDATED";
    private static final String MODEL_DELETED = "MODEL_DELETED";
    private static final String MODEL_STATUS_CHANGED = "MODEL_STATUS_CHANGED";
    private static final String MODEL_PROBED = "MODEL_PROBED";
    private static final String SUCCESS = "SUCCESS";
    private static final String FAILURE = "FAILURE";
    private final PlatformProperties platformProperties;
    private final ModelConfigurationRepository repository;
    private final ModelAuditService auditService;
    private final ObjectMapper objectMapper;
    private final ModelCredentialCipher credentialCipher;
    private final ModelProbeService probeService;
    private final ProjectRepository projectRepository;
    private final TransactionTemplate transactionTemplate;

    /**
     * 创建模型管理服务。
     *
     * @param platformProperties 平台配置
     * @param repository 模型仓储
     * @param auditService 审计服务
     * @param objectMapper JSON 转换器
     */
    public ModelManagementService(
            PlatformProperties platformProperties,
            ModelConfigurationRepository repository,
            ModelAuditService auditService,
            ObjectMapper objectMapper,
            ModelCredentialCipher credentialCipher,
            ModelProbeService probeService,
            ProjectRepository projectRepository,
            PlatformTransactionManager transactionManager) {
        this.platformProperties = platformProperties;
        this.repository = repository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.credentialCipher = credentialCipher;
        this.probeService = probeService;
        this.projectRepository = projectRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    /**
     * 分页查询平台模型。
     *
     * @param query 筛选参数
     * @return 模型分页
     */
    @Transactional(readOnly = true)
    public PageResponse<ModelResponse> list(ModelQuery query) {
        String keyword = query.keyword() == null ? "" : query.keyword();
        Page<ModelConfiguration> page = repository.search(
                platformId(), keyword, query.type(), query.enabled(),
                PageRequest.of(query.page() - 1, query.pageSize()));
        List<ModelResponse> items = page.getContent().stream().map(this::toResponse).toList();
        return PageResponse.of(items, query.page(), query.pageSize(), page.getTotalElements());
    }

    /**
     * 创建模型。
     *
     * @param actor 操作者
     * @param request 创建请求
     * @return 模型摘要
     */
    public ModelResponse create(AuthenticatedUser actor, ModelRequest request) {
        ModelConfigurationDraft draft = draft(request);
        ensureUniqueModel(actor, draft.model(), null, MODEL_CREATED);
        String encryptedApiKey = encryptApiKey(draft.apiKey());
        ModelProbeResult probe = probeService.probe(draft.accessUrl(), draft.model(), encryptedApiKey);
        ensureProbeSuccess(actor, probe, MODEL_CREATED);
        return transactionTemplate.execute(status -> {
            ensureUniqueModel(actor, draft.model(), null, MODEL_CREATED);
            ModelConfiguration model = newModel(draft, encryptedApiKey);
            applyProbe(model, probe);
            ModelConfiguration saved = repository.saveAndFlush(model);
            auditSuccess(actor, MODEL_CREATED, saved.getId(),
                    "model=" + draft.model() + ",probeLatencyMs=" + probe.latencyMs());
            return toResponse(saved);
        });
    }

    /**
     * 编辑模型。
     *
     * @param actor 操作者
     * @param id 模型主键
     * @param request 编辑请求
     * @return 模型摘要
     */
    public ModelResponse update(AuthenticatedUser actor, UUID id, ModelRequest request) {
        ModelConfiguration current = findModel(actor, id, MODEL_UPDATED);
        ModelConfigurationDraft draft = draft(request);
        ensureUniqueModel(actor, draft.model(), id, MODEL_UPDATED);
        String encryptedApiKey = draft.apiKey().isBlank()
                ? current.getApiKeyCiphertext() : encryptApiKey(draft.apiKey());
        ModelProbeResult probe = probeService.probe(draft.accessUrl(), draft.model(), encryptedApiKey);
        ensureProbeSuccess(actor, probe, MODEL_UPDATED);
        return transactionTemplate.execute(status -> {
            ModelConfiguration currentForUpdate = findModel(actor, id, MODEL_UPDATED);
            ensureUniqueModel(actor, draft.model(), id, MODEL_UPDATED);
            String apiKeyCiphertext = draft.apiKey().isBlank()
                    ? currentForUpdate.getApiKeyCiphertext() : encryptedApiKey;
            currentForUpdate.update(draft, serialize(draft.capabilities()), apiKeyCiphertext);
            applyProbe(currentForUpdate, probe);
            ModelConfiguration saved = repository.saveAndFlush(currentForUpdate);
            auditSuccess(actor, MODEL_UPDATED, id,
                    "model=" + draft.model() + ",probeLatencyMs=" + probe.latencyMs());
            return toResponse(saved);
        });
    }

    /**
     * 删除模型。
     *
     * @param actor 操作者
     * @param id 模型主键
     */
    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        ModelConfiguration model = findModel(actor, id, MODEL_DELETED);
        if (projectRepository.existsByPlatformIdAndModelId(platformId(), id)) {
            throw failure(actor, MODEL_DELETED, id, ApiErrorCode.CONFLICT);
        }
        repository.delete(model);
        auditSuccess(actor, MODEL_DELETED, id, "model=" + model.getModel());
    }

    /**
     * 切换模型启用状态。
     *
     * @param actor 操作者
     * @param id 模型主键
     * @param request 启停请求
     * @return 模型摘要
     */
    @Transactional
    public ModelResponse setEnabled(
            AuthenticatedUser actor, UUID id, ModelEnabledRequest request) {
        ModelConfiguration model = findModel(actor, id, MODEL_STATUS_CHANGED);
        model.changeEnabled(request.enabled());
        ModelConfiguration saved = repository.saveAndFlush(model);
        auditSuccess(actor, MODEL_STATUS_CHANGED, id, "enabled=" + request.enabled());
        return toResponse(saved);
    }

    /**
     * 探测模型连接并持久化最后一次结果。
     *
     * @param actor 操作者
     * @param id 模型主键
     * @return 带探测耗时的模型摘要
     */
    @Transactional
    public ModelResponse probe(AuthenticatedUser actor, UUID id) {
        ModelConfiguration model = findModel(actor, id, MODEL_PROBED);
        ModelProbeResult result = probeService.probe(model);
        model.updateProbe(result.status(), result.latencyMs(), result.checkedAt(),
                result.message(), serialize(result.capabilities()));
        ModelConfiguration saved = repository.saveAndFlush(model);
        auditSuccess(actor, MODEL_PROBED, id,
                "status=" + result.status() + ",latencyMs=" + result.latencyMs());
        return toResponse(saved);
    }

    /**
     * 将请求转换为领域值对象。
     *
     * @param request 模型请求
     * @return 领域写入值
     */
    private ModelConfigurationDraft draft(ModelRequest request) {
        return new ModelConfigurationDraft(
                request.name().trim(), request.provider(), request.model().trim(),
                request.type(), request.contextWindow(), request.maxOutputTokens(), request.capabilities(),
                request.description().trim(), request.enabled(),
                request.accessUrl().trim(), request.apiKey());
    }

    /**
     * 创建模型实体。
     *
     * @param draft 领域写入值
     * @return 新实体
     */
    private ModelConfiguration newModel(ModelConfigurationDraft draft, String encryptedApiKey) {
        return new ModelConfiguration(platformId(), draft, serialize(draft.capabilities()), encryptedApiKey);
    }

    private String encryptApiKey(String apiKey) {
        return apiKey.isBlank() ? null : credentialCipher.encrypt(apiKey);
    }

    private void ensureProbeSuccess(
            AuthenticatedUser actor, ModelProbeResult result, String action) {
        if (result.status() == ModelProbeStatus.SUCCESS) {
            return;
        }
        auditService.record(actor, new ModelAuditEntry(
                action, null, FAILURE, "probeStatus=" + result.status().value()
                        + ",latencyMs=" + result.latencyMs()));
        throw new ModelException(
                ApiErrorCode.MODEL_PROBE_FAILED,
                result.message(),
                Map.of("probeStatus", result.status().value(),
                        "probeLatencyMs", result.latencyMs(), "probeMessage", result.message()));
    }

    private void applyProbe(ModelConfiguration model, ModelProbeResult result) {
        model.updateProbe(result.status(), result.latencyMs(), result.checkedAt(),
                result.message(), serialize(result.capabilities()));
    }

    /**
     * 查找当前平台模型，不允许跨平台访问。
     *
     * @param actor 操作者
     * @param id 模型主键
     * @param action 操作编码
     * @return 模型实体
     */
    private ModelConfiguration findModel(AuthenticatedUser actor, UUID id, String action) {
        return repository.findByPlatformIdAndId(platformId(), id)
                .orElseThrow(() -> failure(actor, action, id, ApiErrorCode.NOT_FOUND));
    }

    /**
     * 校验模型标识在当前平台唯一。
     *
     * @param actor 操作者
     * @param model 模型标识
     * @param currentId 当前模型主键
     * @param action 操作编码
     */
    private void ensureUniqueModel(
            AuthenticatedUser actor, String model, UUID currentId, String action) {
        repository.findByPlatformIdAndModelIgnoreCase(platformId(), model)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> { throw failure(actor, action, existing.getId(), ApiErrorCode.CONFLICT); });
    }

    /**
     * 构建业务失败异常并记录独立事务审计。
     *
     * @param actor 操作者
     * @param action 操作编码
     * @param targetId 目标主键
     * @param errorCode 错误码
     * @return 不会正常返回的业务异常
     */
    private ModelException failure(
            AuthenticatedUser actor, String action, UUID targetId, ApiErrorCode errorCode) {
        auditService.record(actor, new ModelAuditEntry(action, targetId, FAILURE, errorCode.code()));
        return new ModelException(errorCode);
    }

    /**
     * 记录成功审计。
     *
     * @param actor 操作者
     * @param action 操作编码
     * @param targetId 目标主键
     * @param details 脱敏详情
     */
    private void auditSuccess(
            AuthenticatedUser actor, String action, UUID targetId, String details) {
        auditService.record(actor, new ModelAuditEntry(action, targetId, SUCCESS, details));
    }

    /**
     * 转换模型响应。
     *
     * @param model 模型实体
     * @return 安全模型响应
     */
    private ModelResponse toResponse(ModelConfiguration model) {
        List<ModelCapability> probedCapabilities = model.getProbedCapabilitiesJson() == null
                ? List.of() : deserialize(model.getProbedCapabilitiesJson());
        String masked = model.getApiKeyCiphertext() == null
                ? "" : credentialCipher.mask(model.getApiKeyCiphertext());
        return ModelResponse.from(model, deserialize(model.getCapabilitiesJson()), masked, probedCapabilities);
    }

    /**
     * 序列化能力标签。
     *
     * @param capabilities 能力标签
     * @return JSON 文本
     */
    private String serialize(List<ModelCapability> capabilities) {
        try {
            return objectMapper.writeValueAsString(capabilities);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("模型能力序列化失败", exception);
        }
    }

    /**
     * 反序列化能力标签。
     *
     * @param capabilitiesJson JSON 文本
     * @return 能力标签
     */
    private List<ModelCapability> deserialize(String capabilitiesJson) {
        try {
            return objectMapper.readValue(capabilitiesJson, new TypeReference<>() { });
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("模型能力数据损坏", exception);
        }
    }

    /**
     * 返回当前平台标识。
     *
     * @return 平台标识
     */
    private String platformId() {
        return platformProperties.getPlatformId();
    }
}
