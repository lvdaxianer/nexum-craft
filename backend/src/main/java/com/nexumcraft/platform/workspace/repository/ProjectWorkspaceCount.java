package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

/** 项目工作区数量聚合结果。 */
public record ProjectWorkspaceCount(UUID projectId, long count) {
}
