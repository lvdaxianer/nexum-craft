package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在短事务内批量删除已完成外部清理的会话元数据。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Service
public class ConversationSessionBatchPersistenceService {
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final ConversationSessionTagRepository sessionTagRepository;

    /**
     * 创建批量会话元数据持久化服务。
     *
     * @param sessionRepository 会话仓储
     * @param workspaceRepository 工作区仓储
     * @param sessionTagRepository 会话标签仓储
     */
    public ConversationSessionBatchPersistenceService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            ConversationSessionTagRepository sessionTagRepository) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.sessionTagRepository = sessionTagRepository;
    }

    /**
     * 在单个短事务内删除会话标签、会话和工作区元数据。
     *
     * @param sessions 已完成 Runtime/目录清理的会话
     * @param workspaces 已完成目录清理的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Transactional
    public void deleteBatch(List<ConversationSession> sessions,
                            List<ConversationSessionWorkspace> workspaces) {
        List<UUID> sessionIds = sessions.stream().map(ConversationSession::getId).toList();
        if (sessionIds.isEmpty()) {
            return;
        }
        sessionTagRepository.deleteBySessionIdIn(sessionIds);
        sessionRepository.deleteAllInBatch(sessions);
        workspaceRepository.deleteAllInBatch(workspaces);
    }
}
