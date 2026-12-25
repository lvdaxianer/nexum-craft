package com.nexumcraft.platform.project.service;

/** Git Clone 的非敏感结果。 */
public record GitCloneResult(boolean success, String errorCode, String errorMessage) {
    public static GitCloneResult succeeded() {
        return new GitCloneResult(true, null, null);
    }

    public static GitCloneResult failure(String errorCode, String errorMessage) {
        return new GitCloneResult(false, errorCode, errorMessage);
    }
}
