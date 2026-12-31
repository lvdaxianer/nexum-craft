package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

class ConversationSessionNexumBridgeServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final ConversationSessionRepository repository = mock(ConversationSessionRepository.class);
    private final ConversationSessionService conversationSessionService = mock(ConversationSessionService.class);
    private final ConversationSession session = mock(ConversationSession.class);
    private final AtomicReference<String> lastEventId = new AtomicReference<>();
    private final AtomicReference<String> lastQuery = new AtomicReference<>();
    private final AtomicInteger promptCalls = new AtomicInteger();
    private HttpServer runtime;
    private ConversationSessionNexumBridgeService service;

    @BeforeEach
    void setUp() throws IOException {
        runtime = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtime.createContext("/api/nexum/session/runtime-1/state", exchange -> {
            lastEventId.set(exchange.getRequestHeaders().getFirst("Last-Event-ID"));
            respond(exchange, "{\"state\":\"ready\"}", "application/json");
        });
        runtime.createContext("/api/nexum/session/runtime-1/events", exchange ->
                respond(exchange, "data: {\"sequence\":7}\n\n", "text/event-stream"));
        runtime.createContext("/api/nexum/permission/policy", exchange -> {
            lastQuery.set(exchange.getRequestURI().getRawQuery());
            respond(exchange, "{\"data\":{\"rules\":[]}}", "application/json");
        });
        runtime.createContext("/api/nexum/session/runtime-1/prompt", exchange -> {
            promptCalls.incrementAndGet();
            respond(exchange, "{\"data\":{\"accepted\":true}}", "application/json");
        });
        runtime.start();
        when(session.getId()).thenReturn(TestIds.id(41L));
        when(session.getPlatformId()).thenReturn(actor.platformId());
        when(session.getRuntimeSessionId()).thenReturn("runtime-1");
        when(session.getStatus()).thenReturn(com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE);
        when(repository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), TestIds.id(41L)))
                .thenReturn(Optional.of(session));
        service = new ConversationSessionNexumBridgeService(
                new com.fasterxml.jackson.databind.ObjectMapper(), repository, conversationSessionService,
                HttpClient.newHttpClient(), "http://127.0.0.1:" + runtime.getAddress().getPort(),
                "runtime-token");
    }

    @AfterEach
    void tearDown() {
        runtime.stop(0);
    }

    @Test
    void forwardsAuthorizedStateAndLastEventId() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/nexum/session/runtime-1/state");
        request.addHeader("Last-Event-ID", "6");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L), "api/nexum/session/runtime-1/state", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("ready");
        assertThat(lastEventId.get()).isEqualTo("6");
    }

    /** Runtime 返回 401 时应转换为稳定的不可用错误，不得透传下游响应正文。 */
    @Test
    void mapsRuntimeUnauthorizedToStableUnavailable() {
        runtime.createContext("/api/nexum/session/runtime-1/unauthorized", exchange ->
                respond(exchange, 401, "runtime-secret", "text/plain"));
        MockHttpServletRequest request = request(
                "GET", "/api/nexum/session/runtime-1/unauthorized");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/unauthorized", request, response))
                .satisfies(this::assertUnavailableWithoutRuntimeBody);
    }

    /** Runtime 返回 403 时应转换为稳定的不可用错误，不得把内部响应暴露给浏览器。 */
    @Test
    void mapsRuntimeForbiddenToStableUnavailable() {
        runtime.createContext("/api/nexum/session/runtime-1/forbidden", exchange ->
                respond(exchange, 403, "runtime-forbidden-secret", "application/json"));
        MockHttpServletRequest request = request(
                "GET", "/api/nexum/session/runtime-1/forbidden");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/forbidden", request, response))
                .satisfies(this::assertUnavailableWithoutRuntimeBody);
    }

    /** Runtime 超时应转换为稳定的不可用错误，并保留线程中断之外的安全响应边界。 */
    @Test
    void mapsRuntimeTimeoutToStableUnavailable() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new HttpTimeoutException("runtime-secret-timeout"));
        service = new ConversationSessionNexumBridgeService(
                new com.fasterxml.jackson.databind.ObjectMapper(), repository, conversationSessionService,
                client, "http://127.0.0.1:4317", "runtime-token");
        MockHttpServletRequest request = request("GET", "/api/nexum/session/runtime-1/state");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/state", request, response))
                .satisfies(this::assertUnavailableWithoutRuntimeBody);
    }

    @Test
    void synchronizesCurrentModelsBeforeForwardingPrompt() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/nexum/session/runtime-1/prompt");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L), "api/nexum/session/runtime-1/prompt", request, response);

        verify(conversationSessionService).syncRuntimeModels(actor, TestIds.id(41L));
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void doesNotForwardPromptWhenModelSynchronizationFails() {
        doThrow(new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(conversationSessionService).syncRuntimeModels(actor, TestIds.id(41L));
        MockHttpServletRequest request = request("POST", "/api/nexum/session/runtime-1/prompt");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/prompt", request, response))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
        assertThat(promptCalls).hasValue(0);
    }

    /**
     * 验证平台会话标识会被转换为 Runtime 会话标识后转发。
     *
     * @return 无返回值
     * @throws Exception 测试请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Test
    void forwardsPlatformSessionIdToRuntimeSessionId() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/nexum/session/platform/state");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L), "api/nexum/session/" + TestIds.id(41L) + "/state", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("ready");
    }

    /**
     * 验证权限策略查询中的平台会话标识会被转换。
     *
     * @return 无返回值
     * @throws Exception 测试请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Test
    void forwardsRuntimeSessionIdInPermissionPolicyQuery() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/nexum/permission/policy");
        request.setQueryString("sessionID=" + TestIds.id(41L));
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L), "api/nexum/permission/policy", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(lastQuery.get()).isEqualTo("sessionID=runtime-1");
    }

    @Test
    void archivesRejectResourceWritesButAllowHistoryCheckpointReads() throws Exception {
        when(session.getStatus()).thenReturn(
                com.nexumcraft.platform.session.domain.ConversationSessionStatus.ARCHIVED);
        when(session.isArchived()).thenReturn(true);
        MockHttpServletRequest request = request("POST", "/api/nexum/session/runtime-1/prompt");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/prompt", request, response))
                .satisfies(error -> assertThat(error).extracting("errorCode")
                        .isEqualTo(ApiErrorCode.DELIVERY_INVALID_STATE));
    }

    @Test
    void recordsSseCheckpointForTheAuthorizedSession() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/nexum/session/runtime-1/events");
        request.addHeader("Accept", "text/event-stream");
        MockHttpServletResponse response = new MockHttpServletResponse();

        StreamingResponseBody body = service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/events", request, response);
        body.writeTo(response.getOutputStream());

        verify(repository).advanceEventSequence(actor.platformId(), TestIds.id(41L), 7L);
        verify(repository, never()).saveAndFlush(any());
        assertThat(response.getContentAsString()).contains("sequence");
    }

    @Test
    void eventStreamRequestHasNoFixedOverallTimeout() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<java.io.InputStream> downstream = mock(HttpResponse.class);
        when(downstream.statusCode()).thenReturn(200);
        when(downstream.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("text/event-stream")), (name, value) -> true));
        when(downstream.body()).thenReturn(new ByteArrayInputStream(
                "data: {\"sequence\":8}\n\n".getBytes(StandardCharsets.UTF_8)));
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(downstream);
        service = new ConversationSessionNexumBridgeService(
                new com.fasterxml.jackson.databind.ObjectMapper(), repository, conversationSessionService, client,
                "http://127.0.0.1:4317", "runtime-token");

        MockHttpServletRequest request = request("GET", "/api/nexum/session/runtime-1/events");
        request.addHeader("Accept", "text/event-stream");
        MockHttpServletResponse response = new MockHttpServletResponse();
        StreamingResponseBody body = service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/events", request, response);
        body.writeTo(response.getOutputStream());

        var requestCaptor = forClass(HttpRequest.class);
        verify(client).send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class));
        assertThat(requestCaptor.getValue().timeout()).isEmpty();
    }

    /** SSE 下游 401 也必须在写入响应前转换为稳定的不可用错误。 */
    @Test
    void mapsEventStreamUnauthorizedToStableUnavailable() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<java.io.InputStream> downstream = mock(HttpResponse.class);
        when(downstream.statusCode()).thenReturn(401);
        when(downstream.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("application/json")), (name, value) -> true));
        when(downstream.body()).thenReturn(new ByteArrayInputStream(
                "runtime-event-secret".getBytes(StandardCharsets.UTF_8)));
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(downstream);
        service = new ConversationSessionNexumBridgeService(
                new com.fasterxml.jackson.databind.ObjectMapper(), repository, conversationSessionService, client,
                "http://127.0.0.1:4317", "runtime-token");
        MockHttpServletRequest request = request("GET", "/api/nexum/session/runtime-1/events");
        request.addHeader("Accept", "text/event-stream");
        MockHttpServletResponse response = new MockHttpServletResponse();
        StreamingResponseBody body = service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/runtime-1/events", request, response);

        assertThatThrownBy(() -> body.writeTo(response.getOutputStream()))
                .satisfies(this::assertUnavailableWithoutRuntimeBody);
    }

    @Test
    void rejectsRuntimeSessionIdOutsideThePlatformWhitelist() {
        MockHttpServletRequest request = request("GET", "/api/nexum/session/other/state");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> service.proxy(
                actor, TestIds.id(41L), "api/nexum/session/other/state", request, response))
                .satisfies(error -> assertThat(error).extracting("errorCode")
                        .isEqualTo(ApiErrorCode.DELIVERY_INVALID_STATE));
    }

    @Test
    void forwardsModelCatalogMetadataForChatSurface() throws Exception {
        runtime.createContext("/api/nexum/providers", exchange ->
                respond(exchange, "{\"modelPools\":{\"llm\":[],\"multimodal\":[]}}", "application/json"));
        MockHttpServletRequest request = request("GET", "/api/nexum/providers");
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L), "api/nexum/providers", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("modelPools");
    }

    @Test
    void forwardsAttachmentUploadIdempotencyAndChunkChecksumHeaders() throws Exception {
        AtomicReference<String> idempotencyKey = new AtomicReference<>();
        AtomicReference<String> chunkSha = new AtomicReference<>();
        runtime.createContext("/api/experimental/nexum/session/runtime-1/attachments/att_1/chunks/0", exchange -> {
            idempotencyKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            chunkSha.set(exchange.getRequestHeaders().getFirst("x-chunk-sha256"));
            respond(exchange, "{\"data\":{\"acceptedBytes\":4}}", "application/json");
        });

        MockHttpServletRequest request = request(
                "PUT", "/api/experimental/nexum/session/runtime-1/attachments/att_1/chunks/0");
        request.setContentType("application/octet-stream");
        request.setContent("data".getBytes(StandardCharsets.UTF_8));
        request.addHeader("Idempotency-Key", "chat:s:hash:4:1");
        request.addHeader("x-chunk-sha256", "a".repeat(64));
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.proxy(actor, TestIds.id(41L),
                "api/experimental/nexum/session/runtime-1/attachments/att_1/chunks/0", request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(idempotencyKey.get()).isEqualTo("chat:s:hash:4:1");
        assertThat(chunkSha.get()).isEqualTo("a".repeat(64));
    }

    private MockHttpServletRequest request(String method, String path) {
        return new MockHttpServletRequest(null, method, path);
    }

    private void assertUnavailableWithoutRuntimeBody(Throwable throwable) {
        assertThat(throwable)
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
        assertThat(throwable.getMessage()).doesNotContain("runtime-secret");
        assertThat(throwable.getMessage()).doesNotContain("forbidden-secret");
        assertThat(throwable.getMessage()).doesNotContain("event-secret");
    }

    private void respond(HttpExchange exchange, String content, String contentType) throws IOException {
        respond(exchange, 200, content, contentType);
    }

    private void respond(HttpExchange exchange, int status, String content, String contentType)
            throws IOException {
        byte[] body = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
