package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.identity.service.GitCommitIdentityResolver.Identity;
import java.util.List;
import org.junit.jupiter.api.Test;

class GitCommitCommandDecoratorTest {
    @Test
    void injectsIdentityOnlyForGitCommitCommands() {
        Identity identity = new Identity("Alice Developer", "alice@example.com");

        assertThat(GitCommitCommandDecorator.decorate(
                List.of("git", "commit", "-m", "finish"), identity))
                .containsExactly(
                        "git", "-c", "user.name=Alice Developer", "-c", "user.email=alice@example.com",
                        "commit", "-m", "finish");
        assertThat(GitCommitCommandDecorator.decorate(List.of("git", "status"), identity))
                .containsExactly("git", "status");
    }
}
