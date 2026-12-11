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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpNexumSkillGatewayTest {
    private HttpServer runtime;
    private final AtomicReference<String> registerBody = new AtomicReference<>();
    private final AtomicReference<String> enabledPath = new AtomicReference<>();
    private final AtomicInteger responseStatus = new AtomicInteger(200);

    @BeforeEach
    void setUp() throws IOException {
        runtime = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        runtime.createContext("/api/nexum/skills/register", exchange -> {
            registerBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{\"data\":{\"id\":\"system-design\"}}");
        });
        runtime.createContext("/api/nexum/session/session-1/skills/system-design", exchange -> {
            enabledPath.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            respond(exchange, "{\"data\":{\"id\":\"system-design\",\"enabled\":true}}");
        });
        runtime.start();
    }

    @AfterEach
    void tearDown() {
        runtime.stop(0);
    }

    @Test
    void registersSkillDirectoryAndEnablesItForSession() {
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        String skillId = gateway.register(Path.of("/runtime/workspace/.nexum/skills/system-design"));
        gateway.enable("session-1", skillId);

        assertThat(skillId).isEqualTo("system-design");
        assertThat(registerBody.get()).contains("\"address\":\"/runtime/workspace/.nexum/skills/system-design\"");
        assertThat(enabledPath.get()).isEqualTo("PUT /api/nexum/session/session-1/skills/system-design");
    }

    @Test
    void mapsRuntimeSkillFailureToStableDeliveryError() {
        responseStatus.set(409);
        HttpNexumSkillGateway gateway = new HttpNexumSkillGateway(
                new ObjectMapper(), "http://127.0.0.1:" + runtime.getAddress().getPort(), "runtime-token");

        assertThatThrownBy(() -> gateway.register(Path.of("/runtime/workspace/.nexum/skills/system-design")))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
    }

    private void respond(HttpExchange exchange, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(responseStatus.get(), body.length);
        try (var output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
