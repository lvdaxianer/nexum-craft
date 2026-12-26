package com.nexumcraft.platform.delivery.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class DeliveryNexumBridgeServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private HttpServer runtimeServer;
    private Path workspaceRoot;

    @BeforeEach
    void setUp() throws IOException {
        workspaceRoot = Files.createTempDirectory("nexum-bridge-workspaces-");
        runtimeServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtimeServer.start();
    }

    @AfterEach
    void tearDown() throws IOException {
        runtimeServer.stop(0);
        if (Files.exists(workspaceRoot)) {
            try (var paths = Files.walk(workspaceRoot)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException exception) {
                        throw new IllegalStateException(exception);
                    }
                });
            }
        }
    }

    @Test
    void createsRuntimeSessionThroughBridgeAndBindsItToRound() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        runtimeServer.createContext("/api/nexum/session", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 200, "application/json",
                    "{\"data\":{\"id\":\"session-1\"},\"meta\":{\"protocolVersion\":\"nexum.runtime.v1\",\"traceId\":\"trace-1\"}}");
        });
        runtimeServer.createContext("/api/nexum/plugins/token-usage/activate", exchange -> respond(
                exchange, 200, "application/json", "{\"data\":{\"sessionID\":\"session-1\"}}"));

        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request("POST", "api/nexum/session",
                "{\"directory\":\"client-controlled\",\"name\":\"需求会话\",\"mode\":\"build\"}");
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(42L), "api/nexum/session", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("session-1");
        assertThat(authorization.get()).isEqualTo("Bearer runtime-token");
        assertThat(requestBody.get()).contains(workspaceRoot.resolve("workspace-1").toString());
        assertThat(requestBody.get()).doesNotContain("client-controlled");
        assertThat(requestBody.get()).contains("\"userId\":\"" + TestIds.id(7L) + "\"");
        assertThat(requestBody.get()).contains("\"goalMode\":true");
        verify(workflow).bindNexumSession(actor, TestIds.id(42L), "session-1");
    }

    @Test
    void overridesClientGoalModeWhenCreatingRuntimeSession() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        runtimeServer.createContext("/api/nexum/session", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "application/json", "{\"data\":{\"id\":\"session-1\"}}");
        });
        runtimeServer.createContext("/api/nexum/plugins/token-usage/activate", exchange -> respond(
                exchange, 200, "application/json", "{\"data\":{\"sessionID\":\"session-1\"}}"));

        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request("POST", "api/nexum/session",
                "{\"directory\":\"client-controlled\",\"mode\":\"build\",\"goalMode\":false}");
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(42L), "api/nexum/session", request, response);

        assertThat(requestBody.get()).contains("\"goalMode\":true");
        assertThat(requestBody.get()).doesNotContain("\"goalMode\":false");
    }

    @Test
    void proxiesSseAndRecordsTheHighestEventSequence() throws Exception {
        runtimeServer.createContext("/api/nexum/session/session-1/events", exchange -> respond(
                exchange,
                200,
                "text/event-stream; charset=utf-8",
                "event: assistant.text\nid: event-7\ndata: {\"sessionID\":\"session-1\",\"sequence\":7,\"type\":\"assistant.text\",\"data\":{\"content\":\"ok\"}}\n\n"));

        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        round.bindNexumSession("session-1");
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request("GET", "api/nexum/session/session-1/events?afterSequence=4", null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(42L), "api/nexum/session/session-1/events", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).startsWith("text/event-stream");
        assertThat(response.getContentAsString()).contains("\"sequence\":7");
        verify(workflow).recordNexumSequence(actor, TestIds.id(42L), 7L);
    }

    @Test
    void rejectsARequestForAnotherSessionBeforeForwarding() {
        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        round.bindNexumSession("session-1");
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request("GET", "api/nexum/session/foreign/state", null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> bridge.proxy(actor, TestIds.id(42L),
                "api/nexum/session/foreign/state", request, response))
                .isInstanceOf(DeliveryException.class);
    }

    @Test
    void forwardsModelCatalogMetadataForChatSurface() throws Exception {
        runtimeServer.createContext("/api/nexum/providers", exchange -> respond(
                exchange, 200, "application/json", "{\"modelPools\":{\"llm\":[],\"multimodal\":[]}}"));
        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        round.bindNexumSession("session-1");
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request("GET", "api/nexum/providers", null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        bridge.proxy(actor, TestIds.id(42L), "api/nexum/providers", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("modelPools");
    }

    @Test
    void forwardsAttachmentUploadIdempotencyAndChunkChecksumHeaders() throws Exception {
        AtomicReference<String> idempotencyKey = new AtomicReference<>();
        AtomicReference<String> chunkSha = new AtomicReference<>();
        runtimeServer.createContext("/api/experimental/nexum/session/session-1/attachments/att_1/chunks/0", exchange -> {
            idempotencyKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            chunkSha.set(exchange.getRequestHeaders().getFirst("x-chunk-sha256"));
            respond(exchange, 200, "application/json", "{\"data\":{\"acceptedBytes\":4}}");
        });
        DeliveryWorkflowService workflow = mock(DeliveryWorkflowService.class);
        DeliveryRound round = new DeliveryRound("platform-1", "workspace-1", TestIds.id(11L));
        round.bindNexumSession("session-1");
        when(workflow.snapshot(eq(actor), eq(TestIds.id(42L)))).thenReturn(snapshot(round));
        DeliveryNexumBridgeService bridge = bridge(workflow);

        MockHttpServletRequest request = request(
                "PUT", "api/experimental/nexum/session/session-1/attachments/att_1/chunks/0", "data");
        request.setContentType("application/octet-stream");
        request.addHeader("Idempotency-Key", "chat:s:hash:4:1");
        request.addHeader("x-chunk-sha256", "a".repeat(64));

        bridge.proxy(actor, TestIds.id(42L),
                "api/experimental/nexum/session/session-1/attachments/att_1/chunks/0",
                request, new MockHttpServletResponse());

        assertThat(idempotencyKey.get()).isEqualTo("chat:s:hash:4:1");
        assertThat(chunkSha.get()).isEqualTo("a".repeat(64));
    }

    private DeliveryNexumBridgeService bridge(DeliveryWorkflowService workflow) {
        return new DeliveryNexumBridgeService(
                new ObjectMapper(),
                workflow,
                HttpClient.newHttpClient(),
                "http://127.0.0.1:" + runtimeServer.getAddress().getPort(),
                "runtime-token",
                workspaceRoot.toString());
    }

    private DeliverySnapshot snapshot(DeliveryRound round) {
        return new DeliverySnapshot(
                new DeliveryMaterial("platform-1", "workspace-1", "需求", "正文"),
                round,
                java.util.List.of(),
                java.util.List.of());
    }

    private MockHttpServletRequest request(String method, String uri, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/" + uri);
        request.setQueryString(uri.contains("?") ? uri.substring(uri.indexOf('?') + 1) : null);
        if (body != null) {
            request.setContentType("application/json");
            request.setContent(body.getBytes(StandardCharsets.UTF_8));
        }
        return request;
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
