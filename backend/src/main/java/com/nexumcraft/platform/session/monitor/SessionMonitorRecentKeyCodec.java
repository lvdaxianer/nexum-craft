package com.nexumcraft.platform.session.monitor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 监控最近目标键解析与规范化工具：仅接受带合法 UUID 后缀的已知来源前缀，统一输出小写 UUID 规范键。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class SessionMonitorRecentKeyCodec {
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final int INITIAL_CAPACITY = 16;
    private static final List<String> PREFIXES = List.of(
            SessionMonitorConstants.WORKSPACE_KEY_PREFIX, SessionMonitorConstants.QUICK_KEY_PREFIX);

    /**
     * 工具类禁止实例化。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorRecentKeyCodec() {
    }

    /**
     * 规范化原始键列表：过滤非法项、按首次出现顺序去重并截取前 RECENT_KEYS_MAX 个。
     *
     * @param rawKeys 原始请求键列表（可空）
     * @return 不可变规范键列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static List<String> normalize(List<String> rawKeys) {
        // 空输入或空列表直接返回空结果，避免无意义集合分配
        if (rawKeys == null || rawKeys.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> deduplicated = new LinkedHashSet<>(INITIAL_CAPACITY);
        for (String raw : rawKeys) {
            // 单项非法仅跳过，不阻塞同批其余合法键解析
            canonicalize(raw).ifPresent(deduplicated::add);
        }
        return deduplicated.stream().limit(SessionMonitorConstants.RECENT_KEYS_MAX).toList();
    }

    /**
     * 从规范键列表提取工作区 UUID 集合。
     *
     * @param canonicalKeys 规范键列表
     * @return 工作区 ID 列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static List<UUID> workspaceIds(List<String> canonicalKeys) {
        return extractIds(canonicalKeys, SessionMonitorConstants.WORKSPACE_KEY_PREFIX);
    }

    /**
     * 从规范键列表提取快速会话 UUID 集合。
     *
     * @param canonicalKeys 规范键列表
     * @return 快速会话 ID 列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static List<UUID> quickIds(List<String> canonicalKeys) {
        return extractIds(canonicalKeys, SessionMonitorConstants.QUICK_KEY_PREFIX);
    }

    /**
     * 按指定前缀提取 UUID 后缀并转换（输入假定已经过 normalize 或容错解析失败即跳过）。
     *
     * @param keys 键列表
     * @param prefix 来源前缀
     * @return UUID 列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static List<UUID> extractIds(List<String> keys, String prefix) {
        // 空键集合直接返回空 UUID 列表
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>(keys.size());
        for (String key : keys) {
            // 仅处理匹配指定前缀且后缀合法的键
            if (key != null && key.startsWith(prefix)) {
                parseUuid(key.substring(prefix.length())).ifPresent(ids::add);
            }
        }
        return List.copyOf(ids);
    }

    /**
     * 将单项原始字符串规范化为来源前缀加小写 UUID 的键。
     *
     * @param raw 原始字符串
     * @return 合法规范键 Optional 或空 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static Optional<String> canonicalize(String raw) {
        // 空白原始字符串不可能是合法监控键
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        for (String prefix : PREFIXES) {
            // 命中任一已知来源前缀后解析其后 UUID 段
            if (trimmed.startsWith(prefix)) {
                return parseUuid(trimmed.substring(prefix.length()))
                        .map(uuid -> prefix + uuid.toString());
            }
        }
        return Optional.empty();
    }

    /**
     * 严格按 36 位标准 UUID 格式解析字符串。
     *
     * @param suffix 候选 UUID 字符串
     * @return 解析成功的 UUID 或空 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static Optional<UUID> parseUuid(String suffix) {
        // 非标准 36 位 UUID 格式直接判为非法后缀
        if (suffix == null || !UUID_PATTERN.matcher(suffix).matches()) {
            return Optional.empty();
        }
        return Optional.of(UUID.fromString(suffix));
    }

}
