package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpNexumSkillGatewayTest {
    private HttpServer runtime;
    private final AtomicReference<String> registerBody = new AtomicReference<>();
    private final AtomicReference<String> unregisterPath = new AtomicReference<>();
    private final AtomicReference<String> sessionBody = new AtomicReference<>();
    private final AtomicReference<String> sessionMethod = new AtomicReference<>();
    private final AtomicReference<String> sessionPath = new AtomicReference<>();
    private final List<String> sessionOperations = new ArrayList<>();
    private final AtomicInteger responseStatus = new AtomicInteger(200);

    @BeforeEach
    void setUp() throws IOException {
        runtime = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtime.createContext("/api/nexum/skills/register", exchange -> {
            registerBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"data\":{\"name\":\"system-design\"}}");
        });
        runtime.createContext("/api/nexum/skills/system-design", exchange -> {
            unregisterPath.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            respond(exchange, "");
        });
        runtime.createContext("/api/nexum/session/session-1/skills", exchange -> {
            sessionMethod.set(exchange.getRequestMethod());
            sessionPath.set(exchange.getRequestURI().toString());
            sessionOperations.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            sessionBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"data\":[]}");
        });
        runtime.start();
    }

    @AfterEach
    void tearDown() {
        runtime.stop(0);
    }

    @Test
    void registersGlobalSkillWithNameAndPath() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.registerGlobal("system-design", Path.of("/runtime/global-skills/system-design"));

        assertThat(registerBody.get()).contains("\"name\":\"system-design\"");
        assertThat(registerBody.get()).contains("\"path\":\"/runtime/global-skills/system-design\"");
        assertThat(registerBody.get()).doesNotContain("address");
    }

    @Test
    void unregistersGlobalSkillByName() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.unregisterGlobal("system-design");

        assertThat(unregisterPath.get()).isEqualTo("DELETE /api/nexum/skills/system-design");
    }

    @Test
    void addsPrivateSkillsToSessionAsBatchSources() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.addToSession("session-1", java.util.List.of(
                new NexumSkillGateway.SessionSkillSource(
                        "system-design", Path.of("/runtime/workspace/.nexum/skills/system-design")),
                new NexumSkillGateway.SessionSkillSource(
                        "commit", Path.of("/runtime/workspace/.nexum/skills/commit"))));

        assertThat(sessionBody.get()).contains("\"name\":\"system-design\"");
        assertThat(sessionBody.get()).contains("\"name\":\"commit\"");
        assertThat(sessionBody.get()).contains("/runtime/workspace/.nexum/skills/system-design");
    }

    @Test
    void mapsRuntimeSkillFailureToStableDeliveryError() {
        responseStatus.set(409);
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        assertThatThrownBy(() -> gateway.registerGlobal(
                "system-design", Path.of("/runtime/global-skills/system-design")))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
    }

    @Test
    void reconcilesStalePersonalSkillsWithDeleteAndAddsCurrentSkillsWithPost() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.replacePersonalSessionSkills("session-1", java.util.List.of("old-skill"), java.util.List.of(
                new NexumSkillGateway.SessionSkillSource(
                        "personal-review", Path.of("/runtime/workspace/.nexum/skills/personal/review"))));

        assertThat(sessionMethod.get()).isEqualTo("POST");
        assertThat(sessionPath.get()).isEqualTo("/api/nexum/session/session-1/skills");
        assertThat(sessionOperations).containsExactly(
                "DELETE /api/nexum/session/session-1/skills/old-skill",
                "POST /api/nexum/session/session-1/skills");
        assertThat(sessionBody.get()).startsWith("[");
        assertThat(sessionBody.get()).contains("\"name\":\"personal-review\"");
        assertThat(sessionBody.get()).contains("/runtime/workspace/.nexum/skills/personal/review");
    }

    @Test
    void sendsDeleteForPreviousPersonalSkillWhenCurrentCollectionIsEmpty() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        gateway.replacePersonalSessionSkills("session-1", java.util.List.of("old-skill"), java.util.List.of());

        assertThat(sessionMethod.get()).isEqualTo("DELETE");
        assertThat(sessionPath.get()).isEqualTo("/api/nexum/session/session-1/skills/old-skill");
    }

    private void respond(HttpExchange exchange, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(responseStatus.get(), body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
