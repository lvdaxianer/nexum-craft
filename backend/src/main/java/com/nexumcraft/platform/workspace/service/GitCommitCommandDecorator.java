package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.identity.service.GitCommitIdentityResolver.Identity;
import java.util.ArrayList;
import java.util.List;

/**
 * 为受控 Git commit 命令注入一次性提交人身份，不修改服务器全局配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
final class GitCommitCommandDecorator {
    private GitCommitCommandDecorator() {
    }

    /**
     * 为 Git commit 命令添加一次性提交人配置参数。
     *
     * @param tokens 已通过终端白名单校验的命令 token
     * @param identity 当前用户解析后的提交人身份
     * @return 注入身份后的命令 token
     */
    static List<String> decorate(List<String> tokens, Identity identity) {
        if (identity == null) {
            return tokens;
        }
        if (tokens.size() < 2 || !"git".equals(tokens.getFirst())
                || !tokens.subList(1, tokens.size()).contains("commit")) {
            return tokens;
        }
        List<String> decorated = new ArrayList<>(tokens.size() + 4);
        decorated.add("git");
        decorated.add("-c");
        decorated.add("user.name=" + identity.name());
        decorated.add("-c");
        decorated.add("user.email=" + identity.email());
        decorated.addAll(tokens.subList(1, tokens.size()));
        return List.copyOf(decorated);
    }
}
