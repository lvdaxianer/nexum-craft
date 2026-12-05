package com.nexumcraft.platform.skill.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 生成不包含用户路径的 Skill 对象 Key。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public final class SkillObjectKeys {
    private SkillObjectKeys() {
    }

    /**
     * 按平台、资源令牌和资源版本生成服务器拥有的对象 Key。
     *
     * @param platformId 平台标识
     * @param resourceToken 资源令牌
     * @param version 资源版本
     * @return 安全对象 Key
     */
    public static String forResource(String platformId, String resourceToken, long version) {
        if (platformId == null || platformId.isBlank() || resourceToken == null
                || resourceToken.isBlank() || version < 1) {
            throw new IllegalArgumentException("invalid skill object key inputs");
        }
        return "skills/" + digest(platformId) + "/" + resourceToken + "/v" + version
                + "/package.zip";
    }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) {
                result.append(String.format("%02x", item));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
