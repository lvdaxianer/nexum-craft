package com.nexumcraft.platform.auth.web;

/**
 * 当前密码加密公钥响应。
 *
 * @param keyId 公钥版本标识
 * @param algorithm 客户端加密算法标识
 * @param publicKey base64 编码的 SPKI 公钥
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record PasswordKeyResponse(String keyId, String algorithm, String publicKey) {
}
