package com.nexumcraft.platform.session.service;

/** 平台后端访问 Nexum Runtime 的唯一会话边界。 */
public interface NexumSessionGateway {
    NexumSessionResult getOrCreate(NexumSessionRequest request);
}
