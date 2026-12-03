package com.nexumcraft.platform.model.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import com.nexumcraft.platform.model.domain.ModelType;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 通过服务端网络探测模型连接、认证和能力元数据。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Service
public class ModelProbeService {
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final Logger LOG = LoggerFactory.getLogger(ModelProbeService.class);
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(REQUEST_TIMEOUT).build();
    private final ObjectMapper objectMapper;
    private final ModelCredentialCipher credentialCipher;

    /**
     * 创建探测服务。
     *
     * @param objectMapper JSON 解析器
     * @param credentialCipher 凭据解密器
     */
    public ModelProbeService(ObjectMapper objectMapper, ModelCredentialCipher credentialCipher) {
        this.objectMapper = objectMapper;
        this.credentialCipher = credentialCipher;
    }

    /**
     * 探测模型连接。
     *
     * @param model 模型配置
     * @return 探测结果
     */
    public ModelProbeResult probe(ModelConfiguration model) {
        return probe(model.getAccessUrl(), model.getModel(), model.getApiKeyCiphertext());
    }

    /**
     * 探测尚未落库的模型配置。
     *
     * @param accessUrl 服务访问地址
     * @param model 模型标识
     * @param apiKeyCiphertext API Key 密文
     * @return 探测结果
     */
    public ModelProbeResult probe(String accessUrl, String model, String apiKeyCiphertext) {
        Instant checkedAt = Instant.now();
        long started = System.nanoTime();
        String target = safeTarget(accessUrl, model);
        LOG.debug("[模型探测] request method=GET url={} startedAt={}", target, checkedAt);
        if (accessUrl == null || accessUrl.isBlank()) {
            return result(ModelProbeStatus.FAILED, started, checkedAt, false, null, List.of(), "请先配置访问 URL");
        }
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder()
                    .uri(URI.create(buildModelUrl(accessUrl, model)))
                    .timeout(REQUEST_TIMEOUT).GET();
            String apiKey = credentialCipher.decrypt(apiKeyCiphertext);
            if (apiKey != null && !apiKey.isBlank()) {
                request.header("Authorization", "Bearer " + apiKey);
            }
            HttpResponse<String> response = httpClient.send(
                    request.build(), HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            LOG.debug("[模型探测] response status={} endedAt={} latencyMs={}",
                    statusCode, Instant.now(), elapsedMs(started));
            if (statusCode == 401 || statusCode == 403) {
                return result(ModelProbeStatus.AUTH_FAILED, started, checkedAt, false, null, List.of(), "API Key 无效或无权限");
            }
            if (statusCode == 404) {
                return result(ModelProbeStatus.MODEL_NOT_FOUND, started, checkedAt, false, null, List.of(), "未找到目标模型");
            }
            if (statusCode < 200 || statusCode >= 300) {
                return result(ModelProbeStatus.FAILED, started, checkedAt, false, null, List.of(), "服务返回 HTTP " + statusCode);
            }
            JsonNode body = objectMapper.readTree(response.body());
            List<ModelCapability> capabilities = detectCapabilities(body);
            ModelType type = capabilities.stream().anyMatch(capability ->
                    capability == ModelCapability.IMAGE_INPUT || capability == ModelCapability.IMAGE_UNDERSTANDING)
                    ? ModelType.MULTIMODAL : ModelType.TEXT_GENERATION;
            String message = capabilities.isEmpty() ? "连接成功，服务未返回能力元数据" : "模型连接正常";
            return result(ModelProbeStatus.SUCCESS, started, checkedAt, true, type, capabilities, message);
        } catch (java.net.http.HttpTimeoutException exception) {
            LOG.warn("[模型探测] request timeout method=GET url={}", target, exception);
            return result(ModelProbeStatus.TIMEOUT, started, checkedAt, false, null, List.of(), "探测超时");
        } catch (java.net.ConnectException exception) {
            LOG.warn("[模型探测] request unreachable method=GET url={}", target, exception);
            return result(ModelProbeStatus.UNREACHABLE, started, checkedAt, false, null, List.of(), "服务地址不可达");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("[模型探测] request interrupted method=GET url={}", target, exception);
            return result(ModelProbeStatus.FAILED, started, checkedAt, false, null, List.of(), "探测被中断");
        } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
            LOG.warn("[模型探测] request failed method=GET url={}", target, exception);
            return result(ModelProbeStatus.FAILED, started, checkedAt, false, null, List.of(), "模型探测失败");
        }
    }

    private long elapsedMs(long started) {
        return Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
    }

    private String safeTarget(String accessUrl, String model) {
        if (accessUrl == null || accessUrl.isBlank()) {
            return "<empty>";
        }
        try {
            URI uri = URI.create(accessUrl.trim());
            String base = new URI(uri.getScheme(), uri.getRawAuthority(), uri.getPath(), null, null)
                    .toString().replaceAll("/+$", "");
            return base + "/models/" + model;
        } catch (IllegalArgumentException | URISyntaxException exception) {
            return "<invalid-url>";
        }
    }

    private ModelProbeResult result(ModelProbeStatus status, long started, Instant checkedAt,
            boolean found, ModelType type, List<ModelCapability> capabilities, String message) {
        long latencyMs = Math.max(0L, (System.nanoTime() - started) / 1_000_000L);
        return new ModelProbeResult(status, latencyMs, found, type, capabilities, checkedAt, message);
    }

    private String buildModelUrl(String accessUrl, String model) {
        String base = accessUrl.trim().replaceAll("/+$", "");
        if (base.endsWith("/models")) {
            return base + "/" + model;
        }
        return base + "/models/" + model;
    }

    private List<ModelCapability> detectCapabilities(JsonNode body) {
        Set<ModelCapability> capabilities = EnumSet.noneOf(ModelCapability.class);
        capabilities.add(ModelCapability.TEXT_INPUT);
        inspectText(body, capabilities);
        return new ArrayList<>(capabilities);
    }

    private void inspectText(JsonNode node, Set<ModelCapability> capabilities) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isTextual()) {
            String text = node.asText().toLowerCase(Locale.ROOT).replace('_', '-');
            if (text.contains("image")) {
                capabilities.add(ModelCapability.IMAGE_INPUT);
                capabilities.add(ModelCapability.IMAGE_UNDERSTANDING);
            }
            if (text.contains("tool")) {
                capabilities.add(ModelCapability.TOOL_CALLING);
            }
            return;
        }
        if (node.isObject()) {
            node.fields().forEachRemaining(entry -> {
                String key = entry.getKey().toLowerCase(Locale.ROOT).replace('_', '-');
                JsonNode value = entry.getValue();
                String text = value.isTextual() ? value.asText().toLowerCase(Locale.ROOT) : "";
                if (key.contains("image") || text.contains("image")) {
                    capabilities.add(ModelCapability.IMAGE_INPUT);
                    capabilities.add(ModelCapability.IMAGE_UNDERSTANDING);
                }
                if (key.contains("tool") || key.contains("function") || text.contains("tool")) {
                    capabilities.add(ModelCapability.TOOL_CALLING);
                }
                if (key.contains("stream") && value.asBoolean(false)) {
                    capabilities.add(ModelCapability.STREAMING);
                }
                inspectText(value, capabilities);
            });
        } else if (node.isArray()) {
            node.forEach(item -> inspectText(item, capabilities));
        }
    }
}
