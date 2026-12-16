package com.nexumcraft.platform.organization.domain;

import java.time.Instant;
import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 平台组织部门，使用 parentId 表示有界树结构。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "departments")
public class Department extends BasePlatformEntity {
    @Column(name = "parent_id")
    private UUID parentId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected Department() {
    }

    /**
     * 创建部门。
     *
     * @param platformId 平台标识
     * @param parentId 父部门主键
     * @param name 部门名称
     * @param sortOrder 排序值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Department(String platformId, UUID parentId, String name, Integer sortOrder) {
        super(platformId);
        this.parentId = parentId;
        this.name = name;
        this.sortOrder = sortOrder;
        this.deleted = false;
    }

    /**
     * 返回父部门主键。
     *
     * @return 父部门主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getParentId() {
        return parentId;
    }

    /**
     * 返回部门名称。
     *
     * @return 部门名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getName() {
        return name;
    }

    /**
     * 返回排序值。
     *
     * @return 排序值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Integer getSortOrder() {
        return sortOrder;
    }

    /** 更新部门可编辑字段。 */
    public void update(UUID parentId, String name, Integer sortOrder) {
        this.parentId = parentId;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    /** 标记部门为逻辑删除。 */
    public void softDelete(Instant deletedAt, UUID deletedBy) {
        this.deleted = true;
        this.deletedAt = deletedAt;
        this.deletedBy = deletedBy;
    }

    /** 返回逻辑删除状态。 */
    public boolean isDeleted() {
        return deleted;
    }
}
