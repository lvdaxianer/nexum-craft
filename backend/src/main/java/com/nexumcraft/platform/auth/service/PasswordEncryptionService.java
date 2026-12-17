package com.nexumcraft.platform.auth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.domain.PasswordEncryptionNonce;
import com.nexumcraft.platform.auth.repository.PasswordEncryptionNonceRepository;
import com.nexumcraft.platform.auth.web.EncryptedPassword;
import com.nexumcraft.platform.auth.web.PasswordKeyResponse;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

/**
 * 负责密码应用层混合加密载荷的解密、时间校验和 nonce 消费。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public class PasswordEncryptionService {
    private static final String ALGORITHM = "RSA-OAEP-256";
    private static final int AES_KEY_LENGTH = 32;
    private static final int IV_LENGTH = 12;
    private static final int MAX_CIPHERTEXT_LENGTH = 4096;
    private final KeyPair keyPair;
    private final String keyId;
    private final Duration clockSkew;
    private final PasswordEncryptionNonceRepository nonceRepository;
    private final Clock clock;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 创建密码解密服务。
     *
     * @param keyPair 当前 RSA 密钥对
     * @param keyId 当前公钥版本
     * @param clockSkew 允许的客户端时钟偏差
     * @param nonceRepository nonce 消费记录仓库
     * @param clock 服务端时钟
     */
    public PasswordEncryptionService(
            KeyPair keyPair,
            String keyId,
            Duration clockSkew,
            PasswordEncryptionNonceRepository nonceRepository,
            Clock clock) {
        this.keyPair = keyPair;
        this.keyId = keyId;
        this.clockSkew = clockSkew;
        this.nonceRepository = nonceRepository;
        this.clock = clock;
    }

    /**
     * 创建配置驱动的密码解密服务。
     *
     * @param privateKeyText base64 或 PEM PKCS#8 私钥
     * @param keyId 当前公钥版本
     * @param clockSkew 允许的客户端时钟偏差
     * @param nonceRepository nonce 消费记录仓库
     * @param clock 服务端时钟
     * @param production 是否为生产环境
     * @return 密码解密服务
     */
    public static PasswordEncryptionService fromConfiguration(
            String privateKeyText,
            String keyId,
            Duration clockSkew,
            PasswordEncryptionNonceRepository nonceRepository,
            Clock clock,
            boolean production) {
        try {
            return new PasswordEncryptionService(
                    readKeyPair(privateKeyText, production), keyId, clockSkew,
                    nonceRepository, clock);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("密码加密私钥配置无效", exception);
        }
    }

    /**
     * 返回当前公钥，响应中不包含私钥。
     *
     * @return 公钥响应
     */
    public PasswordKeyResponse publicKey() {
        return new PasswordKeyResponse(keyId, ALGORITHM,
                Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
    }

    /**
     * 解密密码载荷并消费 nonce。
     *
     * @param payload 密码加密载荷
     * @return 原始密码，仅供当前业务调用链继续校验和摘要
     */
    @Transactional
    public String decrypt(EncryptedPassword payload) {
        validateEnvelope(payload);
        JsonNode envelope = decryptEnvelope(payload);
        Instant issuedAt = issuedAt(envelope);
        validateIssuedAt(issuedAt);
        String nonce = text(envelope, "nonce");
        claimNonce(nonce, issuedAt.plus(clockSkew));
        return text(envelope, "password");
    }

    private JsonNode decryptEnvelope(EncryptedPassword payload) {
        try {
            byte[] aesKey = decryptRsa(payload.encryptedKey());
            byte[] iv = decode(payload.iv());
            byte[] ciphertext = decode(payload.ciphertext());
            if (aesKey.length != AES_KEY_LENGTH || iv.length != IV_LENGTH
                    || ciphertext.length > MAX_CIPHERTEXT_LENGTH) {
                throw invalid();
            }
            Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
            aes.init(Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(aesKey, "AES"),
                    new GCMParameterSpec(128, iv));
            return objectMapper.readTree(aes.doFinal(ciphertext));
        } catch (PasswordEncryptionException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid();
        }
    }

    private byte[] decryptRsa(String encryptedKey) throws GeneralSecurityException {
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.DECRYPT_MODE, keyPair.getPrivate(), oaep());
        return rsa.doFinal(decode(encryptedKey));
    }

    private void validateEnvelope(EncryptedPassword payload) {
        if (payload == null) {
            throw new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_REQUIRED);
        }
        if (isBlank(payload.keyId()) || isBlank(payload.encryptedKey())
                || isBlank(payload.iv()) || isBlank(payload.ciphertext())) {
            throw new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_REQUIRED);
        }
        if (!keyId.equals(payload.keyId())) {
            throw invalid();
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private Instant issuedAt(JsonNode envelope) {
        if (!envelope.has("issuedAt") || !envelope.get("issuedAt").canConvertToLong()) {
            throw invalid();
        }
        return Instant.ofEpochMilli(envelope.get("issuedAt").longValue());
    }

    private void validateIssuedAt(Instant issuedAt) {
        Instant now = clock.instant();
        if (issuedAt.isBefore(now.minus(clockSkew)) || issuedAt.isAfter(now.plus(clockSkew))) {
            throw new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_EXPIRED);
        }
    }

    private void claimNonce(String nonce, Instant expiresAt) {
        if (nonce.length() < 16 || nonce.length() > 128) {
            throw invalid();
        }
        String hash = hash(nonce);
        if (nonceRepository.existsById(hash)) {
            throw new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_REPLAYED);
        }
        try {
            nonceRepository.saveAndFlush(new PasswordEncryptionNonce(hash, expiresAt, clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            throw new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_REPLAYED);
        }
    }

    private String text(JsonNode envelope, String field) {
        JsonNode value = envelope.get(field);
        if (value == null || !value.isTextual() || value.textValue().isBlank()) {
            throw invalid();
        }
        return value.textValue();
    }

    private byte[] decode(String value) {
        try {
            if (isBlank(value)) {
                throw invalid();
            }
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw invalid();
        }
    }

    private PasswordEncryptionException invalid() {
        return new PasswordEncryptionException(ApiErrorCode.PASSWORD_ENCRYPTION_INVALID);
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("无法创建 nonce 摘要", exception);
        }
    }

    private static KeyPair readKeyPair(String text, boolean production)
            throws GeneralSecurityException {
        if (text == null || text.isBlank()) {
            if (production) {
                throw new IllegalStateException("生产环境必须配置密码加密私钥");
            }
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        }
        String encoded = text.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        PrivateKey privateKey = java.security.KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(encoded)));
        return new KeyPair(publicKey(privateKey), privateKey);
    }

    private static java.security.PublicKey publicKey(PrivateKey privateKey)
            throws GeneralSecurityException {
        if (!(privateKey instanceof RSAPrivateCrtKey rsaPrivate)) {
            throw new GeneralSecurityException("配置私钥缺少 RSA 公钥参数");
        }
        return java.security.KeyFactory.getInstance("RSA").generatePublic(
                new RSAPublicKeySpec(rsaPrivate.getModulus(), rsaPrivate.getPublicExponent()));
    }

    private static OAEPParameterSpec oaep() {
        return new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT);
    }
}
