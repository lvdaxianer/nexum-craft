package com.nexumcraft.platform.auth;

import com.nexumcraft.platform.auth.web.EncryptedPassword;
import com.nexumcraft.platform.auth.web.PasswordKeyResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.SecureRandom;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.security.spec.MGF1ParameterSpec;

/**
 * 为后端 HTTP 集成测试生成与浏览器协议一致的密码加密载荷。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public final class PasswordEncryptionTestSupport {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private PasswordEncryptionTestSupport() {
    }

    /**
     * 使用当前公钥生成一次性密码载荷。
     *
     * @param key 公钥响应
     * @param password 原始测试密码
     * @return 加密载荷
     * @throws Exception 加密失败
     */
    public static EncryptedPassword encrypt(PasswordKeyResponse key, String password)
            throws Exception {
        SecretKey aesKey = aesKey();
        byte[] iv = randomBytes(12);
        String nonce = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        byte[] plaintext = ("{\"password\":\"" + password + "\",\"issuedAt\":"
                + Instant.now().toEpochMilli() + ",\"nonce\":\"" + nonce + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(128, iv));
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.ENCRYPT_MODE, publicKey(key.publicKey()), oaep());
        return new EncryptedPassword(key.keyId(), encoded(rsa.doFinal(aesKey.getEncoded())),
                encoded(iv), encoded(aes.doFinal(plaintext)));
    }

    /**
     * 生成登录接口测试请求 JSON。
     *
     * @param key 公钥响应
     * @param username 登录名
     * @param password 原始测试密码
     * @param captchaId 验证码标识
     * @return 登录请求 JSON
     * @throws Exception 序列化或加密失败
     */
    public static String loginJson(
            PasswordKeyResponse key, String username, String password, String captchaId)
            throws Exception {
        return loginJson(key, username, password, captchaId, null);
    }

    /**
     * 生成登录接口测试请求 JSON。
     *
     * @param key 公钥响应
     * @param username 登录名
     * @param password 原始测试密码
     * @param captchaId 验证码标识
     * @param rememberMe 记住登录状态标记
     * @return 登录请求 JSON
     * @throws Exception 序列化或加密失败
     */
    public static String loginJson(
            PasswordKeyResponse key, String username, String password, String captchaId,
            Boolean rememberMe) throws Exception {
        var request = MAPPER.createObjectNode();
        request.put("username", username);
        request.set("password", MAPPER.valueToTree(encrypt(key, password)));
        request.put("captchaId", captchaId);
        request.put("captchaCode", "ABCD");
        if (rememberMe != null) {
            request.put("rememberMe", rememberMe);
        }
        return MAPPER.writeValueAsString(request);
    }

    /**
     * 序列化加密密码字段。
     *
     * @param key 公钥响应
     * @param password 原始测试密码
     * @return 加密密码 JSON
     * @throws Exception 加密或序列化失败
     */
    public static String encryptedPasswordJson(PasswordKeyResponse key, String password)
            throws Exception {
        return MAPPER.writeValueAsString(encrypt(key, password));
    }

    private static SecretKey aesKey() throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(256);
        return generator.generateKey();
    }

    private static byte[] randomBytes(int length) {
        byte[] value = new byte[length];
        RANDOM.nextBytes(value);
        return value;
    }

    private static java.security.PublicKey publicKey(String encoded) throws Exception {
        return KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
    }

    private static OAEPParameterSpec oaep() {
        return new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT);
    }

    private static String encoded(byte[] value) {
        return Base64.getEncoder().encodeToString(value);
    }
}
