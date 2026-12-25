package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.identity.domain.GitCredential;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import com.nexumcraft.platform.identity.repository.GitCredentialRepository;
import com.nexumcraft.platform.identity.web.GitCredentialRequest;
import com.nexumcraft.platform.identity.web.GitCredentialResponse;
import com.nexumcraft.platform.model.service.ModelCredentialCipher;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 用户级 Git 凭据的边界校验、加密持久化和地址匹配服务。 */
@Service
public class GitCredentialService {
    private final GitCredentialRepository repository;
    private final ModelCredentialCipher cipher;

    public GitCredentialService(GitCredentialRepository repository, ModelCredentialCipher cipher) {
        this.repository = repository;
        this.cipher = cipher;
    }

    /** 查询当前用户的脱敏凭据列表。 */
    @Transactional(readOnly = true)
    public List<GitCredentialResponse> list(AuthenticatedUser actor) {
        return repository.findByPlatformIdAndUserIdOrderByUpdatedAtDesc(
                        requireActor(actor).platformId(), actor.id())
                .stream().map(GitCredentialResponse::from).toList();
    }

    /**
     * 读取当前用户凭据的主密钥，不读取 Passphrase。
     *
     * @param actor 当前登录用户
     * @param id Git 凭据标识
     * @return 解密后的 HTTPS Token 或 SSH 私钥
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @Transactional(readOnly = true)
    public String copySecret(AuthenticatedUser actor, UUID id) {
        GitCredential credential = find(requireActor(actor), id);
        String ciphertext = credential.getSecretCiphertext();
        if (ciphertext == null || ciphertext.isBlank()) {
            throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_SECRET_NOT_CONFIGURED);
        }
        return decrypt(ciphertext);
    }

    /** 创建当前用户的 Git 凭据。 */
    @Transactional
    public GitCredentialResponse create(AuthenticatedUser actor, GitCredentialRequest request) {
        AuthenticatedUser current = requireActor(actor);
        ValidatedCredential validated = validate(request, true, null);
        GitCredential credential = new GitCredential(
                current.platformId(), current.id(), validated.prefix(), validated.type(),
                validated.username(), encryptRequired(validated.secret()),
                encryptOptional(validated.passphrase()), request.enabled());
        return GitCredentialResponse.from(repository.saveAndFlush(credential));
    }

    /** 更新当前用户的 Git 凭据；密文为空时保留旧密文。 */
    @Transactional
    public GitCredentialResponse update(
            AuthenticatedUser actor, UUID id, GitCredentialRequest request) {
        AuthenticatedUser current = requireActor(actor);
        GitCredential credential = find(current, id);
        ValidatedCredential validated = validate(request, false, credential);
        String secretCiphertext = validated.secret().isBlank()
                ? null : encryptRequired(validated.secret());
        String passphraseCiphertext = validated.passphrase().isBlank()
                ? credential.getPassphraseCiphertext() : encryptOptional(validated.passphrase());
        credential.update(validated.prefix(), validated.type(), validated.username(),
                secretCiphertext, passphraseCiphertext, request.enabled());
        return GitCredentialResponse.from(repository.saveAndFlush(credential));
    }

    /** 切换当前用户凭据的启用状态。 */
    @Transactional
    public GitCredentialResponse setEnabled(AuthenticatedUser actor, UUID id, boolean enabled) {
        GitCredential credential = find(requireActor(actor), id);
        credential.changeEnabled(enabled);
        return GitCredentialResponse.from(repository.saveAndFlush(credential));
    }

    /** 删除当前用户凭据。 */
    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        GitCredential credential = find(requireActor(actor), id);
        repository.delete(credential);
    }

    /** 按项目 Git 来源解析当前用户可用的最长地址前缀凭据。 */
    @Transactional(readOnly = true)
    public Optional<GitCredentialMaterial> resolve(AuthenticatedUser actor, String source) {
        AuthenticatedUser current = requireActor(actor);
        GitRepositoryAddress repositoryAddress = GitAddressParser.parseSource(source);
        List<GitCredential> matches = repository
                .findByPlatformIdAndUserIdAndEnabledTrue(current.platformId(), current.id())
                .stream()
                .filter(candidate -> matches(candidate, repositoryAddress))
                .sorted(Comparator.comparingInt(this::prefixLength).reversed())
                .toList();
        if (matches.isEmpty()) return Optional.empty();
        int longest = prefixLength(matches.getFirst());
        List<GitCredential> best = matches.stream()
                .filter(candidate -> prefixLength(candidate) == longest).toList();
        if (best.size() > 1) {
            throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_CONFLICT);
        }
        GitCredential selected = best.getFirst();
        return Optional.of(new GitCredentialMaterial(
                selected.getType(), selected.getUsername(), decrypt(selected.getSecretCiphertext()),
                selected.getPassphraseCiphertext() == null
                        ? null : decrypt(selected.getPassphraseCiphertext())));
    }

    private ValidatedCredential validate(
            GitCredentialRequest request, boolean creating, GitCredential existing) {
        if (request == null) invalid("request");
        if (request.type() == null) invalid("type");
        if (request.username().isBlank()) invalid("username");
        GitRepositoryAddress address;
        try {
            address = GitAddressParser.parse(request.matchPrefix(), request.type());
        } catch (GitCredentialException exception) {
            invalid("matchPrefix");
            return null;
        }
        if (request.type() == GitCredentialType.HTTPS && !request.passphrase().isBlank()) {
            invalid("passphrase");
        }
        if (request.type() == GitCredentialType.SSH && !request.secret().isBlank()
                && !isPrivateKey(request.secret())) invalid("secret");
        if (creating && request.secret().isBlank()) invalid("secret");
        if (!creating && request.secret().isBlank()
                && existing.getType() != request.type()) invalid("secret");
        return new ValidatedCredential(address.canonical(), request.type(), request.username(),
                request.secret(), request.passphrase());
    }

    private boolean isPrivateKey(String secret) {
        String value = secret.stripLeading();
        return value.startsWith("-----BEGIN ") && value.contains(" PRIVATE KEY-----");
    }

    private boolean matches(GitCredential credential, GitRepositoryAddress source) {
        return GitAddressParser.parse(credential.getMatchPrefix(), credential.getType()).matches(source);
    }

    private int prefixLength(GitCredential credential) {
        return GitAddressParser.parse(credential.getMatchPrefix(), credential.getType()).prefixLength();
    }

    private String encryptRequired(String plaintext) {
        try {
            return cipher.encrypt(plaintext);
        } catch (IllegalStateException exception) {
            throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_KEY_UNAVAILABLE);
        }
    }

    private String encryptOptional(String plaintext) {
        return plaintext.isBlank() ? null : encryptRequired(plaintext);
    }

    private String decrypt(String ciphertext) {
        try {
            return cipher.decrypt(ciphertext);
        } catch (IllegalStateException exception) {
            throw new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_KEY_UNAVAILABLE);
        }
    }

    private GitCredential find(AuthenticatedUser actor, UUID id) {
        return repository.findByPlatformIdAndUserIdAndId(actor.platformId(), actor.id(), id)
                .orElseThrow(() -> new GitCredentialException(ApiErrorCode.GIT_CREDENTIAL_NOT_FOUND));
    }

    private AuthenticatedUser requireActor(AuthenticatedUser actor) {
        if (actor == null || actor.id() == null || actor.platformId() == null
                || actor.platformId().isBlank()) {
            throw new GitCredentialException(ApiErrorCode.UNAUTHORIZED);
        }
        return actor;
    }

    private void invalid(String field) {
        throw new GitCredentialException(
                ApiErrorCode.GIT_CREDENTIAL_INVALID, Map.of("field", field));
    }

    private record ValidatedCredential(
            String prefix, GitCredentialType type, String username, String secret, String passphrase) {
    }
}
