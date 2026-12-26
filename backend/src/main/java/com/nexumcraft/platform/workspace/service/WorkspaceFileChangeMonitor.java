package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;

/** 以工作区为边界，通过快照校对发现 AI、编辑器和终端产生的文件变化。 */
@Service
public class WorkspaceFileChangeMonitor implements AutoCloseable {
    private static final String GIT_DIRECTORY = ".git";
    private static final String RUNTIME_DIRECTORY = ".nexum-runtime";

    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1, runnable -> {
        Thread thread = new Thread(runnable, "workspace-file-change-monitor");
        thread.setDaemon(true);
        return thread;
    });

    /** 启动指定工作区的轮询监听，首次快照不产生事件。 */
    public void start(UUID workspaceId, Path workspaceRoot, Consumer<FileChange> listener) {
        State state = new State(workspaceId, checkedRoot(workspaceRoot), listener,
                snapshot(workspaceId, workspaceRoot));
        State previous = states.put(workspaceId, state);
        if (previous != null) previous.cancel();
        state.future = scheduler.scheduleWithFixedDelay(
                () -> publish(state), 250, 250, TimeUnit.MILLISECONDS);
    }

    /** 停止指定工作区监听，不能影响其它工作区。 */
    public void stop(UUID workspaceId) {
        State state = states.remove(workspaceId);
        if (state != null) state.cancel();
    }

    /** 执行一次工作区快照校对，便于 REST、测试和不可靠挂载目录使用。 */
    public List<FileChange> scan(UUID workspaceId, Path workspaceRoot) {
        State state = states.computeIfAbsent(workspaceId,
                ignored -> new State(workspaceId, checkedRoot(workspaceRoot), ignoredEvent -> { }, Map.of()));
        Map<String, FileFingerprint> current = snapshot(workspaceId, workspaceRoot);
        List<FileChange> changes = diff(workspaceId, state.snapshot, current);
        state.snapshot = current;
        return changes;
    }

    private void publish(State state) {
        try {
            Map<String, FileFingerprint> current = snapshot(state.workspaceId, state.root);
            List<FileChange> changes = diff(state.workspaceId, state.snapshot, current);
            state.snapshot = current;
            changes.forEach(state.listener);
        } catch (RuntimeException ignored) {
            // 物理目录可能正在被删除；下一轮会重新校对，删除流程负责最终收口。
        }
    }

    private List<FileChange> diff(UUID workspaceId, Map<String, FileFingerprint> before,
            Map<String, FileFingerprint> after) {
        List<String> added = new ArrayList<>();
        List<String> deleted = new ArrayList<>();
        List<FileChange> changes = new ArrayList<>();
        after.forEach((path, fingerprint) -> {
            FileFingerprint old = before.get(path);
            if (old == null) added.add(path);
            else if (!old.equals(fingerprint)) changes.add(new FileChange(workspaceId, path, ChangeType.MODIFIED));
        });
        before.keySet().stream().filter(path -> !after.containsKey(path)).forEach(deleted::add);
        for (String addedPath : added) {
            String renamedFrom = deleted.stream().filter(path -> before.get(path).equals(after.get(addedPath)))
                    .findFirst().orElse(null);
            if (renamedFrom != null) {
                deleted.remove(renamedFrom);
                changes.add(new FileChange(workspaceId, addedPath, ChangeType.RENAMED));
            } else {
                changes.add(new FileChange(workspaceId, addedPath, ChangeType.ADDED));
            }
        }
        deleted.forEach(path -> changes.add(new FileChange(workspaceId, path, ChangeType.DELETED)));
        return changes.stream().sorted(Comparator.comparing(FileChange::path)).toList();
    }

    private Map<String, FileFingerprint> snapshot(UUID workspaceId, Path workspaceRoot) {
        Path root = checkedRoot(workspaceRoot);
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> !Files.isSymbolicLink(path))
                    .filter(path -> !isIgnored(root, path))
                    .collect(java.util.stream.Collectors.toMap(
                            path -> root.relativize(path).toString().replace(path.getFileSystem().getSeparator(), "/"),
                            this::fingerprint,
                            (left, right) -> right));
        } catch (IOException exception) {
            throw new WorkspaceStorageException("无法读取工作区文件变化: " + workspaceId, exception);
        }
    }

    private FileFingerprint fingerprint(Path path) {
        try (InputStream input = Files.newInputStream(path, StandardOpenOption.READ)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            input.transferTo(new java.io.OutputStream() {
                @Override public void write(int value) { digest.update((byte) value); }
                @Override public void write(byte[] bytes, int offset, int length) { digest.update(bytes, offset, length); }
            });
            return new FileFingerprint(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new WorkspaceStorageException("无法计算文件变化指纹: " + path, exception);
        }
    }

    private Path checkedRoot(Path root) {
        if (root == null || !Files.isDirectory(root) || Files.isSymbolicLink(root)) {
            throw new WorkspaceStorageException("工作区目录不可用: " + root);
        }
        return root.toAbsolutePath().normalize();
    }

    private boolean isIgnored(Path root, Path path) {
        for (Path segment : root.relativize(path)) {
            if (GIT_DIRECTORY.equals(segment.toString()) || RUNTIME_DIRECTORY.equals(segment.toString())) return true;
        }
        return false;
    }

    public enum ChangeType { ADDED, MODIFIED, DELETED, RENAMED }

    public record FileChange(UUID workspaceId, String path, ChangeType type) { }

    private record FileFingerprint(String sha256) { }

    private static final class State {
        private final UUID workspaceId;
        private final Path root;
        private final Consumer<FileChange> listener;
        private volatile Map<String, FileFingerprint> snapshot;
        private volatile java.util.concurrent.ScheduledFuture<?> future;

        private State(UUID workspaceId, Path root, Consumer<FileChange> listener,
                Map<String, FileFingerprint> snapshot) {
            this.workspaceId = workspaceId;
            this.root = root;
            this.listener = listener;
            this.snapshot = snapshot;
        }

        private void cancel() {
            if (future != null) future.cancel(false);
        }
    }

    @Override
    public void close() {
        states.values().forEach(State::cancel);
        states.clear();
        scheduler.shutdownNow();
    }
}
