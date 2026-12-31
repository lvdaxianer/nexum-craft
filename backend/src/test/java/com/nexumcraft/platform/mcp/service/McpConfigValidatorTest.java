package com.nexumcraft.platform.mcp.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

/**
 * MCP 配置安全校验测试。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
class McpConfigValidatorTest {
    /**
     * 允许使用 HTTPS 地址的 HTTP MCP 配置。
     */
    @Test
    void acceptsHttpsHttpConfiguration() {
        assertDoesNotThrow(() -> invokeValidator("""
                {
                  "name": "weather",
                  "description": "weather tools",
                  "transport": "http",
                  "url": "https://example.com/sse",
                  "headers": {"Authorization": "${MCP_TOKEN}"}
                }
                """));
    }

    /**
     * 拒绝指向本机回环地址的 HTTP MCP 配置。
     */
    @Test
    void rejectsLoopbackHttpConfiguration() {
        assertThrows(ValidationInvocationException.class, () -> invokeValidator("""
                {
                  "name": "unsafe",
                  "transport": "http",
                  "url": "http://127.0.0.1:8080/mcp"
                }
                """));
    }

    /**
     * 拒绝配置中的未知字段，防止客户端覆盖生命周期元数据。
     */
    @Test
    void rejectsUnknownFields() {
        assertThrows(McpConfigValidationException.class, () -> new McpConfigValidator().validateJson("""
                {"name":"unsafe","transport":"http","url":"https://example.com/mcp","enabled":true}
                """));
    }

    /**
     * 拒绝 stdio shell 拼接和敏感环境变量明文。
     */
    @Test
    void rejectsShellCommand() {
        assertThrows(McpConfigValidationException.class, () -> new McpConfigValidator().validateJson("""
                {"name":"unsafe","transport":"stdio","command":"sh -c","args":["echo hi"]}
                """));
    }

    /**
     * 拒绝 stdio 环境变量中的敏感明文。
     */
    @Test
    void rejectsPlaintextEnvironment() {
        assertThrows(McpConfigValidationException.class, () -> new McpConfigValidator().validateJson("""
                {"name":"unsafe","transport":"stdio","command":"node","env":{"TOKEN":"plain"}}
                """));
    }

    /**
     * 允许 stdio 使用独立命令、绝对工作目录和环境引用。
     */
    @Test
    void acceptsSafeStdioConfiguration() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> new McpConfigValidator().validateJson("""
                {"name":"safe","transport":"stdio","command":"node","args":["server.js"],"cwd":"/opt/mcp","env":{"TOKEN":"${MCP_TOKEN}"}}
                """));
    }

    /**
     * 允许受控 YAML 配置进入同一套白名单校验。
     */
    @Test
    void acceptsYamlConfiguration() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> invokeYamlValidator("""
                name: weather
                description: weather tools
                transport: http
                url: https://example.com/sse
                headers:
                  Authorization: ${MCP_TOKEN}
                """));
    }

    /**
     * 通过公共校验器契约调用配置解析，避免测试在实现缺失时无法编译。
     *
     * @param json 待校验的 JSON 配置
     * @throws Exception 校验器缺失或调用失败
     */
    private void invokeValidator(String json) throws Exception {
        Class<?> type;
        try {
            type = Class.forName("com.nexumcraft.platform.mcp.service.McpConfigValidator");
        } catch (ClassNotFoundException exception) {
            fail("McpConfigValidator 尚未实现");
            return;
        }
        Object validator = type.getConstructor().newInstance();
        Method method = type.getMethod("validateJson", String.class);
        try {
            method.invoke(validator, json);
        } catch (InvocationTargetException exception) {
            throw new ValidationInvocationException(exception.getCause());
        }
    }

    /**
     * 通过反射调用 YAML 校验入口。
     *
     * @param yaml YAML 配置正文
     * @throws Exception 校验器缺失或调用失败
     */
    private void invokeYamlValidator(String yaml) throws Exception {
        try {
            Method method = McpConfigValidator.class.getMethod("validateYaml", String.class);
            method.invoke(new McpConfigValidator(), yaml);
        } catch (NoSuchMethodException exception) {
            fail("McpConfigValidator 尚未实现 YAML 入口");
        } catch (InvocationTargetException exception) {
            throw new ValidationInvocationException(exception.getCause());
        }
    }

    /**
     * 将反射调用的领域校验失败转换为测试可断言的异常。
     */
    private static final class ValidationInvocationException extends RuntimeException {
        private ValidationInvocationException(Throwable cause) {
            super(cause);
        }
    }
}
