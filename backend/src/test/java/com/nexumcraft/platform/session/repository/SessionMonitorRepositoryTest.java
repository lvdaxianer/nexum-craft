package com.nexumcraft.platform.session.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.monitor.QuickMonitorCandidate;
import com.nexumcraft.platform.session.monitor.SessionMonitorCandidateQuery;
import com.nexumcraft.platform.session.monitor.WorkspaceMonitorCandidate;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 在真实 H2 数据库上验证监控候选 JPQL 查询的平台隔离、用户归属、归档排除与 LIMIT。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@DataJpaTest
@ActiveProfiles("test")
class SessionMonitorRepositoryTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformUserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private WorkspaceRepository workspaceRepository;
    @Autowired
    private SessionBindingRepository bindingRepository;
    @Autowired
    private ConversationSessionRepository sessionRepository;
    @Autowired
    private ConversationSessionWorkspaceRepository sessionWorkspaceRepository;

    /**
     * 普通用户只得到本人未归档工作区绑定与快速会话，分页 LIMIT 生效。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void nonAdminCandidatesAreScopedToOwnerAndActiveResourcesAndLimited() {
        String platformId = "monitor-repo-" + UUID.randomUUID();
        UUID ownerA = saveUser(platformId, "owner-a");
        UUID ownerB = saveUser(platformId, "owner-b");
        UUID[] modelIds = insertModels(platformId);
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "mine", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerB, modelIds, "other", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "archived-ws", true, false));
        seedQuickSession(platformId, ownerA, "mine-quick", false);
        seedQuickSession(platformId, ownerB, "other-quick", false);
        seedQuickSession(platformId, ownerA, "archived-quick", true);

        SessionMonitorCandidateQuery query = new SessionMonitorCandidateQuery(platformId, ownerA, false);
        List<WorkspaceMonitorCandidate> workspaces = bindingRepository.findMonitorCandidates(query, PageRequest.of(0, 16));
        List<QuickMonitorCandidate> quickSessions = sessionRepository.findMonitorCandidates(query, PageRequest.of(0, 16));

        assertThat(workspaces).extracting(WorkspaceMonitorCandidate::title).containsExactly("mine");
        assertThat(quickSessions).extracting(QuickMonitorCandidate::title).containsExactly("mine-quick");
        assertThat(bindingRepository.findMonitorCandidates(query, PageRequest.of(0, 1))).hasSize(1);
        assertThat(sessionRepository.findMonitorCandidates(query, PageRequest.of(0, 1))).hasSize(1);
    }

    /**
     * 平台管理员候选覆盖当前平台两个用户，但仍排除归档与其他平台数据。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void platformAdminCandidatesCoverPlatformButExcludeArchivedAndOtherPlatform() {
        String platformId = "monitor-admin-" + UUID.randomUUID();
        UUID ownerA = saveUser(platformId, "admin-scope-a");
        UUID ownerB = saveUser(platformId, "admin-scope-b");
        UUID[] modelIds = insertModels(platformId);
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "ws-a", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerB, modelIds, "ws-b", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "ws-archived", true, false));

        SessionMonitorCandidateQuery query = new SessionMonitorCandidateQuery(platformId, ownerA, true);
        List<WorkspaceMonitorCandidate> rows = bindingRepository.findMonitorCandidates(query, PageRequest.of(0, 16));
        assertThat(rows).extracting(WorkspaceMonitorCandidate::title).containsExactlyInAnyOrder("ws-a", "ws-b");
    }

    /**
     * 保存测试用户取得合法外键 ID。
     *
     * @param platformId 平台标识
     * @param suffix 用户名后缀
     * @return 用户 UUID
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private UUID saveUser(String platformId, String suffix) {
        String username = suffix + "-" + UUID.randomUUID().toString().substring(0, 8);
        return userRepository.saveAndFlush(
                new PlatformUser(platformId, username, "hash", suffix, null, UserStatus.ENABLED)).getId();
    }

    /**
     * 插入模型配置以满足项目外键约束。
     *
     * @param platformId 平台标识
     * @return 文本与多模态模型 ID 数组
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private UUID[] insertModels(String platformId) {
        UUID textId = UUID.randomUUID();
        UUID visionId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description, enabled, is_default,
                     default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'monitor-text', 'LOCAL_MODEL_SERVICE', ?, 'TEXT_GENERATION',
                        4096, 4096, '[]', 'test', TRUE, FALSE, NULL, 0, ?, ?)
                """, textId, platformId, "text-" + textId, now, now);
        jdbcTemplate.update("""
                INSERT INTO model_configurations
                    (id, platform_id, name, provider, model_identifier, model_type,
                     context_window, max_output_tokens, capabilities_json, description, enabled, is_default,
                     default_slot, version, created_at, updated_at)
                VALUES (?, ?, 'monitor-vision', 'LOCAL_MODEL_SERVICE', ?, 'MULTIMODAL',
                        4096, 4096, '[]', 'test', TRUE, FALSE, NULL, 0, ?, ?)
                """, visionId, platformId, "vision-" + visionId, now, now);
        return new UUID[] {textId, visionId};
    }

    /**
     * 创建项目、工作区及会话绑定并按需归档。
     *
     * @param platformId 平台标识
     * @param ownerId 所有者 ID
     * @param modelIds 模型 ID 数组
     * @param name 工作区名称
     * @param archived 是否归档绑定与工作区
     * @param archivedProject 是否归档项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private record WorkspaceSeed(
            String platformId, UUID ownerId, UUID[] modelIds, String name, boolean archived, boolean archivedProject) {
    }

    private void seedWorkspaceBinding(WorkspaceSeed seed) {
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                seed.platformId(), seed.ownerId(), "project-" + seed.name(), "desc", ProjectScenario.QA,
                ProjectType.FOLDER, "test", seed.modelIds()[0], seed.modelIds()[1]));
        if (seed.archivedProject()) project.archive();
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                seed.platformId(), project.getId(), seed.name(), ProjectType.FOLDER, "main", "/tmp/" + UUID.randomUUID(), List.of()));
        if (seed.archived()) workspace.archive();
        SessionBinding binding = new SessionBinding(
                seed.platformId(), project.getId(), workspace.getId(), ProjectScenario.QA, "rt-" + UUID.randomUUID(),
                seed.modelIds()[0], seed.modelIds()[1], "{}", 0L);
        if (seed.archived()) binding.archive();
        bindingRepository.saveAndFlush(binding);
    }

    /**
     * 创建独立快速会话并按需归档。
     *
     * @param platformId 平台标识
     * @param ownerId 所有者 ID
     * @param title 会话标题
     * @param archived 是否归档
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void seedQuickSession(String platformId, UUID ownerId, String title, boolean archived) {
        ConversationSessionWorkspace workspace = sessionWorkspaceRepository.saveAndFlush(
                new ConversationSessionWorkspace(
                        platformId, ownerId, title, ProjectType.BLANK, "main", "_pending/" + UUID.randomUUID(), List.of()));
        ConversationSession session = sessionRepository.saveAndFlush(new ConversationSession(
                platformId, ownerId, workspace.getId(), "rt-q-" + UUID.randomUUID(), UUID.randomUUID().toString(), "fp"));
        session.rename(title);
        if (archived) session.archive();
        sessionRepository.saveAndFlush(session);
    }

/**
     * 按 ID 定向查询仍严格排除其他用户私有记录与归档资源。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void byIdMonitorCandidatesRespectOwnershipAndArchivedFlags() {
        String platformId = "monitor-byid-" + UUID.randomUUID();
        UUID ownerA = saveUser(platformId, "byid-a");
        UUID ownerB = saveUser(platformId, "byid-b");
        UUID[] modelIds = insertModels(platformId);
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "mine-ws", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerB, modelIds, "other-ws", false, false));
        seedWorkspaceBinding(new WorkspaceSeed(platformId, ownerA, modelIds, "arch-ws", true, false));
        seedQuickSession(platformId, ownerA, "mine-q", false);
        seedQuickSession(platformId, ownerB, "other-q", false);

        List<UUID> probeWs = activeWorkspaceIds(platformId, ownerA);
        probeWs.add(workspaceIdByTitle("arch-ws"));
        SessionMonitorCandidateQuery ownerQuery = new SessionMonitorCandidateQuery(platformId, ownerA, false);
        List<WorkspaceMonitorCandidate> wsRows = bindingRepository.findMonitorCandidatesByWorkspaceIds(
                ownerQuery, probeWs, PageRequest.of(0, 10));
        List<QuickMonitorCandidate> qRows = sessionRepository.findMonitorCandidatesBySessionIds(
                ownerQuery, activeQuickIds(platformId, ownerA), PageRequest.of(0, 10));

        assertThat(wsRows).extracting(WorkspaceMonitorCandidate::title).containsExactly("mine-ws");
        assertThat(qRows).extracting(QuickMonitorCandidate::title).containsExactly("mine-q");
    }

    /**
     * 查询管理员范围下当前全部活动工作区 ID 作为可变探测列表。
     *
     * @param platformId 平台标识
     * @param actorId 操作者 ID
     * @return 活动工作区 ID 列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<UUID> activeWorkspaceIds(String platformId, UUID actorId) {
        SessionMonitorCandidateQuery adminQuery = new SessionMonitorCandidateQuery(platformId, actorId, true);
        return new ArrayList<>(bindingRepository.findMonitorCandidates(adminQuery, PageRequest.of(0, 16))
                .stream().map(WorkspaceMonitorCandidate::workspaceId).toList());
    }

    /**
     * 查询管理员范围下当前全部活动快速会话 ID。
     *
     * @param platformId 平台标识
     * @param actorId 操作者 ID
     * @return 活动快速会话 ID 列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<UUID> activeQuickIds(String platformId, UUID actorId) {
        SessionMonitorCandidateQuery adminQuery = new SessionMonitorCandidateQuery(platformId, actorId, true);
        return sessionRepository.findMonitorCandidates(adminQuery, PageRequest.of(0, 16))
                .stream().map(QuickMonitorCandidate::id).toList();
    }

    /**
     * 按工作区名称查找工作区 UUID（测试夹具内唯一）。
     *
     * @param title 工作区名称
     * @return 工作区 UUID
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private UUID workspaceIdByTitle(String title) {
        return workspaceRepository.findAll().stream()
                .filter(w -> title.equals(w.getName())).findFirst().orElseThrow().getId();
    }
}
