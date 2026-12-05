package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillName;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceSnapshot;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.web.SkillQuery;
import com.nexumcraft.platform.skill.web.SkillResponse;
import com.nexumcraft.platform.skill.web.SkillReviewTab;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import com.nexumcraft.platform.common.api.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Skill 资源领域服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Service
public class SkillResourceService {
    private static final int MAX_SKILL_NAME_LENGTH = 128;
    private static final int MAX_SKILL_DESCRIPTION_LENGTH = 500;
    private final SkillResourceRepository repository;
    private final SkillFileStorage storage;
    private final SkillPackageValidator packageValidator;

    /**
     * 创建 Skill 资源领域服务。
     *
     * @param repository Skill 资源持久化端口
     */
    public SkillResourceService(SkillResourceRepository repository) {
        this(repository, null, null);
    }

    /**
     * 创建带文件校验与存储端口的 Skill 资源服务。
     *
     * @param repository Skill 资源持久化端口
     * @param storage Skill 文件存储端口
     * @param packageValidator Skill 包校验器
     */
    @Autowired
    public SkillResourceService(SkillResourceRepository repository, SkillFileStorage storage,
                                SkillPackageValidator packageValidator) {
        this.repository = repository;
        this.storage = storage;
        this.packageValidator = packageValidator;
    }

    /**
     * 创建资源或替换同名未启用资源。
     *
     * @param platformId 平台标识
     * @param draft 包和元数据
     * @return 保存后的资源
     */
    public SkillResource createOrReplace(String platformId, SkillResourceDraft draft) {
        String normalizedName = new SkillName(draft.name()).normalized();
        return repository.findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName)
                .map(existing -> replace(existing, draft))
                .orElseGet(() -> repository.saveAndFlush(SkillResource.create(platformId, draft)));
    }

    /**
     * 校验、写入并持久化一个 Skill 包。
     *
     * @param platformId 平台标识
     * @param upload 上传命令
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource upload(String platformId, SkillUpload upload) {
        ensureUploadDependencies();
        SkillPackageInspection inspection;
        try (InputStream content = upload.openContent()) {
            inspection = packageValidator.inspect(content, upload.originalFilename());
        } catch (java.io.IOException exception) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        validateDerivedMetadata(inspection);
        String normalizedName = new SkillName(inspection.packageName()).normalized();
        Optional<SkillResource> existing = repository
                .findByPlatformIdAndNormalizedNameForUpdate(platformId, normalizedName);
        existing.ifPresent(this::ensureCanReplace);
        long version = existing.map(resource -> resource.getVersion() + 1L).orElse(1L);
        String token = existing.filter(resource -> resource.getId() != null)
                .map(resource -> String.valueOf(resource.getId()))
                .orElseGet(() -> UUID.randomUUID().toString());
        String objectKey = SkillObjectKeys.forResource(platformId, token, version);
        StoredSkillFile stored;
        try (InputStream content = upload.openContent()) {
            stored = storage.store(objectKey, content, upload.contentLength(), upload.contentType());
        } catch (java.io.IOException exception) {
            throw new SkillStorageException(exception);
        }
        return persistUploadedResource(platformId, existing, upload, inspection, stored);
    }

    /**
     * 按审核 Tab 分页查询 Skill 资源。
     *
     * @param platformId 平台标识
     * @param query 分页筛选
     * @return Skill 分页
     */
    @Transactional(readOnly = true)
    public PageResponse<SkillResponse> list(String platformId, SkillQuery query) {
        List<SkillReviewStatus> statuses = query.reviewStatus()
                == SkillReviewTab.PENDING
                ? List.of(SkillReviewStatus.PENDING)
                : List.of(SkillReviewStatus.APPROVED, SkillReviewStatus.REJECTED);
        String keyword = query.keyword() == null
                ? ""
                : query.keyword().toLowerCase(Locale.ROOT);
        Page<SkillResource> page = repository.search(
                platformId, statuses, keyword, PageRequest.of(query.page() - 1, query.pageSize()));
        List<SkillResponse> items = page.getContent().stream().map(SkillResponse::from).toList();
        return PageResponse.of(items, query.page(), query.pageSize(), page.getTotalElements());
    }

    /**
     * 打开 Skill 包内容。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @return 下载流
     */
    @Transactional(readOnly = true)
    public SkillFileDownload openContent(String platformId, Long id) {
        SkillResource resource = repository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        return storage.open(resource.getObjectKey());
    }

    /**
     * 审核通过资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @param reviewer 审核人
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource approve(String platformId, Long id, long expectedVersion, String reviewer) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.approve(reviewer);
        return repository.saveAndFlush(resource);
    }

    /**
     * 驳回资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @param comment 驳回原因
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource reject(String platformId, Long id, long expectedVersion, String comment) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.reject(comment);
        return repository.saveAndFlush(resource);
    }

    /**
     * 启用资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource enable(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.enable();
        return repository.saveAndFlush(resource);
    }

    /**
     * 发布资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource publish(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.publish();
        return repository.saveAndFlush(resource);
    }

    /**
     * 下架资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource unpublish(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.unpublish();
        return repository.saveAndFlush(resource);
    }

    /**
     * 停用资源并自动下架。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     * @return 保存后的资源
     */
    @Transactional
    public SkillResource disable(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.disable();
        return repository.saveAndFlush(resource);
    }

    /**
     * 删除已停用且已下架的资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     */
    @Transactional
    public void delete(String platformId, Long id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.ensureDeletable();
        storage.delete(resource.getObjectKey());
        repository.delete(resource);
        repository.flush();
    }

    private SkillResource replace(SkillResource existing, SkillResourceDraft draft) {
        existing.replace(draft);
        return repository.saveAndFlush(existing);
    }

    private SkillResource persistUploadedResource(String platformId, Optional<SkillResource> existing,
                                                  SkillUpload upload, SkillPackageInspection inspection,
                                                  StoredSkillFile stored) {
        String objectKey = stored.objectKey();
        try {
            SkillResourceDraft draft = new SkillResourceDraft(
                    inspection.packageName(), inspection.description(), "[]", upload.originalFilename(),
                    stored.objectKey(), upload.contentType(), stored.contentLength(), stored.sha256());
            if (existing.isEmpty()) {
                return repository.saveAndFlush(SkillResource.create(platformId, draft));
            }
            SkillResource resource = existing.orElseThrow();
            SkillResourceSnapshot snapshot = resource.snapshot();
            try {
                resource.replace(draft);
                SkillResource saved = repository.saveAndFlush(resource);
                storage.delete(snapshot.draft().objectKey());
                return saved;
            } catch (RuntimeException exception) {
                resource.restore(snapshot);
                throw exception;
            }
        } catch (RuntimeException exception) {
            deleteAfterFailure(objectKey, exception);
            throw exception;
        }
    }

    private void ensureCanReplace(SkillResource resource) {
        if (resource.isEnabled()) {
            throw new SkillDomainException(SkillErrorCode.ENABLED_NAME_CONFLICT);
        }
    }

    private void ensureUploadDependencies() {
        if (storage == null || packageValidator == null) {
            throw new IllegalStateException("skill upload dependencies are not configured");
        }
    }

    private void validateDerivedMetadata(SkillPackageInspection inspection) {
        if (inspection.packageName().length() > MAX_SKILL_NAME_LENGTH
                || inspection.description().length() > MAX_SKILL_DESCRIPTION_LENGTH) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
    }

    private void deleteAfterFailure(String objectKey, RuntimeException original) {
        try {
            storage.delete(objectKey);
        } catch (RuntimeException cleanupFailure) {
            original.addSuppressed(cleanupFailure);
        }
    }

    private SkillResource findForUpdate(String platformId, Long id) {
        return repository.findByPlatformIdAndIdForUpdate(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
    }
}
