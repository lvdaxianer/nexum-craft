package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.web.TraceContext;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期对账并消费所有平台工作区的同步 outbox。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Component
public class WorkspaceSyncScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(WorkspaceSyncScheduler.class);
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceSyncReconciliationService reconciliationService;
    private final WorkspaceSyncWorker worker;
    private final String platformId;

    /**
     * 创建同步调度器。
     *
     * @param workspaceRepository 工作区仓储
     * @param reconciliationService 对账服务
     * @param worker 同步 worker
     * @param platformProperties 平台配置
     */
    public WorkspaceSyncScheduler(
            WorkspaceRepository workspaceRepository,
            WorkspaceSyncReconciliationService reconciliationService,
            WorkspaceSyncWorker worker,
            com.nexumcraft.platform.common.config.PlatformProperties platformProperties) {
        this.workspaceRepository = workspaceRepository;
        this.reconciliationService = reconciliationService;
        this.worker = worker;
        this.platformId = platformProperties.getPlatformId();
    }

    /**
     * 执行一次全平台工作区对账和同步。
     */
    @Scheduled(
            initialDelayString = "${nexum.workspace.version.sync-initial-delay:60s}",
            fixedDelayString = "${nexum.workspace.version.sync-interval}")
    public void synchronize() {
        TraceContext.bind(TraceContext.resolve(null));
        try {
            for (WorkspaceConfiguration workspace : workspaceRepository.findByPlatformIdOrderByIdDesc(platformId)) {
                synchronizeWorkspace(workspace);
            }
        } finally {
            TraceContext.clear();
        }
    }

    private void synchronizeWorkspace(WorkspaceConfiguration workspace) {
        try {
            reconciliationService.reconcile(platformId, workspace.getId());
            worker.processBatch(platformId, workspace.getId());
        } catch (RuntimeException exception) {
            LOG.error("workspace synchronization failed workspaceId={}", workspace.getId(), exception);
        }
    }
}
