package com.nexumcraft.platform.project.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecureGitCloneExecutorTest {
    @TempDir
    private Path tempRoot;

    @Test
    void buildsParameterizedCloneArgumentsWithoutCredentialMaterial() {
        ProjectRepositoryConfiguration repository = new ProjectRepositoryConfiguration(
                "platform-1", java.util.UUID.randomUUID(),
                "https://git.example.com/team-a/app.git", "app", "develop", "app", 0);

        List<String> command = SecureGitCloneExecutor.commandFor(
                repository, Path.of("/var/lib/nexum/workspace/git/app"));

        assertThat(command).containsExactly(
                "git", "clone", "--branch", "develop", "--single-branch",
                "https://git.example.com/team-a/app.git", "/var/lib/nexum/workspace/git/app");
        assertThat(command).doesNotContain("token", "private-key", "passphrase");
    }

    @Test
    void clonesThroughStagingAndCleansTemporaryDirectoryWithoutOverwritingTarget() throws Exception {
        Path source = tempRoot.resolve("source");
        run("git", "init", "-b", "main", source.toString());
        Files.writeString(source.resolve("README.md"), "test");
        run("git", "-C", source.toString(), "add", ".");
        run("git", "-C", source.toString(), "-c", "user.name=Test", "-c",
                "user.email=test@example.com", "commit", "-m", "init");
        Path gitRoot = tempRoot.resolve("workspace");
        ProjectRepositoryConfiguration repository = new ProjectRepositoryConfiguration(
                "platform-1", UUID.randomUUID(), source.toString(), null, "main", "app", 0);

        GitCloneResult result = new SecureGitCloneExecutor().clone(gitRoot, repository, null);

        assertThat(result.success()).isTrue();
        assertThat(Files.isDirectory(gitRoot.resolve("app"))).isTrue();
        try (var children = Files.list(gitRoot)) {
            assertThat(children.map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith(".nexum-clone-")).toList()).isEmpty();
        }
    }

    @Test
    void refusesToOverwriteAnExistingTargetDirectory() throws IOException {
        Path gitRoot = tempRoot.resolve("workspace");
        Files.createDirectories(gitRoot.resolve("app"));
        ProjectRepositoryConfiguration repository = new ProjectRepositoryConfiguration(
                "platform-1", UUID.randomUUID(), "https://git.example.com/app.git",
                null, "main", "app", 0);

        GitCloneResult result = new SecureGitCloneExecutor().clone(gitRoot, repository, null);

        assertThat(result.errorCode()).isEqualTo("GIT_TARGET_CONFLICT");
        assertThat(Files.isDirectory(gitRoot.resolve("app"))).isTrue();
    }

    private void run(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        assertThat(process.waitFor()).isZero();
    }
}
