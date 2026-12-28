package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.auth.service.AuthSecretDigest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 生成随机分享令牌，并以 AES-GCM 密文保存令牌以支持管理列表复制。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
@Service
public class ArticleShareTokenCipher {
    private static final String PREFIX = "v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    /** 使用部署级分享密钥创建令牌加密器。 */
    public ArticleShareTokenCipher(
            @Value("${nexum.article-share.token-key:}") String tokenKey) {
        if (tokenKey == null || tokenKey.isBlank()) {
            throw new IllegalStateException("NEXUM_ARTICLE_SHARE_TOKEN_KEY is required");
        }
        key = new SecretKeySpec(hexToBytes(AuthSecretDigest.hash(tokenKey)), "AES");
    }

    /** 生成高熵 URL 安全 bearer token。 */
    public String issue() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 生成令牌摘要。 */
    public String digest(String token) { return AuthSecretDigest.hash(token); }

    /** 加密令牌。 */
    public String encrypt(String token) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            return PREFIX + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
        } catch (Exception exception) {
            throw new IllegalStateException("文章分享令牌加密失败", exception);
        }
    }

    /** 解密令牌。 */
    public String decrypt(String ciphertext) {
        try {
            byte[] payload = Base64.getDecoder().decode(ciphertext.substring(PREFIX.length()));
            byte[] iv = java.util.Arrays.copyOf(payload, IV_LENGTH);
            byte[] encrypted = java.util.Arrays.copyOfRange(payload, IV_LENGTH, payload.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("文章分享令牌解密失败", exception);
        }
    }

    private byte[] hexToBytes(String hex) {
        byte[] bytes = new byte[hex.length() / 2];
        for (int index = 0; index < bytes.length; index++) {
            bytes[index] = (byte) Integer.parseInt(hex.substring(index * 2, index * 2 + 2), 16);
        }
        return bytes;
    }
}
