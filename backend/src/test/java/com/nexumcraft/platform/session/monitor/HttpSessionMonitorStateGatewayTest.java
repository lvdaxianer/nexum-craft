package com.nexumcraft.platform.session.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * 使用真实本地 HTTP 服务验证 Runtime 状态网关的协议解析、超时、并发信号量与失败包装。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class HttpSessionMonitorStateGatewayTest {
    private HttpServer server;
    private ExecutorService serverExecutor;

    /**
     * 清理测试 HTTP 服务与线程。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
        if (serverExecutor != null) serverExecutor.shutdownNow();
    }

    /**
     * 正确解析 data envelope 内的会话状态、待办数量、目标进展与游标。
     *
     * @throws Exception 异步等待或 IO 异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void parsesRuntimeStateEnvelopeIntoSnapshot() throws Exception {
        String body = """
                {"code":"OK","data":{
                  "session":{"id":"rt-ok","status":"running"},
                  "task":{"status":"running","taskStartedAt":"2026-12-26T10:00:00Z"},
                  "pendingPermissions":[{"id":"p1","action":"bash","resource":"git push"}],
                  "pendingQuestions":[{"id":"q1"}],
                  "goals":[{"goalID":"g1","status":"active","progress":"已完成索引分析"}],
                  "lastSequence":42
                }}
                """;
        HttpSessionMonitorStateGateway gateway = gateway(startServer(exchange -> respond(exchange, 200, body)), config(1200, 1500, 2));

        RuntimeMonitorSnapshot snapshot = gateway.fetchState("rt-ok").get(2, TimeUnit.SECONDS);
        assertThat(snapshot.sessionStatus()).isEqualTo("running");
        assertThat(snapshot.pendingCount()).isEqualTo(2);
        assertThat(snapshot.permissionSummary()).contains("bash");
        assertThat(snapshot.goalProgress()).isEqualTo("已完成索引分析");
        assertThat(snapshot.taskStatus()).isEqualTo("running");
        assertThat(snapshot.taskStartedAt()).isEqualTo(Instant.parse("2026-12-26T10:00:00Z"));
        assertThat(snapshot.lastSequence()).isEqualTo(42L);
    }

    /**
     * 服务端超时未响应时 future 在整体超时预算内以超时类型失败完成。
     *
     * @throws Exception 异步等待异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void timesOutSlowDownstreamWithinOverallBudget() throws Exception {
        HttpSessionMonitorStateGateway gateway = gateway(
                startServer(exchange -> respondSlowly(exchange, 1500, 200)), config(300, 500, 2));
        long startedAt = System.nanoTime();

        Object outcome = gateway.fetchState("slow-session").handle((value, error) -> error).get(2, TimeUnit.SECONDS);
        long elapsedMs = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
        assertThat(outcome).isInstanceOf(RuntimeMonitorFetchException.class);
        assertThat(((RuntimeMonitorFetchException) outcome).isTimeout()).isTrue();
        assertThat(elapsedMs).isLessThan(1200L);
    }

    /**
     * 下游返回非 2xx 时 future 异常完成且不伪造运行状态。
     *
     * @throws Exception 异步等待异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void failsFutureOnNonSuccessHttpStatus() throws Exception {
        HttpSessionMonitorStateGateway gateway = gateway(
                startServer(exchange -> respond(exchange, 503, "{\"message\":\"down\"}")), config(1200, 1500, 2));

        Object outcome = gateway.fetchState("broken-session").handle((value, error) -> error).get(2, TimeUnit.SECONDS);
        assertThat(outcome).isInstanceOf(RuntimeMonitorFetchException.class);
        assertThat(((RuntimeMonitorFetchException) outcome).isTimeout()).isFalse();
    }

    /**
     * 信号量并发上限为 1 时第二个请求立即走降级失败而不排队占用资源。
     *
     * @throws Exception 并发同步异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void rejectsWhenConcurrentBulkheadIsExhausted() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        HttpSessionMonitorStateGateway gateway = gateway(startServer(exchange -> {
            entered.countDown();
            awaitLatch(release);
            respond(exchange, 200, "{\"data\":{\"session\":{\"status\":\"idle\"},\"lastSequence\":1}}");
        }), config(1200, 1500, 1));

        var first = gateway.fetchState("first");
        assertThat(entered.await(1, TimeUnit.SECONDS)).isTrue();
        Object secondOutcome = gateway.fetchState("second").handle((value, error) -> error).get(1, TimeUnit.SECONDS);
        assertThat(secondOutcome).isInstanceOf(RuntimeMonitorFetchException.class);
        release.countDown();
        assertThat(first.get(2, TimeUnit.SECONDS).sessionStatus()).isEqualTo("idle");
    }

    /**
     * 生产监控容量至少允许 15 个长任务同时查询状态，不能因默认 bulkhead 过小而拒绝会话。
     *
     * @throws Exception 并发同步或异步等待异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void acceptsFifteenConcurrentMonitorRequestsAtProductionCapacity() throws Exception {
        CountDownLatch entered = new CountDownLatch(15);
        CountDownLatch release = new CountDownLatch(1);
        HttpSessionMonitorStateGateway gateway = gateway(startServer(exchange -> {
            entered.countDown();
            awaitLatch(release);
            respond(exchange, 200, "{\"data\":{\"session\":{\"status\":\"running\"},\"lastSequence\":1}}");
        }), config(1200, 1500, SessionMonitorConstants.MAX_CONCURRENT_RUNTIME_CALLS));
        List<CompletableFuture<RuntimeMonitorSnapshot>> calls = new ArrayList<>();

        for (int index = 0; index < 15; index++) {
            calls.add(gateway.fetchState("long-session-" + index));
        }

        try {
            assertThat(entered.await(1, TimeUnit.SECONDS))
                    .as("15 个长任务的监控状态查询都应进入下游，而不是被 bulkhead 拒绝")
                    .isTrue();
        } finally {
            release.countDown();
        }

        for (CompletableFuture<RuntimeMonitorSnapshot> call : calls) {
            assertThat(call.get(2, TimeUnit.SECONDS).sessionStatus()).isEqualTo("running");
        }
    }

    /**
     * 在测试等待栅栏处限时等待并处理中断标记。
     *
     * @param latch 需要等待的栅栏
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void awaitLatch(CountDownLatch latch) {
        try {
            latch.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 构造测试网关配置。
     *
     * @param requestTimeoutMs 请求超时毫秒
     * @param overallTimeoutMs 整体超时毫秒
     * @param maxConcurrent 最大并发在途调用数
     * @return 网关配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorGatewayConfig config(long requestTimeoutMs, long overallTimeoutMs, int maxConcurrent) {
        return new SessionMonitorGatewayConfig(
                baseUrl(), "", Duration.ofMillis(requestTimeoutMs), Duration.ofMillis(overallTimeoutMs),
                maxConcurrent, 800L);
    }

    /**
     * 构造网关实例。
     *
     * @param server 本地测试服务
     * @param config 网关配置
     * @return 状态网关
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private HttpSessionMonitorStateGateway gateway(HttpServer server, SessionMonitorGatewayConfig config) {
        this.server = server;
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).build();
        return new HttpSessionMonitorStateGateway(new ObjectMapper(), client, config);
    }

    /**
     * 启动随机端口本地 HTTP 服务。
     *
     * @param handler 请求处理器
     * @return 已启动服务
     * @throws IOException 端口绑定失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private HttpServer startServer(HttpHandler handler) throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        httpServer.createContext("/", handler);
        serverExecutor = Executors.newCachedThreadPool();
        httpServer.setExecutor(serverExecutor);
        httpServer.start();
        this.server = httpServer;
        return httpServer;
    }

    /**
     * 返回当前服务基础地址。
     *
     * @return http://127.0.0.1:port 地址
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /**
     * 写入固定 HTTP 响应。
     *
     * @param exchange HTTP 交换对象
     * @param status HTTP 状态码
     * @param body 响应体
     * @throws IOException 写出异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    /**
     * 延迟指定毫秒后写出响应（模拟慢下游）。
     *
     * @param exchange HTTP 交换对象
     * @param sleepMs 延迟毫秒
     * @param status HTTP 状态码
     * @throws IOException 写出异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void respondSlowly(HttpExchange exchange, long sleepMs, int status) throws IOException {
        try {
            Thread.sleep(sleepMs);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        respond(exchange, status, "{\"data\":{\"session\":{\"status\":\"idle\"},\"lastSequence\":1}}");
    }
}
