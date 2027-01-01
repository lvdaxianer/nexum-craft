package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.model.service.ModelCredentialCipher;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPromptRenderer.RepositoryContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpNexumSessionGatewayTest {
    private HttpServer runtime;
    private final AtomicReference<String> sessionRequestBody = new AtomicReference<>();
    private final AtomicReference<String> sessionUpdateRequestBody = new AtomicReference<>();
    private final AtomicReference<String> forkRequestBody = new AtomicReference<>();
    private final List<String> modelSyncRequestBodies = new CopyOnWriteArrayList<>();
    private final AtomicBoolean delayRuntimeResponse = new AtomicBoolean();
    private final AtomicBoolean deleteReturnsNotFound = new AtomicBoolean();
    private final AtomicBoolean sessionReturnsNotFound = new AtomicBoolean();
    private final AtomicBoolean sessionReturnsLegacyUpdateFailure = new AtomicBoolean();
    private final AtomicBoolean cancelReturnsNotFound = new AtomicBoolean();
    private final AtomicBoolean cancelReturnsConflict = new AtomicBoolean();
    private final AtomicReference<String> cancelRequestMethod = new AtomicReference<>();
    private final AtomicReference<String> cancelAuthorization = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        runtime = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtime.createContext("/api/nexum/session", exchange -> {
            sessionRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if ("DELETE".equals(exchange.getRequestMethod()) && deleteReturnsNotFound.get()) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            if (delayRuntimeResponse.get()) {
                try {
                    Thread.sleep(200L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            respond(exchange);
        });
        runtime.createContext("/api/nexum/session/session-1", exchange -> {
            sessionUpdateRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (sessionReturnsNotFound.get()) {
                String errorCode = sessionReturnsLegacyUpdateFailure.get()
                        ? "NEXUM_SESSION_UPDATE_FAILED" : "NEXUM_SESSION_NOT_FOUND";
                int status = sessionReturnsLegacyUpdateFailure.get() ? 500 : 404;
                byte[] body = ("{\"errorCode\":\"" + errorCode + "\",\"message\":\"Session 不存在\"}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
                return;
            }
            respond(exchange);
        });
        runtime.createContext("/api/nexum/session/session-1/fork", exchange -> {
            forkRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange);
        });
        runtime.createContext("/api/nexum/session/session-1/cancel", exchange -> {
            cancelRequestMethod.set(exchange.getRequestMethod());
            cancelAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            exchange.getRequestBody().readAllBytes();
            if (cancelReturnsNotFound.get()) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            if (cancelReturnsConflict.get()) {
                byte[] body = "{\"errorCode\":\"NEXUM_SESSION_CANCEL_CONFLICT\",\"message\":\"Session 当前状态不允许取消\"}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(409, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
                return;
            }
            respond(exchange);
        });
        runtime.createContext("/api/nexum/plugins/token-usage/activate", this::respond);
        runtime.start();
    }

    @AfterEach
    void tearDown() {
        runtime.stop(0);
    }

    @Test
    void createsSessionThroughStableNexumProtocolPath() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        NexumSessionResult result = gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.QA,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2")));

        assertThat(result.sessionId()).isEqualTo("session-1");
        assertThat(sessionRequestBody.get()).contains("\"userId\":\"" + TestIds.id(7L) + "\"");
        assertThat(sessionRequestBody.get()).contains("\"projectId\":\"" + TestIds.id(1L) + "\"");
        assertThat(sessionRequestBody.get()).contains("\"goalMode\":true");
        assertThat(sessionRequestBody.get()).doesNotContain("sessionSkills");
    }

    @Test
    void createsSessionWithPrivateTemplateSkills() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.QA,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"), "问答工作区", ProjectType.FOLDER,
                null, null, java.util.List.of(
                        new NexumSkillGateway.SessionSkillSource(
                                "system-design", Path.of("/data/1/2/.nexum/skills/system-design")))));

        assertThat(sessionRequestBody.get()).contains("\"sessionSkills\"");
        assertThat(sessionRequestBody.get()).contains("\"name\":\"system-design\"");
        assertThat(sessionRequestBody.get()).contains("/data/1/2/.nexum/skills/system-design");
    }

    @Test
    void synchronizesSpringModelsBeforeCreatingSession() {
        runtime.createContext("/api/experimental/nexum/models", exchange -> {
            modelSyncRequestBodies.add(new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange);
        });
        ModelConfiguration text = model(TestIds.id(3L), "text-model", "http://text.example/v1", 65536, 32768);
        ModelConfiguration multimodal = model(TestIds.id(4L), "vision-model", "http://vision.example/v1", 131072, 65536);
        ModelConfigurationRepository models = mock(ModelConfigurationRepository.class);
        when(models.findByPlatformIdAndId("platform-1", TestIds.id(3L))).thenReturn(Optional.of(text));
        when(models.findByPlatformIdAndId("platform-1", TestIds.id(4L))).thenReturn(Optional.of(multimodal));
        ModelCredentialCipher cipher = mock(ModelCredentialCipher.class);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), models, cipher,
                "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        NexumSessionResult result = gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.QA,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2")));

        assertThat(result.sessionId()).isEqualTo("session-1");
        assertThat(modelSyncRequestBodies).anyMatch(body -> body.contains("\"contextWindow\":65536")
                && body.contains("\"maxOutputTokens\":32768"));
        assertThat(modelSyncRequestBodies).anyMatch(body -> body.contains("\"contextWindow\":131072")
                && body.contains("\"maxOutputTokens\":65536"));
    }

    /** 创建 Runtime Session 时必须携带服务端渲染的内置提示词，用户内容只能追加。 */
    @Test
    void sendsBuiltInAndTemplatePromptAsSessionPromptBeforeUserPrompt() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"),
                "代码工作区", ProjectType.GIT, "模板必须先读取 system-design Skill", "本次只补充接口文档"));

        String body = sessionRequestBody.get();
        assertThat(body).contains("\"sessionPrompt\"");
        assertThat(body).doesNotContain("\"systemPrompt\"");
        assertThat(body).contains("代码工作区");
        assertThat(body).contains("/data/1/2");
        assertThat(body).contains("references/");
        assertThat(body).contains("模板必须先读取 system-design Skill");
        assertThat(body).contains("本次只补充接口文档");
        assertThat(body.indexOf("references/")).isLessThan(body.indexOf("模板必须先读取 system-design Skill"));
        assertThat(body.indexOf("模板必须先读取 system-design Skill"))
                .isLessThan(body.indexOf("本次只补充接口文档"));
    }

    @Test
    void updatesExistingSessionWithTemplatePromptAsSessionPrompt() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.updatePrompt("session-1", new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"),
                "代码工作区", ProjectType.GIT, "模板提示词", null));

        assertThat(sessionUpdateRequestBody.get()).contains("\"sessionPrompt\"");
        assertThat(sessionUpdateRequestBody.get()).contains("模板提示词");
        assertThat(sessionUpdateRequestBody.get()).doesNotContain("\"systemPrompt\"");
    }

    @Test
    void synchronizesModelsWithoutUpdatingExistingSessionPrompt() {
        runtime.createContext("/api/experimental/nexum/models", exchange -> {
            modelSyncRequestBodies.add(new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange);
        });
        ModelConfiguration text = model(TestIds.id(3L), "text-model", "http://text.example/v1");
        ModelConfiguration multimodal = model(TestIds.id(4L), "vision-model", "http://vision.example/v1");
        ModelConfigurationRepository models = mock(ModelConfigurationRepository.class);
        when(models.findByPlatformIdAndId("platform-1", TestIds.id(3L))).thenReturn(Optional.of(text));
        when(models.findByPlatformIdAndId("platform-1", TestIds.id(4L))).thenReturn(Optional.of(multimodal));
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), models, mock(ModelCredentialCipher.class),
                "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.syncModels(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), null, TestIds.id(2L), ProjectScenario.CUSTOM,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/session")));

        assertThat(modelSyncRequestBodies).hasSize(3);
        assertThat(sessionUpdateRequestBody.get()).isNull();
    }

    @Test
    void identifiesMissingRuntimeSessionForRecovery() {
        sessionReturnsNotFound.set(true);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        assertThatThrownBy(() -> gateway.updatePrompt("session-1", new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"))))
                .isInstanceOf(NexumSessionMissingException.class)
                .satisfies(error -> {
                    ProjectException exception = (ProjectException) error;
                    assertThat(exception.getErrorCode()).isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
                    assertThat(exception.getDetails().get("reason").toString())
                            .contains("Runtime Session 不存在");
                });
    }

    @Test
    void identifiesLegacyMissingRuntimeSessionForRecovery() {
        sessionReturnsNotFound.set(true);
        sessionReturnsLegacyUpdateFailure.set(true);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        assertThatThrownBy(() -> gateway.updatePrompt("session-1", new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"))))
                .isInstanceOf(NexumSessionMissingException.class);
    }

    @Test
    void sendsIndependentRepositoryBoundariesToRuntimePrompt() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.DELIVERY,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"), "代码工作区", ProjectType.GIT,
                null, null, List.of(), List.of(
                        new RepositoryContext(
                                "https://git.example.com/team/frontend.git", "前端", "main", "frontend", "PENDING"),
                        new RepositoryContext(
                                "https://git.example.com/team/backend.git", "后端", "develop", "backend", "PENDING"))));

        assertThat(sessionRequestBody.get()).contains("git/frontend/");
        assertThat(sessionRequestBody.get()).contains("git/backend/");
        assertThat(sessionRequestBody.get()).contains("只重试失败仓库");
    }

    @Test
    void createsProjectlessSessionWithoutFabricatingProjectContext() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), null, TestIds.id(2L), ProjectScenario.CUSTOM,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/session"), "快速会话", ProjectType.FOLDER,
                null, "请先总结", java.util.List.of()));

        assertThat(sessionRequestBody.get()).doesNotContain("\"projectId\"");
        assertThat(sessionRequestBody.get()).contains("\"workspaceId\":\"" + TestIds.id(2L) + "\"");
        assertThat(sessionRequestBody.get()).contains("请先总结");
    }

    @Test
    void forksAndDeletesThroughTheServerSideRuntimeBoundary() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        NexumSessionResult result = gateway.fork("session-1", Path.of("/data/fork"), "Fork 会话");
        gateway.delete(result.sessionId());

        assertThat(result.sessionId()).isEqualTo("session-1");
        assertThat(forkRequestBody.get()).contains("/data/fork");
    }

    @Test
    void treatsMissingRuntimeSessionAsAlreadyDeleted() {
        deleteReturnsNotFound.set(true);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.delete("session-1");
    }

    @Test
    void cancelsRuntimeSessionThroughAuthenticatedPostAndTreatsMissingAsIdempotent() {
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.cancel("session-1");

        assertThat(cancelRequestMethod.get()).isEqualTo("POST");
        assertThat(cancelAuthorization.get()).isEqualTo("Bearer runtime-token");

        cancelReturnsNotFound.set(true);
        gateway.cancel("session-1");
    }

    @Test
    void translatesRuntimeCancelConflictToStableRetryableError() {
        cancelReturnsConflict.set(true);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        assertThatThrownBy(() -> gateway.cancel("session-1"))
                .isInstanceOf(ProjectException.class)
                .satisfies(error -> {
                    ProjectException exception = (ProjectException) error;
                    assertThat(exception.getErrorCode()).isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
                    assertThat(exception.getDetails().get("reason").toString())
                            .isEqualTo("Runtime 会话取消失败");
                });
    }

    @Test
    void translatesRuntimeTimeoutWithinTheConfiguredBoundary() {
        delayRuntimeResponse.set(true);
        HttpNexumSessionGateway gateway = new HttpNexumSessionGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(),
                "runtime-token", Duration.ofMillis(20));

        assertThatThrownBy(() -> gateway.getOrCreate(new NexumSessionRequest(
                "platform-1", TestIds.id(7L), TestIds.id(1L), TestIds.id(2L), ProjectScenario.QA,
                TestIds.id(3L), TestIds.id(4L), Path.of("/data/1/2"))))
                .isInstanceOf(ProjectException.class);
    }

    private ModelConfiguration model(UUID id, String name, String accessUrl) {
        return model(id, name, accessUrl, 65536);
    }

    private ModelConfiguration model(UUID id, String name, String accessUrl, int contextWindow) {
        return model(id, name, accessUrl, contextWindow, Math.min(contextWindow, 32768));
    }

    private ModelConfiguration model(
            UUID id, String name, String accessUrl, int contextWindow, int maxOutputTokens) {
        ModelConfiguration model = mock(ModelConfiguration.class);
        when(model.getId()).thenReturn(id);
        when(model.getModel()).thenReturn(name);
        when(model.getAccessUrl()).thenReturn(accessUrl);
        when(model.getApiKeyCiphertext()).thenReturn(null);
        when(model.getContextWindow()).thenReturn(contextWindow);
        when(model.getMaxOutputTokens()).thenReturn(maxOutputTokens);
        return model;
    }

    private void respond(HttpExchange exchange) throws IOException {
        byte[] body = "{\"data\":{\"id\":\"session-1\"}}".getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
