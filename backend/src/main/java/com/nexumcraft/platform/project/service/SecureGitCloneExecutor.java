package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.identity.domain.GitCredentialType;
import com.nexumcraft.platform.identity.service.GitCredentialMaterial;
import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/** 使用参数化进程和短生命周期认证文件执行受控 Git Clone。 */
@Component
public class SecureGitCloneExecutor implements GitCloneExecutor {
    private static final Duration TIMEOUT = Duration.ofMinutes(2);
    private static final Set<PosixFilePermission> PRIVATE_FILE_PERMISSIONS = EnumSet.of(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    @Override
    public GitCloneResult clone(
            Path gitRoot, ProjectRepositoryConfiguration repository, GitCredentialMaterial credential) {
        Path root = gitRoot.toAbsolutePath().normalize();
        Path target = root.resolve(repository.getDirectoryName()).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            return GitCloneResult.failure("GIT_CLONE_FAILED", "Git 目标目录无效");
        }
        if (Files.exists(target)) {
            return GitCloneResult.failure("GIT_TARGET_CONFLICT", "Git 目标目录已存在");
        }
        Path staging = root.resolve(".nexum-clone-" + UUID.randomUUID()).normalize();
        try {
            Files.createDirectories(root);
            Files.createDirectories(staging.getParent());
            TemporaryAuth temporaryAuth = TemporaryAuth.create(credential);
            try {
                ProcessBuilder processBuilder = new ProcessBuilder(commandFor(repository, staging))
                        .directory(root.toFile()).redirectErrorStream(true);
                temporaryAuth.configure(processBuilder.environment());
                Process process = processBuilder.start();
                String output = readOutput(process.getInputStream());
                boolean finished = process.waitFor(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
                if (!finished) {
                    process.destroyForcibly();
                    return GitCloneResult.failure("GIT_CLONE_FAILED", "Git 来源准备超时");
                }
                if (process.exitValue() == 0) {
                    if (Files.exists(target)) {
                        return GitCloneResult.failure("GIT_TARGET_CONFLICT", "Git 目标目录已存在");
                    }
                    Files.move(staging, target);
                    return GitCloneResult.succeeded();
                }
                return classifyFailure(output, credential != null);
            } finally {
                temporaryAuth.cleanup();
                deleteRecursively(staging);
            }
        } catch (IOException exception) {
            return GitCloneResult.failure("GIT_CLONE_FAILED", "Git 来源准备失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return GitCloneResult.failure("GIT_CLONE_FAILED", "Git 来源准备被中断");
        }
    }

    static List<String> commandFor(ProjectRepositoryConfiguration repository, Path target) {
        return List.of("git", "clone", "--branch", repository.getBranch(), "--single-branch",
                repository.getSource(), target.toString());
    }

    private GitCloneResult classifyFailure(String output, boolean hasCredential) {
        String normalized = output == null ? "" : output.toLowerCase(java.util.Locale.ROOT);
        if (normalized.contains("host key verification failed")
                || normalized.contains("could not verify the host")) {
            return GitCloneResult.failure("GIT_HOST_UNTRUSTED", "Git SSH 主机未通过校验");
        }
        if (normalized.contains("authentication failed")
                || normalized.contains("permission denied")
                || normalized.contains("could not read username")
                || normalized.contains("repository not found")) {
            return GitCloneResult.failure(
                    hasCredential ? "GIT_AUTH_FAILED" : "GIT_CREDENTIAL_REQUIRED",
                    hasCredential ? "Git 来源认证失败" : "请先配置匹配的 Git 凭据");
        }
        return GitCloneResult.failure("GIT_CLONE_FAILED", "Git 来源准备失败");
    }

    private String readOutput(InputStream input) throws IOException {
        byte[] bytes = input.readAllBytes();
        return new String(bytes, 0, Math.min(bytes.length, 8192), StandardCharsets.UTF_8);
    }

    private static void deleteRecursively(Path path) throws IOException {
        if (!Files.exists(path)) return;
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, IOException exception)
                    throws IOException {
                if (exception != null) throw exception;
                Files.deleteIfExists(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void setPrivatePermissions(Path path) {
        try {
            Files.setPosixFilePermissions(path, PRIVATE_FILE_PERMISSIONS);
        } catch (UnsupportedOperationException | IOException ignored) {
            // Windows 没有 POSIX 权限模型；临时目录仍由操作系统访问控制保护。
        }
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static final class TemporaryAuth {
        private final Path privateKey;
        private final Path askPass;

        private TemporaryAuth(Path privateKey, Path askPass) {
            this.privateKey = privateKey;
            this.askPass = askPass;
        }

        static TemporaryAuth create(GitCredentialMaterial credential) throws IOException {
            if (credential == null) return new TemporaryAuth(null, null);
            if (credential.type() == GitCredentialType.SSH) {
                Path key = Files.createTempFile("nexum-git-key-", ".tmp");
                Files.writeString(key, credential.secret(), StandardCharsets.UTF_8);
                setPrivatePermissions(key);
                Path askPass = credential.passphrase() == null || credential.passphrase().isBlank()
                        ? null : createAskPass(credential.passphrase());
                return new TemporaryAuth(key, askPass);
            }
            return new TemporaryAuth(null, createAskPassScript(
                    "*Username*", credential.username(), credential.secret()));
        }

        private static Path createAskPass(String passphrase) throws IOException {
            return createAskPassScript("*", passphrase, passphrase);
        }

        private static Path createAskPassScript(
                String usernamePattern, String username, String secret) throws IOException {
            Path askPass = Files.createTempFile("nexum-git-askpass-", ".sh");
            String script = "#!/bin/sh\n"
                    + "case \"$1\" in\n"
                    + "  " + usernamePattern + ") printf '%s\\n' " + shellQuote(username) + ";;\n"
                    + "  *) printf '%s\\n' " + shellQuote(secret) + ";;\n"
                    + "esac\n";
            Files.writeString(askPass, script, StandardCharsets.UTF_8);
            setPrivatePermissions(askPass);
            return askPass;
        }

        void configure(Map<String, String> environment) {
            environment.put("GIT_TERMINAL_PROMPT", "0");
            if (privateKey != null) {
                environment.put("GIT_SSH_COMMAND", "ssh -i " + shellQuote(privateKey.toString())
                        + " -o IdentitiesOnly=yes -o StrictHostKeyChecking=yes");
                if (askPass != null) {
                    environment.put("SSH_ASKPASS", askPass.toString());
                    environment.put("SSH_ASKPASS_REQUIRE", "force");
                    environment.put("DISPLAY", ":0");
                }
            }
            if (askPass != null) {
                environment.put("GIT_ASKPASS", askPass.toString());
            }
        }

        void cleanup() {
            try { if (privateKey != null) Files.deleteIfExists(privateKey); } catch (IOException ignored) { }
            try { if (askPass != null) Files.deleteIfExists(askPass); } catch (IOException ignored) { }
        }
    }
}
