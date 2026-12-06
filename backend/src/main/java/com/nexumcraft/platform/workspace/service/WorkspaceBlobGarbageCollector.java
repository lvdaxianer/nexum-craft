package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

/**
 * 回收已过宽限期且没有 manifest 引用的 workspace blob。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceBlobGarbageCollector {
    private static final int UNREFERENCED = 0;

    private final WorkspaceBlobObjectRepository repository;
    private final WorkspaceBlobStore store;
    private final int batchSize;
    private final Duration gracePeriod;

    /**
     * 创建使用配置批次大小的 GC 服务。
     *
     * @param repository blob 索引仓储
     * @param store blob 存储端口
     * @param properties 版本存储配置
     */
    @Autowired
    public WorkspaceBlobGarbageCollector(WorkspaceBlobObjectRepository repository,
            WorkspaceBlobStore store, WorkspaceVersionProperties properties) {
        this(repository, store, properties.getGcBatchSize(), properties.getGcGracePeriod());
    }

    /**
     * 创建指定批次大小的 GC 服务，供单元测试和受控任务使用。
     *
     * @param repository blob 索引仓储
     * @param store blob 存储端口
     * @param batchSize 单次最大处理数量
     */
    public WorkspaceBlobGarbageCollector(WorkspaceBlobObjectRepository repository,
            WorkspaceBlobStore store, int batchSize) {
        this(repository, store, batchSize, Duration.ZERO);
    }

    private WorkspaceBlobGarbageCollector(WorkspaceBlobObjectRepository repository,
            WorkspaceBlobStore store, int batchSize, Duration gracePeriod) {
        if (repository == null || store == null || batchSize < 1 || gracePeriod == null
                || gracePeriod.isNegative()) {
            throw new IllegalArgumentException("invalid workspace blob garbage collector");
        }
        this.repository = repository;
        this.store = store;
        this.batchSize = batchSize;
        this.gracePeriod = gracePeriod;
    }

    /**
     * 按配置宽限期回收当前时刻之前已过期的 blob。
     *
     * @param platformId 平台标识
     * @return 成功回收数量
     */
    public int collect(String platformId) {
        return collect(platformId, Instant.now().minus(gracePeriod));
    }

    /**
     * 回收指定平台截至 cutoff 已过宽限期的零引用 blob。
     *
     * @param platformId 平台标识
     * @param cutoff GC 截止时间
     * @return 成功回收数量
     */
    @Transactional
    public int collect(String platformId, Instant cutoff) {
        validate(platformId, cutoff);
        List<WorkspaceBlobObject> candidates = repository
                .findByPlatformIdAndRefCountAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                        platformId, UNREFERENCED, cutoff, PageRequest.of(0, batchSize));
        return candidates.stream().mapToInt(blob -> deleteCandidate(platformId, blob) ? 1 : 0).sum();
    }

    private boolean deleteCandidate(String platformId, WorkspaceBlobObject blob) {
        store.delete(platformId, blob.getHash());
        repository.delete(blob);
        return true;
    }

    private void validate(String platformId, Instant cutoff) {
        if (platformId == null || platformId.isBlank() || cutoff == null) {
            throw new IllegalArgumentException("platform id and cutoff are required");
        }
    }
}
