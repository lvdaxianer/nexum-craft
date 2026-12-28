package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillName;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import com.nexumcraft.platform.skill.web.SkillQuery;
import com.nexumcraft.platform.skill.web.SkillResponse;
import com.nexumcraft.platform.skill.web.SkillReviewTab;
import com.nexumcraft.platform.skill.web.SkillVersionResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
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
    private final SkillResourceVersionRepository versionRepository;
    private final SkillGlobalReferenceService globalReferenceService;
    private final PersonalSkillVersionService personalSkillVersionService;

    /**
     * 创建 Skill 资源领域服务。
     *
     * @param repository Skill 资源持久化端口
     */
    public SkillResourceService(SkillResourceRepository repository) {
        this(repository, null, null, null, null, null);
    }

    /**
     * 创建带文件校验与存储端口的 Skill 资源服务。
     *
     * @param repository Skill 资源持久化端口
     * @param storage Skill 文件存储端口
     * @param packageValidator Skill 包校验器
     * @param versionRepository Skill 版本持久化端口
     */
    public SkillResourceService(SkillResourceRepository repository, SkillFileStorage storage,
                                SkillPackageValidator packageValidator,
                                SkillResourceVersionRepository versionRepository) {
        this(repository, storage, packageValidator, versionRepository, null, null);
    }

    /**
     * 创建带 Runtime 全局引用编排端口的 Skill 资源服务。
     */
    @Autowired
    public SkillResourceService(SkillResourceRepository repository, SkillFileStorage storage,
                                SkillPackageValidator packageValidator,
                                SkillResourceVersionRepository versionRepository,
                                SkillGlobalReferenceService globalReferenceService) {
        this(repository, storage, packageValidator, versionRepository, globalReferenceService, null);
    }

    /** 创建完整的 Skill 资源服务。 */
    public SkillResourceService(SkillResourceRepository repository, SkillFileStorage storage,
                                SkillPackageValidator packageValidator,
                                SkillResourceVersionRepository versionRepository,
                                SkillGlobalReferenceService globalReferenceService,
                                PersonalSkillVersionService personalSkillVersionService) {
        this.repository = repository;
        this.storage = storage;
        this.packageValidator = packageValidator;
        this.versionRepository = versionRepository;
        this.globalReferenceService = globalReferenceService;
        this.personalSkillVersionService = personalSkillVersionService;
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
        return uploadBatch(platformId, upload).getFirst();
    }

    /**
     * 校验、写入并持久化一个或多个 Skill 包。
     *
     * @param platformId 平台标识
     * @param upload 上传命令
     * @return 保存后的资源列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-19
     */
    @Transactional
    public List<SkillResource> uploadBatch(String platformId, SkillUpload upload) {
        return uploadBatch(platformId, null, upload);
    }

    /**
     * 校验、写入并持久化个人 Skill 包，个人版本直接可用。
     *
     * @param platformId 平台标识
     * @param ownerId 个人资源所有者
     * @param upload 上传命令
     * @return 保存后的个人资源列表
     */
    @Transactional
    public List<SkillResource> uploadPersonal(String platformId, UUID ownerId, SkillUpload upload) {
        if (ownerId == null) throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        return uploadBatch(platformId, ownerId, upload);
    }

    private List<SkillResource> uploadBatch(String platformId, UUID ownerId, SkillUpload upload) {
        ensureUploadDependencies();
        SkillPackageInspection inspection = inspect(upload);
        List<UploadPlan> plans = planUploads(platformId, ownerId, inspection);
        List<String> storedKeys = new java.util.ArrayList<>();
        try {
            storePlans(upload, plans, storedKeys);
            plans.forEach(plan -> plan.existing().ifPresent(this::cancelGlobalIfReferenced));
            List<SkillResource> saved = plans.stream().map(plan -> persistUploadedResource(
                    platformId, ownerId, plan.existing(), upload, plan.skillPackage(),
                    plan.stored(), plan.version())).toList();
            if (ownerId != null && !saved.isEmpty() && personalSkillVersionService != null) {
                personalSkillVersionService.increment(platformId, ownerId);
            }
            return saved;
        } catch (RuntimeException exception) {
            cleanupStoredObjects(storedKeys, exception);
            throw exception;
        }
    }

    private SkillPackageInspection inspect(SkillUpload upload) {
        try (InputStream content = upload.openContent()) {
            return packageValidator.inspect(content, upload.originalFilename());
        } catch (IOException exception) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
    }

    private List<UploadPlan> planUploads(String platformId, UUID ownerId,
                                         SkillPackageInspection inspection) {
        Set<String> names = new HashSet<>();
        List<UploadPlan> plans = new java.util.ArrayList<>();
        for (SkillPackage skillPackage : inspection.packages()) {
            validateDerivedMetadata(skillPackage);
            String normalizedName = new SkillName(skillPackage.packageName()).normalized();
            if (!names.add(normalizedName)) {
                throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
            }
            Optional<SkillResource> existing = ownerId == null
                    ? repository.findByPlatformIdAndNormalizedNameForUpdate(
                            platformId, normalizedName)
                    : repository.findByPlatformIdAndOwnerIdAndNormalizedNameForUpdate(
                            platformId, ownerId, normalizedName);
            long version = existing.map(resource -> nextVersion(resource.getId())).orElse(1L);
            String token = existing.filter(resource -> resource.getId() != null)
                    .map(resource -> String.valueOf(resource.getId()))
                    .orElseGet(() -> UUID.randomUUID().toString());
            plans.add(new UploadPlan(skillPackage, existing,
                    SkillObjectKeys.forResource(platformId, token, version), version));
        }
        return plans;
    }

    private void storePlans(SkillUpload upload, List<UploadPlan> plans, List<String> storedKeys) {
        for (UploadPlan plan : plans) {
            StoredSkillFile stored = storePlan(upload, plan);
            storedKeys.add(stored.objectKey());
            if (plan.existing().isPresent() && versionRepository.existsBySkillResourceIdAndSha256(
                    plan.existing().orElseThrow().getId(), stored.sha256())) {
                throw new SkillDomainException(SkillErrorCode.DUPLICATE_VERSION_CONTENT);
            }
            plan.setStored(stored);
        }
    }

    private StoredSkillFile storePlan(SkillUpload upload, UploadPlan plan) {
        byte[] packageBytes = packageBytes(plan.skillPackage());
        return storage.store(plan.objectKey(), new ByteArrayInputStream(packageBytes),
                packageBytes.length, upload.contentType());
    }

    private byte[] packageBytes(SkillPackage skillPackage) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Set<String> names = new HashSet<>();
            try (ZipOutputStream zip = new ZipOutputStream(output)) {
                for (SkillPackageEntry entry : skillPackage.entries()) {
                    if (entry.path().isBlank() || !names.add(entry.path())) {
                        continue;
                    }
                    String name = entry.directory() && !entry.path().endsWith("/")
                            ? entry.path() + "/" : entry.path();
                    zip.putNextEntry(new ZipEntry(name));
                    if (!entry.directory()) {
                        zip.write(entry.content());
                    }
                    zip.closeEntry();
                }
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw new SkillStorageException(exception);
        }
    }

    private void cleanupStoredObjects(List<String> objectKeys, RuntimeException original) {
        objectKeys.forEach(objectKey -> deleteAfterFailure(objectKey, original));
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
        Page<SkillResourceVersion> page = query.reviewStatus() == SkillReviewTab.PENDING
                ? versionRepository.searchLatestPending(platformId, SkillReviewStatus.PENDING,
                        keyword, PageRequest.of(query.page() - 1, query.pageSize()))
                : versionRepository.searchCurrent(platformId, statuses, keyword,
                        PageRequest.of(query.page() - 1, query.pageSize()));
        List<SkillResponse> items = page.getContent().stream()
                .map(version -> SkillResponse.from(version.getSkillResource(), version))
                .toList();
        return PageResponse.of(items, query.page(), query.pageSize(), page.getTotalElements());
    }

    /**
     * 查询可用于项目和场景模板绑定的 Skill。
     *
     * @param platformId 平台标识
     * @return 已审核、已启用、已发布且当前版本已审核的 Skill
     */
    @Transactional(readOnly = true)
    public List<SkillResponse> listOptions(String platformId) {
        return versionRepository.findAvailableCurrent(
                        platformId, SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC)
                .stream()
                .filter(version -> version.getObjectKey() != null
                        && !version.getObjectKey().isBlank())
                .map(version -> SkillResponse.from(version.getSkillResource(), version))
                .toList();
    }

    /**
     * 分页查询单个 Skill 的版本历史。
     *
     * @param platformId 平台标识
     * @param id 逻辑资源 ID
     * @param page 页码
     * @param pageSize 页大小
     * @return 版本历史
     */
    @Transactional(readOnly = true)
    public PageResponse<SkillVersionResponse> listVersions(String platformId, UUID id,
                                                            int page, int pageSize) {
        SkillResource resource = findResource(platformId, id);
        Page<SkillResourceVersion> versions = versionRepository.findBySkillResourceId(
                resource.getId(), PageRequest.of(page - 1, pageSize));
        List<SkillVersionResponse> items = versions.getContent().stream()
                .map(version -> SkillVersionResponse.from(resource, version))
                .toList();
        return PageResponse.of(items, page, pageSize, versions.getTotalElements());
    }

    /**
     * 打开 Skill 包内容。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @return 下载流
     */
    @Transactional(readOnly = true)
    public SkillFileDownload openContent(String platformId, UUID id) {
        SkillResource resource = repository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        ensureMarketplaceResource(resource);
        return storage.open(resource.getObjectKey());
    }

    /**
     * 打开指定版本内容。
     *
     * @param platformId 平台标识
     * @param id 逻辑资源 ID
     * @param version 版本号
     * @return 下载流
     */
    @Transactional(readOnly = true)
    public SkillFileDownload openVersionContent(String platformId, UUID id, long version) {
        SkillResourceVersion resourceVersion = findVersion(platformId, id, version);
        return storage.open(resourceVersion.getObjectKey());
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
    public SkillResource approve(String platformId, UUID id, long expectedVersion, String reviewer) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        if (versionRepository != null) {
            SkillResourceVersion current = findVersionForUpdate(resource.getId(), resource.getVersion());
            current.approve(reviewer);
            versionRepository.saveAndFlush(current);
        }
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
    public SkillResource reject(String platformId, UUID id, long expectedVersion, String comment) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        cancelGlobalIfReferenced(resource);
        if (versionRepository != null) {
            SkillResourceVersion current = findVersionForUpdate(resource.getId(), resource.getVersion());
            current.reject(comment);
            versionRepository.saveAndFlush(current);
        }
        resource.reject(comment);
        return repository.saveAndFlush(resource);
    }

    /**
     * 审核指定版本。
     *
     * @param platformId 平台标识
     * @param id 逻辑资源 ID
     * @param version 版本号
     * @param expectedVersion 版本乐观锁
     * @param reviewer 审核人
     * @return 版本响应
     */
    @Transactional
    public SkillVersionResponse approveVersion(String platformId, UUID id, long version,
                                               long expectedVersion, String reviewer) {
        SkillResource resource = findResourceForUpdate(platformId, id);
        SkillResourceVersion resourceVersion = findVersionForUpdate(resource.getId(), version);
        resourceVersion.ensureVersion(expectedVersion);
        resourceVersion.approve(reviewer);
        SkillResourceVersion saved = versionRepository.saveAndFlush(resourceVersion);
        return SkillVersionResponse.from(resource, saved);
    }

    /**
     * 驳回指定版本。
     *
     * @param platformId 平台标识
     * @param id 逻辑资源 ID
     * @param version 版本号
     * @param expectedVersion 版本乐观锁
     * @param comment 驳回原因
     * @return 版本响应
     */
    @Transactional
    public SkillVersionResponse rejectVersion(String platformId, UUID id, long version,
                                              long expectedVersion, String comment) {
        SkillResource resource = findResourceForUpdate(platformId, id);
        SkillResourceVersion resourceVersion = findVersionForUpdate(resource.getId(), version);
        resourceVersion.ensureVersion(expectedVersion);
        cancelGlobalIfReferenced(resource);
        resourceVersion.reject(comment);
        SkillResourceVersion saved = versionRepository.saveAndFlush(resourceVersion);
        return SkillVersionResponse.from(resource, saved);
    }

    /**
     * 显式切换逻辑 Skill 的当前版本。
     *
     * @param platformId 平台标识
     * @param id 逻辑资源 ID
     * @param version 目标版本号
     * @param expectedVersion 逻辑资源乐观锁
     * @return 当前资源
     */
    @Transactional
    public SkillResource setCurrentVersion(String platformId, UUID id, long version,
                                           long expectedVersion) {
        SkillResource resource = findResourceForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        SkillResourceVersion target = findVersionForUpdate(resource.getId(), version);
        target.ensureApproved();
        boolean changed = resource.getVersion() != target.getVersion();
        cancelGlobalIfReferenced(resource);
        resource.switchToVersion(target);
        SkillResource saved = repository.saveAndFlush(resource);
        if (changed && !saved.isPersonal() && personalSkillVersionService != null) {
            personalSkillVersionService.incrementForResourceUsers(platformId, id);
        }
        return saved;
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
    public SkillResource enable(String platformId, UUID id, long expectedVersion) {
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
    public SkillResource publish(String platformId, UUID id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        if (!isStored(resource.getObjectKey())) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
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
    public SkillResource unpublish(String platformId, UUID id, long expectedVersion) {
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
    public SkillResource disable(String platformId, UUID id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        cancelGlobalIfReferenced(resource);
        resource.disable();
        return repository.saveAndFlush(resource);
    }

    /**
     * 逻辑删除已停用且已下架的资源，保留不可变版本与外部引用。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @param expectedVersion 预期并发版本
     */
    @Transactional
    public void delete(String platformId, UUID id, long expectedVersion) {
        SkillResource resource = findForUpdate(platformId, id);
        resource.ensureVersion(expectedVersion);
        resource.ensureDeletable();
        cancelGlobalIfReferenced(resource);
        resource.delete();
        repository.saveAndFlush(resource);
    }

    private SkillResource persistUploadedResource(String platformId, UUID ownerId,
                                                  Optional<SkillResource> existing,
                                                  SkillUpload upload, SkillPackage skillPackage,
                                                  StoredSkillFile stored, long version) {
        SkillResourceDraft draft = new SkillResourceDraft(
                skillPackage.packageName(), skillPackage.description(), "[]", upload.originalFilename(),
                stored.objectKey(), upload.contentType(), stored.contentLength(), stored.sha256());
        if (existing.isEmpty()) {
            SkillResource resource = ownerId == null
                    ? SkillResource.create(platformId, draft)
                    : SkillResource.createPersonal(platformId, ownerId, draft);
            SkillResource saved = repository.saveAndFlush(resource);
            SkillResourceVersion resourceVersion = SkillResourceVersion.create(saved, version, draft);
            approvePersonalVersion(ownerId, resourceVersion);
            versionRepository.saveAndFlush(resourceVersion);
            return saved;
        }
        SkillResource resource = existing.orElseThrow();
        SkillResourceVersion resourceVersion = SkillResourceVersion.create(resource, version, draft);
        approvePersonalVersion(ownerId, resourceVersion);
        versionRepository.saveAndFlush(resourceVersion);
        if (ownerId != null) {
            resource.switchToVersion(resourceVersion);
            repository.saveAndFlush(resource);
        }
        return resource;
    }

    private void approvePersonalVersion(UUID ownerId, SkillResourceVersion resourceVersion) {
        if (ownerId != null) resourceVersion.approve(ownerId.toString());
    }

    private void ensureUploadDependencies() {
        if (storage == null || packageValidator == null || versionRepository == null) {
            throw new IllegalStateException("skill upload dependencies are not configured");
        }
    }

    /** 判断 Skill 包对象是否仍然存在于文件存储中。 */
    private boolean isStored(String objectKey) {
        return storage != null && objectKey != null && !objectKey.isBlank()
                && storage.exists(objectKey);
    }

    private void validateDerivedMetadata(SkillPackage skillPackage) {
        // 名称超限时先返回具体字段，避免用户只能看到通用资源错误。
        if (skillPackage.packageName().length() > MAX_SKILL_NAME_LENGTH) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE,
                    "Skill \"" + skillPackage.packageName() + "\" 的 name 超过 "
                            + MAX_SKILL_NAME_LENGTH + " 字符，请缩短后重试");
        }
        // 描述超限时返回允许长度，便于用户直接修复 SKILL.md 后重试。
        if (skillPackage.description().length() > MAX_SKILL_DESCRIPTION_LENGTH) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE,
                    "Skill \"" + skillPackage.packageName() + "\" 的 description 超过 "
                            + MAX_SKILL_DESCRIPTION_LENGTH + " 字符，请缩短后重试");
        }
    }

    private void deleteAfterFailure(String objectKey, RuntimeException original) {
        try {
            storage.delete(objectKey);
        } catch (RuntimeException cleanupFailure) {
            original.addSuppressed(cleanupFailure);
        }
    }

    private void cancelGlobalIfReferenced(SkillResource resource) {
        if (globalReferenceService != null) {
            globalReferenceService.cancelIfReferenced(resource);
        }
    }

    private SkillResource findForUpdate(String platformId, UUID id) {
        SkillResource resource = repository.findByPlatformIdAndIdForUpdate(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        ensureMarketplaceResource(resource);
        return resource;
    }

    private SkillResource findResource(String platformId, UUID id) {
        SkillResource resource = repository.findByPlatformIdAndIdAndDeletedFalse(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        ensureMarketplaceResource(resource);
        return resource;
    }

    private SkillResource findResourceForUpdate(String platformId, UUID id) {
        SkillResource resource = repository.findByPlatformIdAndIdForUpdate(platformId, id)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
        ensureMarketplaceResource(resource);
        return resource;
    }

    private SkillResourceVersion findVersion(String platformId, UUID id, long version) {
        SkillResource resource = findResource(platformId, id);
        return versionRepository.findBySkillResourceIdAndVersion(resource.getId(), version)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
    }

    private SkillResourceVersion findVersionForUpdate(UUID resourceId, long version) {
        return versionRepository.findBySkillResourceIdAndVersionForUpdate(resourceId, version)
                .orElseThrow(() -> new SkillDomainException(SkillErrorCode.NOT_FOUND));
    }

    private void ensureMarketplaceResource(SkillResource resource) {
        if (resource.isPersonal()) {
            throw new SkillDomainException(SkillErrorCode.NOT_FOUND);
        }
    }

    private long nextVersion(UUID resourceId) {
        return versionRepository.findMaxVersionBySkillResourceId(resourceId) + 1L;
    }

    private static final class UploadPlan {
        private final SkillPackage skillPackage;
        private final Optional<SkillResource> existing;
        private final String objectKey;
        private final long version;
        private StoredSkillFile stored;

        private UploadPlan(SkillPackage skillPackage, Optional<SkillResource> existing,
                           String objectKey, long version) {
            this.skillPackage = skillPackage;
            this.existing = existing;
            this.objectKey = objectKey;
            this.version = version;
        }

        private SkillPackage skillPackage() {
            return skillPackage;
        }

        private Optional<SkillResource> existing() {
            return existing;
        }

        private String objectKey() {
            return objectKey;
        }

        private long version() {
            return version;
        }

        private StoredSkillFile stored() {
            return stored;
        }

        private void setStored(StoredSkillFile value) {
            stored = value;
        }
    }

}
