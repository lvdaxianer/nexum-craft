package com.nexumcraft.platform.model.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

/**
 * 验证模型 API Key 的可逆加密和密文隔离能力。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
class ModelCredentialCipherTest {
    /**
     * API Key 不应以明文保存，但探测时可以在服务端恢复。
     */
    @Test
    void shouldEncryptAndDecryptApiKeyWithoutReturningPlaintext() {
        ModelCredentialCipher cipher = new ModelCredentialCipher("test-master-key");

        String encrypted = cipher.encrypt("test-api-key");

        assertNotEquals("test-api-key", encrypted);
        assertEquals("test-api-key", cipher.decrypt(encrypted));
        assertEquals("••••••••-key", cipher.mask(encrypted));
    }
}
