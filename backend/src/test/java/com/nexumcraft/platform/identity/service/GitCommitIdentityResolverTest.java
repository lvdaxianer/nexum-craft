package com.nexumcraft.platform.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class GitCommitIdentityResolverTest {
    private final GitCommitIdentityResolver resolver = new GitCommitIdentityResolver();

    @Test
    void prefersConfiguredGitOverrides() {
        GitCommitIdentityResolver.Identity identity = resolver.resolve(
                new GitCommitIdentityResolver.Sources(
                        "Git Author", "git@example.com", "User Display", "user@example.com"));

        assertThat(identity.name()).isEqualTo("Git Author");
        assertThat(identity.email()).isEqualTo("git@example.com");
    }

    @Test
    void fallsBackToUserManagementValuesWhenOverridesAreBlank() {
        GitCommitIdentityResolver.Identity identity = resolver.resolve(
                new GitCommitIdentityResolver.Sources(
                        "  ", "", "User Display", "user@example.com"));

        assertThat(identity.name()).isEqualTo("User Display");
        assertThat(identity.email()).isEqualTo("user@example.com");
    }

    @Test
    void rejectsAnIdentityWhenAResolvedFieldIsBlank() {
        assertThatThrownBy(() -> resolver.resolve(
                new GitCommitIdentityResolver.Sources("", "", "User Display", "")))
                .isInstanceOf(GitCommitIdentityException.class);
    }
}
