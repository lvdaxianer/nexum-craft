package com.nexumcraft.platform.workspace.web;

import java.util.List;

/**
 * Git 工作区远程分支查询结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
public record WorkspaceBranchResponse(
        List<String> branches,
        String currentBranch,
        boolean available,
        String warning) {
    public WorkspaceBranchResponse {
        branches = branches == null ? List.of() : List.copyOf(branches);
        currentBranch = currentBranch == null ? "" : currentBranch;
    }
}
