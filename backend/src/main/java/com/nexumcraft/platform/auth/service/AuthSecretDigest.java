package com.nexumcraft.platform.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 为短期认证秘密生成不可逆摘要。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public final class AuthSecretDigest {
    private AuthSecretDigest() {
    }

    /**
     * 生成 SHA-256 十六进制摘要。
     *
     * @param value 待摘要内容
     * @return 摘要字符串
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
        }
    }
}
