package com.nexumcraft.platform.workspace.web;

/**
 * 工作区版本恢复请求。
 *
 * @param snapshotCurrent 是否先为当前未保存状态生成 manual 版本，默认 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionRestoreRequest(Boolean snapshotCurrent) {
    /** @return 是否先保存当前状态 */
    public boolean snapshotCurrentOrDefault() {
        return snapshotCurrent == null || snapshotCurrent;
    }
}
