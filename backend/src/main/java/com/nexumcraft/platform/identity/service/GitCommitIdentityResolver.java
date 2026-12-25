package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * 按 Git 覆盖值和用户管理资料解析当前用户的 Git 提交人身份。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
@Service
public class GitCommitIdentityResolver {
    /**
     * 解析提交人身份。
     *
     * @param sources Git 覆盖值与用户管理回退值
     * @return 可用于 Git 提交的身份
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    public Identity resolve(Sources sources) {
        Objects.requireNonNull(sources, "sources");
        String name = firstText(sources.gitName(), sources.displayName());
        String email = firstText(sources.gitEmail(), sources.userEmail());
        if (name.isEmpty() || email.isEmpty()) {
            throw new GitCommitIdentityException(ApiErrorCode.GIT_COMMIT_IDENTITY_REQUIRED);
        }
        return new Identity(name, email);
    }

    private String firstText(String preferred, String fallback) {
        String candidate = preferred == null ? "" : preferred.trim();
        return candidate.isEmpty() ? normalize(fallback) : candidate;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    /** Git 提交身份的来源字段。 */
    public record Sources(String gitName, String gitEmail, String displayName, String userEmail) {
    }

    /** 已解析的 Git 提交身份。 */
    public record Identity(String name, String email) {
    }
}
