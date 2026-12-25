package com.nexumcraft.platform.identity.web;

import com.nexumcraft.platform.identity.domain.GitCredentialType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 创建或编辑 Git 凭据时提交的受控字段。 */
public record GitCredentialRequest(
        @NotBlank @Size(max = 512) String matchPrefix,
        @NotNull GitCredentialType type,
        @NotBlank @Size(max = 128) String username,
        @Size(max = 32768) String secret,
        @Size(max = 8192) String passphrase,
        Boolean enabled) {
    public GitCredentialRequest {
        matchPrefix = matchPrefix == null ? "" : matchPrefix.trim();
        username = username == null ? "" : username.trim();
        secret = secret == null ? "" : secret;
        passphrase = passphrase == null ? "" : passphrase;
        enabled = enabled == null ? Boolean.TRUE : enabled;
    }
}
