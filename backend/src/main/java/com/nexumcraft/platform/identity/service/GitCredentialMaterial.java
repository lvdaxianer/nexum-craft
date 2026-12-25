package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.identity.domain.GitCredentialType;

/** 仅供平台来源准备服务短生命周期使用的 Git 明文凭据。 */
public record GitCredentialMaterial(
        GitCredentialType type, String username, String secret, String passphrase) {
}
