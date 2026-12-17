package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.repository.PasswordEncryptionNonceRepository;
import com.nexumcraft.platform.auth.web.EncryptedPassword;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.security.spec.MGF1ParameterSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 验证密码应用层混合加密、时间窗口和 nonce 防重放边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
class PasswordEncryptionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-17T01:00:00Z");
    private KeyPair keyPair;
    private PasswordEncryptionNonceRepository nonceRepository;
    private PasswordEncryptionService service;

    @BeforeEach
    void setUp() throws Exception {
        keyPair = keyPair();
        nonceRepository = mock(PasswordEncryptionNonceRepository.class);
        when(nonceRepository.existsById(any())).thenReturn(false);
        service = new PasswordEncryptionService(
                keyPair, "test-key", Duration.ofMinutes(5), nonceRepository,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldExposeOnlyCurrentPublicKey() {
        var response = service.publicKey();

        assertThat(response.keyId()).isEqualTo("test-key");
        assertThat(response.algorithm()).isEqualTo("RSA-OAEP-256");
        assertThat(response.publicKey()).isEqualTo(Base64.getEncoder().encodeToString(
                keyPair.getPublic().getEncoded()));
    }

    @Test
    void shouldDecryptValidHybridPasswordAndClaimNonce() throws Exception {
        EncryptedPassword payload = encrypt("StrongPass123!", NOW, "nonce-0000000001");

        assertThat(service.decrypt(payload)).isEqualTo("StrongPass123!");
    }

    @Test
    void shouldRejectExpiredPasswordPayload() throws Exception {
        EncryptedPassword payload = encrypt("StrongPass123!", NOW.minusSeconds(301), "nonce-0000000002");

        assertThatThrownBy(() -> service.decrypt(payload))
                .isInstanceOf(PasswordEncryptionException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.PASSWORD_ENCRYPTION_EXPIRED);
    }

    @Test
    void shouldRejectReplayedNonce() throws Exception {
        when(nonceRepository.existsById(any())).thenReturn(true);
        EncryptedPassword payload = encrypt("StrongPass123!", NOW, "nonce-0000000003");

        assertThatThrownBy(() -> service.decrypt(payload))
                .isInstanceOf(PasswordEncryptionException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.PASSWORD_ENCRYPTION_REPLAYED);
    }

    @Test
    void shouldRejectUnknownKeyId() {
        var payload = new EncryptedPassword("old-key", "key", "iv", "ciphertext");

        assertThatThrownBy(() -> service.decrypt(payload))
                .isInstanceOf(PasswordEncryptionException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.PASSWORD_ENCRYPTION_INVALID);
    }

    private EncryptedPassword encrypt(String password, Instant issuedAt, String nonce) throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(256);
        SecretKey aesKey = generator.generateKey();
        byte[] iv = nonce.getBytes(StandardCharsets.UTF_8);
        byte[] plaintext = ("{\"password\":\"" + password + "\",\"issuedAt\":"
                + issuedAt.toEpochMilli() + ",\"nonce\":\"" + nonce + "\"}").getBytes(StandardCharsets.UTF_8);
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(128, padIv(iv)));
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.ENCRYPT_MODE, keyPair.getPublic(), oaep());
        return new EncryptedPassword("test-key", encoded(rsa.doFinal(aesKey.getEncoded())),
                encoded(padIv(iv)), encoded(aes.doFinal(plaintext)));
    }

    private static KeyPair keyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static OAEPParameterSpec oaep() {
        return new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT);
    }

    private static byte[] padIv(byte[] source) {
        byte[] iv = new byte[12];
        System.arraycopy(source, 0, iv, 0, Math.min(source.length, iv.length));
        return iv;
    }

    private static String encoded(byte[] source) {
        return Base64.getEncoder().encodeToString(source);
    }
}
