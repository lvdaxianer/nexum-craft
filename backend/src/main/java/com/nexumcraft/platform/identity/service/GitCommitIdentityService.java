package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.identity.web.GitCommitIdentityRequest;
import com.nexumcraft.platform.identity.web.GitCommitIdentityResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理当前用户的 Git 提交人覆盖值，并展示回退后的最终身份。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
@Service
public class GitCommitIdentityService {
    private final PlatformUserRepository userRepository;
    private final PlatformProperties platformProperties;

    public GitCommitIdentityService(
            PlatformUserRepository userRepository, PlatformProperties platformProperties) {
        this.userRepository = userRepository;
        this.platformProperties = platformProperties;
    }

    /**
     * 查询当前用户的 Git 提交人覆盖值和回退后的最终身份。
     *
     * @param actor 当前认证用户
     * @return 当前用户 Git 提交人身份摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @Transactional(readOnly = true)
    public GitCommitIdentityResponse get(AuthenticatedUser actor) {
        return response(findUser(actor));
    }

    /**
     * 保存当前用户的 Git 提交人可选覆盖值。
     *
     * @param actor 当前认证用户
     * @param request Git 提交人覆盖值请求
     * @return 保存后的 Git 提交人身份摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @Transactional
    public GitCommitIdentityResponse update(
            AuthenticatedUser actor, GitCommitIdentityRequest request) {
        PlatformUser user = findUser(actor);
        user.changeGitIdentity(normalize(request.gitName()), normalize(request.gitEmail()));
        return response(userRepository.saveAndFlush(user));
    }

    private PlatformUser findUser(AuthenticatedUser actor) {
        return userRepository.findByPlatformIdAndId(platformProperties.getPlatformId(), actor.id())
                .orElseThrow(() -> new GitCommitIdentityException(ApiErrorCode.NOT_FOUND));
    }

    private GitCommitIdentityResponse response(PlatformUser user) {
        String userDisplayName = normalize(user.getDisplayName());
        String userEmail = normalize(user.getEmail());
        return new GitCommitIdentityResponse(
                normalize(user.getGitName()), normalize(user.getGitEmail()),
                userDisplayName, userEmail,
                firstText(user.getGitName(), userDisplayName),
                firstText(user.getGitEmail(), userEmail));
    }

    private String firstText(String preferred, String fallback) {
        String value = normalize(preferred);
        return value.isEmpty() ? normalize(fallback) : value;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }
}
