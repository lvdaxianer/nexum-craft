package com.nexumcraft.platform.organization.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 平台权限定义。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "permissions")
public class Permission extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String code;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 500)
    private String description;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected Permission() {
    }

    /**
     * 创建权限。
     *
     * @param platformId 平台标识
     * @param code 权限编码
     * @param name 权限名称
     * @param description 权限描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Permission(String platformId, String code, String name, String description) {
        super(platformId);
        this.code = code;
        this.name = name;
        this.description = description;
    }

    /**
     * 返回权限编码。
     *
     * @return 权限编码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getCode() {
        return code;
    }

    /**
     * 返回权限名称。
     *
     * @return 权限名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getName() {
        return name;
    }

    /**
     * 返回权限描述。
     *
     * @return 权限描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getDescription() {
        return description;
    }
}
