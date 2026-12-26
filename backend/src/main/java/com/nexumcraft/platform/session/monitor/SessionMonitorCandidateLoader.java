package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在单个短只读事务内批量读取两类来源的活动候选（严禁在此处发起 Runtime 远程 HTTP 调用）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Component
public class SessionMonitorCandidateLoader {
    private final SessionBindingRepository bindingRepository;
    private final ConversationSessionRepository sessionRepository;

    /**
     * 注入两个会话候选仓储。
     *
     * @param bindingRepository 工作区会话绑定仓储
     * @param sessionRepository 快速会话仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorCandidateLoader(
            SessionBindingRepository bindingRepository,
            ConversationSessionRepository sessionRepository) {
        this.bindingRepository = bindingRepository;
        this.sessionRepository = sessionRepository;
    }

    /**
     * 分别按 Pageable LIMIT 批量拉取两来源最近活跃候选并在内存合并排序、封顶候选总数。
     * 本方法只执行两次参数化 SQL 并立即结束只读事务，不等待任何 Runtime HTTP 请求。
     *
     * @param filter 平台与归属查询范围
     * @return 有界候选列表（只含纯内存数据，事务提交后才返回上层）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Transactional(readOnly = true)
    public List<SessionMonitorCandidate> load(SessionMonitorCandidateQuery filter) {
        // 两个来源各自在 SQL 层限制最多 16 行，避免把全表拉入内存。
        PageRequest pageable = PageRequest.of(
                SessionMonitorConstants.DEFAULT_PAGE, SessionMonitorConstants.CANDIDATE_LIMIT_PER_SOURCE);
        List<SessionMonitorCandidate> merged = new ArrayList<>(SessionMonitorConstants.MAX_CANDIDATES);
        // 先在内存转换为统一模型，下面的排序只处理纯对象而不触发远程或数据库调用。
        bindingRepository.findMonitorCandidates(filter, pageable)
                .forEach(item -> merged.add(SessionMonitorCandidate.fromWorkspace(item)));
        sessionRepository.findMonitorCandidates(filter, pageable)
                .forEach(item -> merged.add(SessionMonitorCandidate.fromQuick(item)));
        // 按最近活跃时间倒序并用稳定 key 打破同时间平局，保证分页候选顺序可预期。
        return merged.stream()
                .sorted(Comparator.comparing(SessionMonitorCandidate::updatedAt).reversed()
                        .thenComparing(SessionMonitorCandidate::key))
                .limit(SessionMonitorConstants.MAX_CANDIDATES)
                .toList();
    }

    /**
     * 在单个短只读事务内按指定 ID 集合批量查询最近目标候选（同样禁止发起 Runtime HTTP 调用）。
     *
     * @param filter 平台与归属查询范围
     * @param workspaceIds 指定工作区 UUID 列表
     * @param quickIds 指定快速会话 UUID 列表
     * @return 命中的有界候选列表（空来源不发起 SQL 查询）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Transactional(readOnly = true)
    public List<SessionMonitorCandidate> loadRecent(
            SessionMonitorCandidateQuery filter, List<UUID> workspaceIds, List<UUID> quickIds) {
        // 两个来源均为空时直接返回空列表，避免空 IN 子句查询
        if (workspaceIds.isEmpty() && quickIds.isEmpty()) {
            return List.of();
        }
        PageRequest pageable = PageRequest.of(
                SessionMonitorConstants.DEFAULT_PAGE, SessionMonitorConstants.RECENT_KEYS_MAX);
        List<SessionMonitorCandidate> result = new ArrayList<>(workspaceIds.size() + quickIds.size());
        // 仅对非空来源调用仓储批量 IN 查询，全部归属条件在 SQL 内生效
        if (!workspaceIds.isEmpty()) {
            bindingRepository.findMonitorCandidatesByWorkspaceIds(filter, workspaceIds, pageable)
                    .forEach(item -> result.add(SessionMonitorCandidate.fromWorkspace(item)));
        }
        if (!quickIds.isEmpty()) {
            sessionRepository.findMonitorCandidatesBySessionIds(filter, quickIds, pageable)
                    .forEach(item -> result.add(SessionMonitorCandidate.fromQuick(item)));
        }
        return List.copyOf(result);
    }
}
