package com.nexumcraft.platform.session.service;

import java.nio.file.Path;

/** 平台后端访问 Nexum Runtime 的唯一会话边界。 */
public interface NexumSessionGateway {
    NexumSessionResult getOrCreate(NexumSessionRequest request);

    NexumSessionResult fork(String sourceSessionId, Path targetDirectory, String targetName);

    /**
     * 使用当前平台模型目录同步 Runtime 的模型配置。
     *
     * @param request 包含平台和模型标识的受控请求
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    void syncModels(NexumSessionRequest request);

    void delete(String sessionId);

    /**
     * 取消 Runtime 会话中仍在运行的执行；不存在的会话按幂等成功处理。
     *
     * @param sessionId Runtime 会话标识
     * @author lvdaxianer@yeah.net
     * @date 2027-01-01
     */
    void cancel(String sessionId);

    /** 将已存在会话的服务端渲染提示词同步为最新项目快照。 */
    void updatePrompt(String sessionId, NexumSessionRequest request);
}
