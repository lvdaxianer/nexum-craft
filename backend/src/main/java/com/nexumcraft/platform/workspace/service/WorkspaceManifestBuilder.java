package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * 从工作副本构建稳定、完整且受大小限制的 scope manifest。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Component
public class WorkspaceManifestBuilder {
    private final WorkspaceVersionProperties properties;
    private final WorkspaceIgnoreRules ignoreRules;

    /**
     * 创建 manifest builder。
     *
     * @param properties 版本存储配置
     */
    public WorkspaceManifestBuilder(WorkspaceVersionProperties properties) {
        this.properties = properties;
        this.ignoreRules = new WorkspaceIgnoreRules();
    }

    /**
     * 扫描 scope 目录并生成稳定 manifest；超大文件和临时文件不纳入。
     *
     * @param scopeRoot scope 物理目录
     * @return manifest 快照
     */
    public WorkspaceManifestSnapshot build(Path scopeRoot) {
        Path root = requireDirectory(scopeRoot);
        String scopeDir = root.getFileName() == null ? null : root.getFileName().toString();
        return build(root, scopeDir);
    }

    /**
     * 扫描指定受管 scope，并应用该 scope 的排除规则。
     *
     * @param scopeRoot scope 物理目录
     * @param scopeDir 工作区顶层目录名
     * @return manifest 快照
     */
    public WorkspaceManifestSnapshot build(Path scopeRoot, String scopeDir) {
        Path root = requireDirectory(scopeRoot);
        List<WorkspaceManifestFile> files = scan(root, scopeDir);
        if (files.size() > properties.getMaxManifestFiles()) {
            throw new IllegalArgumentException("workspace manifest file limit exceeded");
        }
        return snapshot(files);
    }

    private List<WorkspaceManifestFile> scan(Path root, String scopeDir) {
        List<String> gitignoreRules = WorkspaceDirectoryCatalog.GIT.equals(scopeDir)
                ? ignoreRules.loadGitignore(root) : List.of();
        try (Stream<Path> paths = Files.walk(root)) {
            List<WorkspaceManifestFile> files = paths.filter(path -> path.startsWith(root))
                    .filter(path -> !Files.isSymbolicLink(path))
                    .filter(path -> !isIgnored(root, scopeDir, path, gitignoreRules))
                    .filter(Files::isRegularFile)
                    .filter(path -> !isTemporary(path.getFileName().toString()))
                    .map(path -> toManifestFile(root, path))
                    .flatMap(Optional::stream)
                    .limit((long) properties.getMaxManifestFiles() + 1L)
                    .toList();
            if (files.size() > properties.getMaxManifestFiles()) {
                throw new IllegalArgumentException("workspace manifest file limit exceeded");
            }
            return files.stream().sorted(Comparator.comparing(WorkspaceManifestFile::path)).toList();
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private boolean isIgnored(Path root, String scopeDir, Path path, List<String> gitignoreRules) {
        return WorkspaceDirectoryCatalog.GIT.equals(scopeDir)
                && ignoreRules.isExcluded(root, path, gitignoreRules);
    }

    private Optional<WorkspaceManifestFile> toManifestFile(Path root, Path path) {
        try {
            long size = Files.size(path);
            if (size > properties.getMaxBlobSize()) {
                return Optional.empty();
            }
            return Optional.of(new WorkspaceManifestFile(relativePath(root, path), hash(path), size));
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private WorkspaceManifestSnapshot snapshot(List<WorkspaceManifestFile> files) {
        StringBuilder serialized = new StringBuilder();
        long totalBytes = 0L;
        for (WorkspaceManifestFile file : files) {
            serialized.append(file.path()).append('\0').append(file.hash()).append('\0')
                    .append(file.sizeBytes()).append('\n');
            totalBytes += file.sizeBytes();
        }
        return new WorkspaceManifestSnapshot(files, hash(serialized.toString()), totalBytes);
    }

    private Path requireDirectory(Path root) {
        if (root == null || !Files.isDirectory(root)) {
            throw new IllegalArgumentException("workspace scope directory is required");
        }
        return root.toAbsolutePath().normalize();
    }

    private boolean isTemporary(String filename) {
        return filename.startsWith(".upload-") || filename.endsWith(".tmp")
                || filename.endsWith(".part");
    }

    private String relativePath(Path root, Path path) {
        return root.relativize(path).toString()
                .replace(path.getFileSystem().getSeparator(), "/");
    }

    private String hash(Path path) {
        try (InputStream input = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            input.transferTo(new java.security.DigestOutputStream(
                    java.io.OutputStream.nullOutputStream(), digest));
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
