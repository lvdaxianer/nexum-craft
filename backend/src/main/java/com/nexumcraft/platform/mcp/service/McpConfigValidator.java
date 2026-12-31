package com.nexumcraft.platform.mcp.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.nexumcraft.platform.mcp.domain.McpConfig;
import com.nexumcraft.platform.mcp.domain.McpTransportType;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * MCP JSON 配置解析器和安全边界校验器。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Component
public class McpConfigValidator {
    private static final int MAX_CONFIG_BYTES = 256 * 1024;
    private static final int MAX_NAME_LENGTH = 128;
    private static final int MAX_DESCRIPTION_LENGTH = 500;
    private static final int MAX_COLLECTION_SIZE = 64;
    private static final int MAX_ARGUMENT_LENGTH = 512;
    private static final Pattern ENV_REFERENCE = Pattern.compile("\\$\\{[A-Z][A-Z0-9_]{0,63}}" );
    private static final Set<String> ALLOWED_FIELDS = Set.of(
            "name", "description", "transport", "url", "headers", "command", "args", "cwd", "env");
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "authorization", "token", "secret", "password", "api-key", "apikey", "cookie");
    private final ObjectMapper objectMapper;
    private final ObjectMapper yamlMapper;

    /**
     * 使用默认 JSON 解析器创建配置校验器。
     */
    public McpConfigValidator() {
        this(new ObjectMapper(), new ObjectMapper(new YAMLFactory()));
    }

    /**
     * 使用指定 JSON 解析器创建配置校验器。
     *
     * @param objectMapper JSON 解析器
     */
    public McpConfigValidator(ObjectMapper objectMapper) {
        this(objectMapper, new ObjectMapper(new YAMLFactory()));
    }

    /**
     * 使用指定 JSON 和 YAML 解析器创建配置校验器。
     *
     * @param objectMapper JSON 解析器
     * @param yamlMapper YAML 解析器
     */
    public McpConfigValidator(ObjectMapper objectMapper, ObjectMapper yamlMapper) {
        this.objectMapper = objectMapper;
        this.yamlMapper = yamlMapper;
    }

    /**
     * 解析并校验 JSON MCP 配置。
     *
     * @param json JSON 配置正文
     * @return 经过安全校验的不可变配置
     */
    public McpConfig validateJson(String json) {
        if (json == null || json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_CONFIG_BYTES) {
            throw invalid();
        }
        try {
            return validateRoot(objectMapper.readTree(json));
        } catch (JsonProcessingException exception) {
            throw invalid();
        }
    }

    /**
     * 解析并校验 YAML MCP 配置。
     *
     * @param yaml YAML 配置正文
     * @return 经过安全校验的不可变配置
     */
    public McpConfig validateYaml(String yaml) {
        if (yaml == null || yaml.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_CONFIG_BYTES) {
            throw invalid();
        }
        try {
            return validateRoot(yamlMapper.readTree(yaml));
        } catch (JsonProcessingException exception) {
            throw invalid();
        }
    }

    /**
     * 校验配置根节点并拒绝未声明字段。
     *
     * @param root JSON 根节点
     * @return 已解析配置
     */
    private McpConfig validateRoot(JsonNode root) {
        requireObject(root);
        rejectUnknownFields(root);
        McpTransportType transport = parseTransport(root.path("transport"));
        validateCommon(root);
        return transport == McpTransportType.HTTP
                ? httpConfig(root, transport) : stdioConfig(root, transport);
    }

    /**
     * 校验资源名称和描述等通用字段。
     *
     * @param root JSON 根节点
     */
    private void validateCommon(JsonNode root) {
        requiredField(root, "name", MAX_NAME_LENGTH);
        JsonNode description = root.get("description");
        if (description != null) {
            requireText(description, "description", MAX_DESCRIPTION_LENGTH);
        }
    }

    /**
     * 解析 HTTP 配置并执行 SSRF 和敏感头校验。
     *
     * @param root JSON 根节点
     * @param transport 传输类型
     * @return HTTP 配置
     */
    private McpConfig httpConfig(JsonNode root, McpTransportType transport) {
        String url = requiredField(root, "url", MAX_ARGUMENT_LENGTH);
        validateHttpUrl(url);
        Map<String, String> headers = stringMap(root.get("headers"), true);
        rejectPresent(root, "command", "args", "cwd", "env");
        return new McpConfig(root.get("name").asText(), optionalText(root.get("description")),
                transport, url, headers, "", List.of(), "", Map.of());
    }

    /**
     * 解析 stdio 配置并校验参数、路径和环境变量引用。
     *
     * @param root JSON 根节点
     * @param transport 传输类型
     * @return stdio 配置
     */
    private McpConfig stdioConfig(JsonNode root, McpTransportType transport) {
        String command = requiredField(root, "command", MAX_ARGUMENT_LENGTH);
        validateCommand(command);
        List<String> args = stringList(root.get("args"));
        String cwd = optionalText(root.get("cwd"));
        validateCwd(cwd);
        Map<String, String> env = stringMap(root.get("env"), false);
        rejectPresent(root, "url", "headers");
        return new McpConfig(root.get("name").asText(), optionalText(root.get("description")),
                transport, "", Map.of(), command, args, cwd, env);
    }

    /**
     * 解析传输枚举。
     *
     * @param node 传输字段
     * @return 传输类型
     */
    private McpTransportType parseTransport(JsonNode node) {
        String value = requireText(node, "transport", 16).toUpperCase(java.util.Locale.ROOT);
        try {
            return McpTransportType.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw invalid();
        }
    }

    /**
     * 校验 URL 协议、主机和解析后的地址范围。
     *
     * @param value HTTP(S) URL
     */
    private void validateHttpUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || !Set.of("http", "https").contains(
                    scheme.toLowerCase(java.util.Locale.ROOT))
                    || host == null || uri.getUserInfo() != null || isUnsafeHost(host)) {
                throw invalid();
            }
        } catch (URISyntaxException exception) {
            throw invalid();
        }
    }

    /**
     * 判断主机名是否属于本机、保留地址或内部名称。
     *
     * @param host URL 主机名
     * @return 是否不安全
     */
    private boolean isUnsafeHost(String host) {
        String normalized = host.toLowerCase(java.util.Locale.ROOT);
        if (normalized.equals("localhost") || normalized.endsWith(".localhost")
                || normalized.endsWith(".local") || normalized.endsWith(".internal")) {
            return true;
        }
        if (!isIpLiteral(normalized)) {
            return false;
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                        || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                        || address.isMulticastAddress()) {
                    return true;
                }
            }
            return false;
        } catch (java.net.UnknownHostException exception) {
            return true;
        }
    }

    /**
     * 判断主机是否为 IP 字面量，避免上传事务触发远程 DNS 解析。
     *
     * @param host 已规范化主机名
     * @return 是 IP 字面量返回 true
     */
    private boolean isIpLiteral(String host) {
        return host.matches("^[0-9a-f:]+$") || host.matches("^[0-9.]+$");
    }

    /**
     * 校验命令不包含 shell 控制符和路径穿越片段。
     *
     * @param command 独立命令参数
     */
    private void validateCommand(String command) {
        if (command.contains("\u0000") || command.contains(" ")
                || command.matches(".*[;&|`$<>].*")
                || command.contains("..")) {
            throw invalid();
        }
    }

    /**
     * 校验工作目录只使用绝对路径且不越过路径边界。
     *
     * @param cwd 工作目录
     */
    private void validateCwd(String cwd) {
        if (!cwd.isBlank() && (!cwd.startsWith("/") || cwd.contains("..") || cwd.contains("\u0000"))) {
            throw invalid();
        }
    }

    /**
     * 解析字符串数组参数。
     *
     * @param node 参数数组
     * @return 参数列表
     */
    private List<String> stringList(JsonNode node) {
        if (node == null || node.isNull()) return List.of();
        if (!node.isArray() || node.size() > MAX_COLLECTION_SIZE) throw invalid();
        List<String> values = new ArrayList<>(node.size());
        node.forEach(item -> values.add(requireText(item, "args", MAX_ARGUMENT_LENGTH)));
        return List.copyOf(values);
    }

    /**
     * 解析字符串映射，并根据字段类型校验敏感值引用。
     *
     * @param node 映射节点
     * @param headerMap 是否为 HTTP 请求头
     * @return 字符串映射
     */
    private Map<String, String> stringMap(JsonNode node, boolean headerMap) {
        if (node == null || node.isNull()) return Map.of();
        if (!node.isObject() || node.size() > MAX_COLLECTION_SIZE) throw invalid();
        Map<String, String> values = new LinkedHashMap<>(node.size());
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) addMapValue(values, fields.next(), headerMap);
        return Map.copyOf(values);
    }

    /**
     * 校验单个映射值并阻断明文敏感信息。
     *
     * @param values 目标映射
     * @param field 当前字段
     * @param headerMap 是否为 HTTP 请求头
     */
    private void addMapValue(Map<String, String> values,
                             Map.Entry<String, JsonNode> field, boolean headerMap) {
        String key = field.getKey();
        String value = requireText(field.getValue(), key, MAX_ARGUMENT_LENGTH);
        boolean sensitive = SENSITIVE_KEYS.contains(key.toLowerCase(java.util.Locale.ROOT));
        if ((!headerMap || sensitive) && !ENV_REFERENCE.matcher(value).matches()) throw invalid();
        values.put(key, value);
    }

    /**
     * 拒绝字段覆盖平台和生命周期元数据。
     *
     * @param root JSON 根节点
     */
    private void rejectUnknownFields(JsonNode root) {
        root.fieldNames().forEachRemaining(name -> {
            if (!ALLOWED_FIELDS.contains(name)) throw invalid();
        });
    }

    /**
     * 拒绝不适用于当前传输类型的字段。
     *
     * @param root JSON 根节点
     * @param fields 互斥字段
     */
    private void rejectPresent(JsonNode root, String... fields) {
        for (String field : fields) if (root.has(field) && !root.get(field).isNull()) throw invalid();
    }

    /**
     * 读取必填文本字段。
     *
     * @param root JSON 节点
     * @param field 字段名
     * @param maxLength 最大长度
     * @return 文本值
     */
    private String requiredField(JsonNode root, String field, int maxLength) {
        JsonNode node = root == null ? null : root.get(field);
        return requireText(node, field, maxLength);
    }

    /**
     * 读取文本节点并执行长度限制。
     *
     * @param node JSON 节点
     * @param field 字段名
     * @param maxLength 最大长度
     * @return 文本值
     */
    private String requireText(JsonNode node, String field, int maxLength) {
        if (node == null || !node.isTextual() || node.asText().isBlank()
                || node.asText().length() > maxLength) throw invalid();
        return node.asText().trim();
    }

    /**
     * 读取可选文本字段。
     *
     * @param node JSON 节点
     * @return 非空文本或空字符串
     */
    private String optionalText(JsonNode node) {
        return node == null || node.isNull() ? "" : node.asText("").trim();
    }

    /**
     * 要求配置根节点为 JSON 对象。
     *
     * @param root JSON 根节点
     */
    private void requireObject(JsonNode root) {
        if (root == null || !root.isObject()) throw invalid();
    }

    /**
     * 创建不泄露配置正文的校验异常。
     *
     * @return 配置校验异常
     */
    private McpConfigValidationException invalid() {
        return new McpConfigValidationException("MCP 配置无效");
    }
}
