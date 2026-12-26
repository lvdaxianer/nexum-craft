package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.session.web.SessionMonitorPageResponse;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * 会话监控有界短 TTL 缓存、同键单飞加载与每目标最近成功快照缓存。
 * 缓存键包含平台与主体范围，所有可变结构由同一把短临界区锁保护。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Component
public class SessionMonitorCache {
    private static final float LOAD_FACTOR = 0.75f;

    private final Supplier<Instant> nowSupplier;
    private final long ttlMillis;
    private final long jitterMaxMillis;
    private final Object lock = new Object();
    private final LinkedHashMap<SessionMonitorQuerySpec, TimedPage> pageCache;
    private final LinkedHashMap<String, RuntimeMonitorSnapshot> lastKnownByKey;
    private final Map<SessionMonitorQuerySpec, CompletableFuture<SessionMonitorPageResponse>> inFlight;

    /**
     * Spring 默认构造器：使用系统 UTC 时间与标准 TTL/抖动参数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorCache() {
        this(Instant::now, SessionMonitorConstants.CACHE_TTL_MS, SessionMonitorConstants.CACHE_MAX_JITTER_MS);
    }

    /**
     * 可注入时钟与 TTL 的测试构造器。
     *
     * @param nowSupplier 当前时间供应器
     * @param ttlMillis 缓存基础有效期毫秒
     * @param jitterMaxMillis 缓存随机抖动上限毫秒
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorCache(Supplier<Instant> nowSupplier, long ttlMillis, long jitterMaxMillis) {
        this.nowSupplier = nowSupplier;
        this.ttlMillis = ttlMillis;
        this.jitterMaxMillis = Math.max(0L, jitterMaxMillis);
        int hashCapacity = (int) (SessionMonitorConstants.CACHE_MAX_ENTRIES / LOAD_FACTOR) + 1;
        this.pageCache = new LinkedHashMap<>(hashCapacity, LOAD_FACTOR, true);
        this.lastKnownByKey = new LinkedHashMap<>(hashCapacity, LOAD_FACTOR, true);
        this.inFlight = new HashMap<>(16, LOAD_FACTOR);
    }

    /**
     * 查询仍在 TTL 内的页面缓存。
     *
     * @param spec 查询范围键
     * @return 命中且未过期的页面或空 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public Optional<SessionMonitorPageResponse> findPage(SessionMonitorQuerySpec spec) {
        synchronized (lock) {
            TimedPage entry = pageCache.get(spec);
            if (entry == null || !isBeforeExpiry(entry.expiresAt())) {
                // 未命中或已过期时清除残留项并返回空 Optional。
                if (entry != null) pageCache.remove(spec);
                return Optional.empty();
            }
            return Optional.of(entry.page());
        }
    }

    /**
     * 按查询键合并并发加载：同一时刻同键只有首个调用方真正执行 loader。
     *
     * @param spec 查询范围键
     * @param loader 异步加载器供应函数
     * @return 多个调用方共享的同一个结果 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public CompletableFuture<SessionMonitorPageResponse> singleFlight(
            SessionMonitorQuerySpec spec,
            Supplier<CompletableFuture<SessionMonitorPageResponse>> loader) {
        CompletableFuture<SessionMonitorPageResponse> shared = new CompletableFuture<>();
        synchronized (lock) {
            CompletableFuture<SessionMonitorPageResponse> existing = inFlight.get(spec);
            if (existing != null) {
                // 已有在途重载时直接复用，避免重复回源。
                return existing;
            }
            inFlight.put(spec, shared);
        }
        CompletableFuture<SessionMonitorPageResponse> loaded = invokeLoader(loader);
        loaded.whenComplete((page, error) -> finishFlight(spec, shared, page, error));
        return shared;
    }

    /**
     * 记录目标最近一次成功读取的 Runtime 快照。
     *
     * @param monitorKey 监控稳定键
     * @param snapshot 成功快照
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public void recordSuccess(String monitorKey, RuntimeMonitorSnapshot snapshot) {
        synchronized (lock) {
            lastKnownByKey.remove(monitorKey);
            evictEldestIfFull(this.lastKnownByKey);
            lastKnownByKey.put(monitorKey, snapshot);
        }
    }

    /**
     * 查询目标最近成功快照供超时降级复用。
     *
     * @param monitorKey 监控稳定键
     * @return 最近成功快照或空 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public Optional<RuntimeMonitorSnapshot> lastKnown(String monitorKey) {
        synchronized (lock) {
            RuntimeMonitorSnapshot snapshot = lastKnownByKey.get(monitorKey);
            return Optional.ofNullable(snapshot);
        }
    }

    /**
     * 执行 loader 并捕获同步 RuntimeException 转为失败 future。
     *
     * @param loader loader 供应器
     * @return 非空加载 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private CompletableFuture<SessionMonitorPageResponse> invokeLoader(
            Supplier<CompletableFuture<SessionMonitorPageResponse>> loader) {
        try {
            return loader.get();
        } catch (RuntimeException exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    /**
     * 完成单飞共享 future：先移出在途记录并写入缓存，再在锁外唤醒等待者。
     *
     * @param spec 查询键
     * @param shared 共享占位 future
     * @param page 加载成功的页面
     * @param error 加载异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void finishFlight(
            SessionMonitorQuerySpec spec,
            CompletableFuture<SessionMonitorPageResponse> shared,
            SessionMonitorPageResponse page,
            Throwable error) {
        boolean isSuccess = error == null && page != null;
        synchronized (lock) {
            inFlight.remove(spec);
            if (isSuccess) {
                // 成功结果写入带随机抖动 TTL 的有界 LRU 缓存。
                evictEldestIfFull(pageCache);
                pageCache.put(spec, new TimedPage(page, nowSupplier.get().plusMillis(ttlMillis + jitterMillis())));
            }
        }
        if (isSuccess) {
            shared.complete(page);
        } else {
            shared.completeExceptionally(error != null ? error
                    : new IllegalStateException("monitor page loader returned empty page"));
        }
    }

    /**
     * 判断当前时间是否早于缓存过期时间。
     *
     * @param expiresAt 过期时刻
     * @return 未过期返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private boolean isBeforeExpiry(Instant expiresAt) {
        return nowSupplier.get().isBefore(expiresAt);
    }

    /**
     * 计算带抖动的毫秒偏移量。
     *
     * @return 非负抖动毫秒
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private long jitterMillis() {
        if (jitterMaxMillis == 0L) {
            return 0L;
        }
        return ThreadLocalRandom.current().nextLong(jitterMaxMillis + 1L);
    }

    /**
     * 访问顺序 LRU 映射容量达到上限时淘汰最久未访问/最早条目。
     *
     * @param map 待淘汰的有界 LinkedHashMap
     * @param <K> 键类型
     * @param <V> 值类型
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private <K, V> void evictEldestIfFull(LinkedHashMap<K, V> map) {
        if (map.size() >= SessionMonitorConstants.CACHE_MAX_ENTRIES && !map.isEmpty()) {
            // 仅在超限时移除头部一个条目，保证容量不越过上限。
            var iterator = map.entrySet().iterator();
            iterator.next();
            iterator.remove();
        }
    }

    /**
     * 带过期时间的页面缓存条目。
     *
     * @param page 缓存页面
     * @param expiresAt 过期时间
     */
    private record TimedPage(SessionMonitorPageResponse page, Instant expiresAt) {
    }
}
