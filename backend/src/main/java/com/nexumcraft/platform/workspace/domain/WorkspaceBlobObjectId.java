package com.nexumcraft.platform.workspace.domain;

import java.io.Serializable;
import java.util.Objects;

/**
 * 平台与 blob 摘要组成的复合主键。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public final class WorkspaceBlobObjectId implements Serializable {
    private String platformId;
    private String hash;

    protected WorkspaceBlobObjectId() {
    }

    /**
     * 创建复合主键。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     */
    public WorkspaceBlobObjectId(String platformId, String hash) {
        this.platformId = platformId;
        this.hash = hash;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof WorkspaceBlobObjectId that)) {
            return false;
        }
        return Objects.equals(platformId, that.platformId) && Objects.equals(hash, that.hash);
    }

    @Override
    public int hashCode() {
        return Objects.hash(platformId, hash);
    }
}
