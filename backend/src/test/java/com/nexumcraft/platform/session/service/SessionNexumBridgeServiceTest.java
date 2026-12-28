package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SessionNexumBridgeServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private HttpServer runtime;

    @BeforeEach
    void setUp() throws IOException {
        runtime = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtime.start();
    }

    @AfterEach
    void tearDown() { runtime.stop(0); }

    @Test
    void forwardsSseOnlyForTheBoundSessionAndPersistsHighestSequence() throws Exception {
        runtime.createContext("/api/nexum/session/session-1/events", exchange -> respond(
                exchange, 200, "text/event-stream; charset=utf-8",
                "data: {\"sequence\":7,\"type\":\"transport.heartbeat\"}\n\n"));
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        MockHttpServletRequest request = request("GET", "api/nexum/session/session-1/events");
        request.addHeader("Accept", "text/event-stream");
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(9L), "api/nexum/session/session-1/events", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"sequence\":7");
        verify(bindings).recordEventSequence(actor, TestIds.id(9L), 7L);
    }

    @Test
    void forwardsSseWhenCheckpointPersistenceFailsAfterCommit() throws Exception {
        runtime.createContext("/api/nexum/session/session-1/events", exchange -> respond(
                exchange, 200, "text/event-stream; charset=utf-8",
                "data: {\"sequence\":7,\"type\":\"transport.heartbeat\"}\n\n"));
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        doThrow(new DataIntegrityViolationException("checkpoint write failed"))
                .when(bindings).recordEventSequence(actor, TestIds.id(9L), 7L);
        SessionNexumBridgeService bridge = bridge(bindings);

        MockHttpServletRequest request = request("GET", "api/nexum/session/session-1/events");
        request.addHeader("Accept", "text/event-stream");
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(9L), "api/nexum/session/session-1/events", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("\"sequence\":7");
        verify(bindings).recordEventSequence(actor, TestIds.id(9L), 7L);
    }

    @Test
    void rejectsAnotherSessionBeforeCallingRuntime() {
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        assertThatThrownBy(() -> bridge.proxy(actor, TestIds.id(9L),
                "api/nexum/session/foreign/state", request("GET", "api/nexum/session/foreign/state"),
                new MockHttpServletResponse()))
                .isInstanceOf(com.nexumcraft.platform.project.service.ProjectException.class);
    }

    @Test
    void forwardsModelCatalogMetadataForChatSurface() throws Exception {
        AtomicReference<String> forwardedPath = new AtomicReference<>();
        runtime.createContext("/api/nexum/providers", exchange -> {
            forwardedPath.set(exchange.getRequestURI().getPath());
            respond(exchange, 200, "application/json", "{\"modelPools\":{\"llm\":[],\"multimodal\":[]}}");
        });
        runtime.createContext("/api/experimental/nexum/models", exchange -> {
            forwardedPath.set(exchange.getRequestURI().getPath());
            respond(exchange, 200, "application/json", "{\"models\":[]}");
        });
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        for (String path : new String[]{"api/nexum/providers", "api/experimental/nexum/models"}) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            bridge.proxy(actor, TestIds.id(9L), path, request("GET", path), response);

            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(forwardedPath.get()).isEqualTo("/" + path);
        }
    }

    @Test
    void forwardsAttachmentUploadIdempotencyAndChunkChecksumHeaders() throws Exception {
        AtomicReference<String> idempotencyKey = new AtomicReference<>();
        AtomicReference<String> chunkSha = new AtomicReference<>();
        runtime.createContext("/api/experimental/nexum/session/session-1/attachments/att_1/chunks/0", exchange -> {
            idempotencyKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            chunkSha.set(exchange.getRequestHeaders().getFirst("x-chunk-sha256"));
            respond(exchange, 200, "application/json", "{\"data\":{\"acceptedBytes\":4}}");
        });
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        MockHttpServletRequest request = request(
                "PUT", "api/experimental/nexum/session/session-1/attachments/att_1/chunks/0");
        request.setContentType("application/octet-stream");
        request.setContent("data".getBytes(StandardCharsets.UTF_8));
        request.addHeader("Idempotency-Key", "chat:s:hash:4:1");
        request.addHeader("x-chunk-sha256", "a".repeat(64));

        bridge.proxy(actor, TestIds.id(9L), request.getRequestURI().substring(1),
                request, new MockHttpServletResponse());

        assertThat(idempotencyKey.get()).isEqualTo("chat:s:hash:4:1");
        assertThat(chunkSha.get()).isEqualTo("a".repeat(64));
    }

    /**
     * 验证附件限制只读元数据请求经桥接白名单放行并转发。
     *
     * @throws IOException 本地模拟 Runtime 响应失败时抛出
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void forwardsAttachmentLimitsMetadataPath() throws IOException {
        AtomicReference<String> forwardedPath = new AtomicReference<>();
        runtime.createContext("/api/experimental/nexum/attachment-limits", exchange -> {
            forwardedPath.set(exchange.getRequestURI().getPath());
            respond(exchange, 200, "application/json", "{\"data\":{\"maxFileBytes\":104857600}}");
        });
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        MockHttpServletResponse response = new MockHttpServletResponse();
        String path = "api/experimental/nexum/attachment-limits";
        bridge.proxy(actor, TestIds.id(9L), path, request("GET", path), response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(forwardedPath.get()).isEqualTo("/" + path);
    }

    @Test
    void synchronizesCurrentModelCredentialsBeforeForwardingPrompt() throws Exception {
        runtime.createContext("/api/nexum/session/session-1/prompt", exchange ->
                respond(exchange, 200, "application/json", "{\"data\":{\"accepted\":true}}"));
        SessionBindingService bindings = mock(SessionBindingService.class);
        when(bindings.getRequired(actor, TestIds.id(9L))).thenReturn(binding());
        SessionNexumBridgeService bridge = bridge(bindings);

        MockHttpServletResponse response = new MockHttpServletResponse();
        bridge.proxy(actor, TestIds.id(9L),
                "api/nexum/session/session-1/prompt", request("POST", "api/nexum/session/session-1/prompt"),
                response);

        verify(bindings).syncRuntimeModels(actor, TestIds.id(9L));
        assertThat(response.getStatus()).isEqualTo(200);
    }

    private SessionBinding binding() {
        return new SessionBinding("platform-1", TestIds.id(7L), TestIds.id(9L), ProjectScenario.QA,
                "session-1", TestIds.id(11L), TestIds.id(13L), "{}", 0L);
    }

    private SessionNexumBridgeService bridge(SessionBindingService bindings) {
        return new SessionNexumBridgeService(new ObjectMapper(), bindings, HttpClient.newHttpClient(),
                "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");
    }

    private MockHttpServletRequest request(String method, String uri) {
        return new MockHttpServletRequest(method, "/" + uri);
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }
}
