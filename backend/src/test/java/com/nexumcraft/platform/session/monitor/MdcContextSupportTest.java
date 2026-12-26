package com.nexumcraft.platform.session.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

/**
 * 验证异步回调 MDC 快照包装器正确传播并在执行后清理线程上下文。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class MdcContextSupportTest {
    /**
     * 清理测试线程 MDC。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    /**
     * 在干净工作线程执行后 MDC 被清空且不残留快照 traceId。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void restoresSnapshotInsideCallbackAndClearsAfterwards() {
        MDC.clear();
        Map<String, String> snapshot = Map.of("traceId", "trace-monitor-001", "userId", "user-1");
        assertThat(MDC.get("traceId")).isNull();

        MdcContextSupport.run(snapshot, () -> {
            assertThat(MDC.get("traceId")).isEqualTo("trace-monitor-001");
            assertThat(MDC.get("userId")).isEqualTo("user-1");
        });

        assertThat(MDC.get("traceId")).isNull();
        assertThat(MDC.getCopyOfContextMap()).isNull();
    }

    /**
     * 嵌套在外部已有 MDC 的线程上执行后恢复原外部上下文而不是误删调用方上下文。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void preservesPreviousOuterContextAfterNestedCall() {
        MDC.put("traceId", "outer-trace");
        String innerValue = MdcContextSupport.call(
                Map.of("traceId", "inner-trace"), () -> MDC.get("traceId"));

        assertThat(innerValue).isEqualTo("inner-trace");
        assertThat(MDC.get("traceId")).isEqualTo("outer-trace");
    }
}
