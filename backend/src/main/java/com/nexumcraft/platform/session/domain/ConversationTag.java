package com.nexumcraft.platform.session.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 用户可维护的快速会话标签。 */
@Entity
@Table(name = "conversation_tags")
public class ConversationTag extends BasePlatformEntity {
    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 64)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 64)
    private String normalizedName;

    @Column(nullable = false, length = 32)
    private String color;

    @Version
    @Column(nullable = false)
    private Long version;

    protected ConversationTag() {
    }

    /**
     * 创建会话标签。
     *
     * @param platformId 平台标识
     * @param ownerId 标签所有者
     * @param name 标签名称
     * @param color 标签颜色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public ConversationTag(String platformId, UUID ownerId, String name, String color) {
        super(platformId);
        this.ownerId = ownerId;
        this.name = name;
        this.normalizedName = normalize(name);
        this.color = color;
        this.version = 0L;
    }

    /**
     * 修改标签名称和颜色。
     *
     * @param nextName 新标签名称
     * @param nextColor 新标签颜色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public void rename(String nextName, String nextColor) {
        this.name = nextName;
        this.normalizedName = normalize(nextName);
        this.color = nextColor;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public UUID getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getNormalizedName() { return normalizedName; }
    public String getColor() { return color; }
    public Long getVersion() { return version; }
}
