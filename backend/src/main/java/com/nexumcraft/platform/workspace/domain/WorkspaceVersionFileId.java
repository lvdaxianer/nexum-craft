package com.nexumcraft.platform.workspace.domain;

import java.io.Serializable;
import java.util.UUID;

/**
 * 工作区版本 manifest 条目的复合主键。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public final class WorkspaceVersionFileId implements Serializable {
    private UUID versionId;
    private String path;

    /**
     * 创建 JPA 复合主键。
     */
    public WorkspaceVersionFileId() {
    }

    /**
     * 创建 manifest 条目主键。
     *
     * @param versionId 版本标识
     * @param path 虚拟路径
     */
    public WorkspaceVersionFileId(UUID versionId, String path) {
        this.versionId = versionId;
        this.path = path;
    }

    /**
     * 比较 manifest 条目主键。
     *
     * @param other 其它对象
     * @return 是否相同
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof WorkspaceVersionFileId that)) {
            return false;
        }
        return java.util.Objects.equals(versionId, that.versionId)
                && java.util.Objects.equals(path, that.path);
    }

    /**
     * 返回 manifest 条目主键 hash。
     *
     * @return hash 值
     */
    @Override
    public int hashCode() {
        return java.util.Objects.hash(versionId, path);
    }
}
