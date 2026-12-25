package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.identity.domain.GitCredentialType;

/** Git 地址的安全规范化结果。 */
public record GitRepositoryAddress(
        GitCredentialType type, String host, String path, String canonical) {
    /** 判断一个仓库来源是否位于当前地址前缀下。 */
    public boolean matches(GitRepositoryAddress source) {
        if (source == null || type != source.type || !host.equals(source.host)) return false;
        return "/".equals(path) || path.equals(source.path) || source.path.startsWith(path + "/");
    }

    /** 返回用于最长前缀选择的路径长度。 */
    public int prefixLength() {
        return path.length();
    }
}
