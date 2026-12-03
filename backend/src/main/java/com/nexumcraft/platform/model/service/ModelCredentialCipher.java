package com.nexumcraft.platform.model.service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 模型 API Key 的服务端 AES-GCM 加密器。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Component
public class ModelCredentialCipher {
    private static final String PREFIX = "v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;
    private final SecureRandom secureRandom = new SecureRandom();
    private final SecretKeySpec key;

    /**
     * 创建模型凭据加密器。
     *
     * @param masterSecret 环境注入的主密钥
     */
    public ModelCredentialCipher(
            @Value("${nexum.model.credential-key:}") String masterSecret) {
        if (masterSecret == null || masterSecret.isBlank()) {
            key = null;
        } else {
            key = new SecretKeySpec(sha256(masterSecret), "AES");
        }
    }

    /**
     * 加密 API Key。
     *
     * @param plaintext 明文 API Key
     * @return 加密文本
     */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        ensureConfigured();
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length)
                            .put(iv).put(encrypted).array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("模型凭据加密失败", exception);
        }
    }

    /**
     * 解密 API Key，仅供后端连接探测使用。
     *
     * @param ciphertext 加密文本
     * @return API Key 明文
     */
    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            return null;
        }
        ensureConfigured();
        try {
            byte[] payload = Base64.getDecoder().decode(ciphertext.substring(PREFIX.length()));
            byte[] iv = new byte[IV_LENGTH];
            byte[] encrypted = new byte[payload.length - IV_LENGTH];
            System.arraycopy(payload, 0, iv, 0, IV_LENGTH);
            System.arraycopy(payload, IV_LENGTH, encrypted, 0, encrypted.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("模型凭据解密失败", exception);
        }
    }

    /**
     * 返回脱敏后的 API Key，不暴露完整凭据。
     *
     * @param ciphertext 加密文本
     * @return 脱敏凭据
     */
    public String mask(String ciphertext) {
        String plaintext = decrypt(ciphertext);
        if (plaintext == null || plaintext.isBlank()) {
            return "";
        }
        int visibleLength = Math.min(4, plaintext.length());
        return "••••••••" + plaintext.substring(plaintext.length() - visibleLength);
    }

    private void ensureConfigured() {
        if (key == null) {
            throw new IllegalStateException("模型凭据主密钥未配置");
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("模型凭据主密钥初始化失败", exception);
        }
    }
}
