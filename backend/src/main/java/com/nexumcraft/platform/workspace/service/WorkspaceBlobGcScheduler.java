package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 按平台定期执行 workspace blob GC。 */
@Component
public class WorkspaceBlobGcScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(WorkspaceBlobGcScheduler.class);

    private final WorkspaceBlobGarbageCollector collector;
    private final String platformId;

    /** 创建 blob GC 调度器。 */
    public WorkspaceBlobGcScheduler(
            WorkspaceBlobGarbageCollector collector,
            PlatformProperties platformProperties) {
        this.collector = collector;
        this.platformId = platformProperties.getPlatformId();
    }

    /** 执行一批过期且无引用的 blob 回收。 */
    @Scheduled(
            initialDelayString = "${nexum.workspace.version.gc-initial-delay:1h}",
            fixedDelayString = "${nexum.workspace.version.gc-interval:1h}")
    public void collect() {
        TraceContext.bind(TraceContext.resolve(null));
        try {
            collector.collect(platformId);
        } catch (RuntimeException exception) {
            LOG.error("workspace blob garbage collection failed", exception);
        } finally {
            TraceContext.clear();
        }
    }
}
