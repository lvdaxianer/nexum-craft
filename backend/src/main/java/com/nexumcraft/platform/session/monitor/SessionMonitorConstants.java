package com.nexumcraft.platform.session.monitor;

/**
 * 会话监控聚合接口的超时、容量、分页与默认文案常量。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class SessionMonitorConstants {
    /** 默认页码（0 起始）。 */
    public static final int DEFAULT_PAGE = 0;
    /** 默认每页条数。 */
    public static final int DEFAULT_SIZE = 10;
    /** 单页最大条数上限。 */
    public static final int MAX_SIZE = 10;
    /** 每个来源候选 SQL 的最大扫描条数（生成 LIMIT）。 */
    public static final int CANDIDATE_LIMIT_PER_SOURCE = 16;
    /** 单批参与状态聚合的最大候选总数。 */
    public static final int MAX_CANDIDATES = 32;
    /** 单次请求允许传入的最近目标键最大数量。 */
    public static final int RECENT_KEYS_MAX = 10;
    /** 卡片进展文本服务端截断长度。 */
    public static final int PROGRESS_TEXT_MAX_LENGTH = 120;

    /** Runtime HTTP 连接超时毫秒。 */
    public static final long CONNECT_TIMEOUT_MS = 800L;
    /** Runtime HTTP 请求/读取超时毫秒。 */
    public static final long REQUEST_TIMEOUT_MS = 1200L;
    /** 单次 Runtime 调用整体超时毫秒。 */
    public static final long OVERALL_CALL_TIMEOUT_MS = 1400L;
    /** 整批状态并发聚合等待超时毫秒。 */
    public static final long OVERALL_BATCH_TIMEOUT_MS = 1800L;
    /** 服务层等待单飞结果在批次超时外预留的收尾毫秒。 */
    public static final long SERVICE_WAIT_BUFFER_MS = 200L;

    /** 下游 Runtime 并发在途请求信号量上限（覆盖 15 个长任务并保留 1 个余量）。 */
    public static final int MAX_CONCURRENT_RUNTIME_CALLS = 16;
    /** 慢响应告警阈值毫秒。 */
    public static final long SLOW_CALL_THRESHOLD_MS = 800L;

    /** 页面快照缓存基础 TTL 毫秒。 */
    public static final long CACHE_TTL_MS = 2500L;
    /** 页面快照缓存随机抖动上限毫秒。 */
    public static final long CACHE_MAX_JITTER_MS = 400L;
    /** 页面缓存与最近目标快照缓存最大条目数。 */
    public static final int CACHE_MAX_ENTRIES = 256;

    /** Runtime 会话运行中状态字符串。 */
    public static final String RUNTIME_STATUS_RUNNING = "running";
    /** Runtime 会话失败状态字符串。 */
    public static final String RUNTIME_STATUS_FAILED = "failed";
    /** Runtime 会话完成状态字符串。 */
    public static final String RUNTIME_STATUS_COMPLETED = "completed";
    /** Runtime 会话取消状态字符串。 */
    public static final String RUNTIME_STATUS_CANCELLED = "cancelled";
    /** Runtime Goal 激活状态字符串。 */
    public static final String GOAL_STATUS_ACTIVE = "active";

    /** 默认运行中进展文案。 */
    public static final String PROGRESS_RUNNING_DEFAULT = "任务运行中";
    /** 默认待审批进展文案。 */
    public static final String PROGRESS_APPROVAL_DEFAULT = "等待批准后继续执行";
    /** 默认待提问进展文案。 */
    public static final String PROGRESS_QUESTION_DEFAULT = "等待回答后继续执行";
    /** 默认失败进展文案。 */
    public static final String PROGRESS_FAILED_DEFAULT = "任务执行失败，可打开查看详情";
    /** 默认已完成进展文案。 */
    public static final String PROGRESS_COMPLETED_DEFAULT = "任务已完成";
    /** 默认已取消进展文案。 */
    public static final String PROGRESS_CANCELLED_DEFAULT = "任务已取消";
    /** 默认空闲进展文案。 */
    public static final String PROGRESS_IDLE_DEFAULT = "最近活跃会话";

    /** 缓存键来源分隔符。 */
    public static final String KEY_SEPARATOR = ":";
    /** 工作区来源键前缀。 */
    public static final String WORKSPACE_KEY_PREFIX = "workspace:";
    /** 快速会话来源键前缀。 */
    public static final String QUICK_KEY_PREFIX = "quick:";

    /**
     * 工具常量类禁止实例化。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorConstants() {
    }
}
