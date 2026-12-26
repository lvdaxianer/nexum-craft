package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 解析并规范化 HTTPS、ssh:// 和 SCP 风格 Git 地址。 */
public final class GitAddressParser {
    private static final Pattern HOST_PATTERN = Pattern.compile("[A-Za-z0-9.-]+(?::[0-9]{1,5})?");

    private GitAddressParser() {
    }

    /** 解析期望认证类型对应的地址。 */
    public static GitRepositoryAddress parse(String raw, GitCredentialType expectedType) {
        if (raw == null || raw.isBlank() || expectedType == null) invalid();
        String value = raw.trim();
        return expectedType == GitCredentialType.HTTPS
                ? parseHttps(value) : parseSsh(value);
    }

    /** 自动识别项目来源的认证协议。 */
    public static GitRepositoryAddress parseSource(String raw) {
        if (raw == null || raw.isBlank()) invalid();
        String value = raw.trim();
        if (value.regionMatches(true, 0, "https://", 0, 8)) return parseHttps(value);
        if (value.regionMatches(true, 0, "ssh://", 0, 6) || value.contains(":")) return parseSsh(value);
        invalid();
        return null;
    }

    private static GitRepositoryAddress parseHttps(String value) {
        if (!value.regionMatches(true, 0, "https://", 0, 8)) invalid();
        URI uri = parseUri(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            invalid();
        }
        String host = withPort(uri.getHost(), uri.getPort());
        String path = uri.getPath();
        return address(GitCredentialType.HTTPS, host, path == null || path.isBlank() ? "/" : path);
    }

    private static GitRepositoryAddress parseSsh(String value) {
        if (value.regionMatches(true, 0, "ssh://", 0, 6)) {
            URI uri = parseUri(value);
            if (!"ssh".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getQuery() != null || uri.getFragment() != null) invalid();
            return address(GitCredentialType.SSH, withPort(uri.getHost(), uri.getPort()), uri.getPath());
        }
        if (value.contains("://")) invalid();
        String hostAndPath = value;
        int colon = value.indexOf(':');
        if (colon >= 0) {
            hostAndPath = value.substring(0, colon) + "/" + value.substring(colon + 1);
        }
        int slash = hostAndPath.indexOf('/');
        if (slash <= 0 || slash == hostAndPath.length() - 1) invalid();
        String host = hostAndPath.substring(0, slash);
        int at = host.lastIndexOf('@');
        if (at >= 0) host = host.substring(at + 1);
        if (!HOST_PATTERN.matcher(host).matches()) invalid();
        return address(GitCredentialType.SSH, host, hostAndPath.substring(slash));
    }

    private static GitRepositoryAddress address(GitCredentialType type, String rawHost, String rawPath) {
        String host = rawHost.toLowerCase(Locale.ROOT);
        String path = normalizePath(rawPath);
        return new GitRepositoryAddress(type, host, path,
                type == GitCredentialType.HTTPS ? "https://" + host + path : "ssh://" + host + path);
    }

    private static String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) invalid();
        String value = rawPath.trim().replace('\\', '/');
        if (!value.startsWith("/")) value = "/" + value;
        List<String> segments = new ArrayList<>();
        for (String segment : value.split("/")) {
            if (segment.isBlank()) continue;
            if (segment.equals(".") || segment.equals("..")) invalid();
            segments.add(segment);
        }
        if (!segments.isEmpty()) {
            String last = segments.getLast();
            if (last.toLowerCase(Locale.ROOT).endsWith(".git")) {
                segments.set(segments.size() - 1, last.substring(0, last.length() - 4));
            }
        }
        return segments.isEmpty() ? "/" : "/" + String.join("/", segments);
    }

    private static URI parseUri(String value) {
        try {
            return URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_INVALID);
        }
    }

    private static String withPort(String host, int port) {
        return port < 0 ? host : host + ":" + port;
    }

    private static void invalid() {
        throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_INVALID);
    }
}
