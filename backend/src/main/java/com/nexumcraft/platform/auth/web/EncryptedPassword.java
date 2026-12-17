package com.nexumcraft.platform.auth.web;

import jakarta.validation.constraints.NotBlank;

/**
 * 密码应用层混合加密载荷。
 *
 * @param keyId 公钥版本标识
 * @param encryptedKey 使用 RSA-OAEP 加密的 AES 密钥
 * @param iv AES-GCM 初始化向量
 * @param ciphertext AES-GCM 密文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record EncryptedPassword(
        @NotBlank String keyId,
        @NotBlank String encryptedKey,
        @NotBlank String iv,
        @NotBlank String ciphertext) {
}
