package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import java.util.UUID;

/** 快速会话元数据与 Runtime 创建之间的可补偿边界。 */
public interface ConversationSessionRuntimeProvisioner {
    ProvisionedSession provision(
            AuthenticatedUser actor,
            ConversationSessionWorkspace workspace,
            ConversationSessionCreateRequest request);

    ProvisionedSession fork(
            AuthenticatedUser actor,
            ConversationSessionWorkspace sourceWorkspace,
            ConversationSessionWorkspace targetWorkspace,
            String sourceRuntimeSessionId);

    /**
     * 同步快速会话当前可用的模型配置，不创建新的 Runtime Session。
     *
     * @param actor 当前操作者
     * @param workspace 受控快速会话工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    default ModelSelection syncCurrentModels(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace) {
        return syncCurrentModels(actor, workspace, null, null);
    }

    /** 按会话绑定的模型 ID 同步当前配置；ID 为空时仅用于旧数据迁移。 */
    ModelSelection syncCurrentModels(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace,
            UUID textModelId, UUID multimodalModelId);

    /** 清理 Runtime 和物理工作区的目标副本；实现必须允许重复调用。 */
    void cleanup(AuthenticatedUser actor, ConversationSessionWorkspace workspace, String runtimeSessionId);

    record ProvisionedSession(
            String runtimeSessionId, UUID textModelId, UUID multimodalModelId) {
        public ProvisionedSession(String runtimeSessionId) {
            this(runtimeSessionId, null, null);
        }
    }

    record ModelSelection(UUID textModelId, UUID multimodalModelId) {
    }
}
