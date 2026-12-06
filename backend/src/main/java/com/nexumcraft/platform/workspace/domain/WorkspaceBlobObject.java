package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 平台隔离的内容寻址 blob 元数据。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Entity
@Table(name = "workspace_blob_objects")
@IdClass(WorkspaceBlobObjectId.class)
public class WorkspaceBlobObject {
    @Id
    @Column(name = "platform_id", nullable = false, length = 128)
    private String platformId;

    @Id
    @Column(name = "hash", nullable = false, length = 64)
    private String hash;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "ref_count", nullable = false)
    private int refCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkspaceBlobObject() {
    }

    private WorkspaceBlobObject(String platformId, String hash, long sizeBytes, Instant now) {
        validate(platformId, hash, sizeBytes);
        this.platformId = platformId;
        this.hash = hash;
        this.sizeBytes = sizeBytes;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * 创建新的 blob 元数据。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     * @param sizeBytes 内容大小
     * @return blob 元数据
     */
    public static WorkspaceBlobObject create(String platformId, String hash, long sizeBytes) {
        return new WorkspaceBlobObject(platformId, hash, sizeBytes, Instant.now());
    }

    /** @return 平台标识 */
    public String getPlatformId() {
        return platformId;
    }

    /** @return 内容摘要 */
    public String getHash() {
        return hash;
    }

    /** @return 内容大小 */
    public long getSizeBytes() {
        return sizeBytes;
    }

    /** @return 引用计数 */
    public int getRefCount() {
        return refCount;
    }

    /**
     * 调整 manifest 引用计数。
     *
     * @param delta 调整量
     */
    public void adjustRefCount(int delta) {
        if ((long) refCount + delta < 0) {
            throw new IllegalArgumentException("blob reference count cannot be negative");
        }
        refCount += delta;
        updatedAt = Instant.now();
    }

    private static void validate(String platformId, String hash, long sizeBytes) {
        if (platformId == null || platformId.isBlank() || hash == null || hash.isBlank()
                || sizeBytes < 0) {
            throw new IllegalArgumentException("invalid workspace blob object");
        }
    }
}
