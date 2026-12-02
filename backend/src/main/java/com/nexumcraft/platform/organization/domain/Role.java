package com.nexumcraft.platform.organization.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 平台角色定义。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "roles")
public class Role extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String code;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "built_in", nullable = false)
    private boolean builtIn;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected Role() {
    }

    /**
     * 创建角色。
     *
     * @param platformId 平台标识
     * @param code 角色编码
     * @param name 角色名称
     * @param description 角色描述
     * @param builtIn 是否为内置角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Role(String platformId, String code, String name, String description, boolean builtIn) {
        super(platformId);
        this.code = code;
        this.name = name;
        this.description = description;
        this.builtIn = builtIn;
    }

    /**
     * 返回角色编码。
     *
     * @return 角色编码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getCode() {
        return code;
    }

    /**
     * 返回角色名称。
     *
     * @return 角色名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getName() {
        return name;
    }

    /**
     * 返回角色描述。
     *
     * @return 角色描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getDescription() {
        return description;
    }

    /**
     * 判断是否为内置角色。
     *
     * @return 是否内置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public boolean isBuiltIn() {
        return builtIn;
    }
}
