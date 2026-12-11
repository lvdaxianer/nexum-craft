package com.nexumcraft.platform.session.service;

/** 平台后端访问 Nexum Runtime 的唯一会话边界。 */
public interface NexumSessionGateway {
    NexumSessionResult getOrCreate(NexumSessionRequest request);

    /** 将已存在会话的服务端渲染提示词同步为最新项目快照。 */
    void updatePrompt(String sessionId, NexumSessionRequest request);
}
