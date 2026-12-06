package com.nexumcraft.platform.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.util.UUID;

/**
 * 平台业务实体的公共持久化字段。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@MappedSuperclass
public abstract class BasePlatformEntity {
    @Id
    private UUID id;

    @Column(name = "platform_id", nullable = false, updatable = false, length = 128)
    private String platformId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected BasePlatformEntity() {
    }

    /**
     * 创建绑定平台范围的实体。
     *
     * @param platformId 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected BasePlatformEntity(String platformId) {
        this.platformId = platformId;
    }

    /**
     * 在首次持久化前补齐审计时间。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PrePersist
    protected void initializeTimestamps() {
        if (id == null) {
            id = UuidV7Generator.nextUuid();
        }
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    /**
     * 在实体更新前刷新修改时间。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PreUpdate
    protected void refreshUpdatedAt() {
        updatedAt = Instant.now();
    }

    /**
     * 返回数据库主键。
     *
     * @return 主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getId() {
        return id;
    }

    /**
     * 返回平台标识。
     *
     * @return 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getPlatformId() {
        return platformId;
    }

    /**
     * 返回创建时间。
     *
     * @return 创建时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 返回最后修改时间。
     *
     * @return 最后修改时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
