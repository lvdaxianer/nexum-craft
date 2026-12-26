package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;

/** 管理工作区独立的构建、运行、端口、日志、临时目录和进程边界。 */
@Service
public class WorkspaceRuntimeIsolationService {
    private static final int PORT_START = 41_000;
    private static final int PORT_END = 41_999;
    private static final String RUNTIME_DIRECTORY = ".nexum-runtime";

    private final WorkspaceFileChangeMonitor fileChangeMonitor;
    private final Map<UUID, RuntimeContext> contexts = new ConcurrentHashMap<>();
    private final Map<UUID, Set<Process>> processes = new ConcurrentHashMap<>();
    private final Set<Integer> allocatedPorts = ConcurrentHashMap.newKeySet();

    public WorkspaceRuntimeIsolationService(WorkspaceFileChangeMonitor fileChangeMonitor) {
        this.fileChangeMonitor = fileChangeMonitor;
    }

    /** 为工作区准备唯一运行上下文；同一工作区重复调用复用自身端口和目录。 */
    public RuntimeContext prepare(UUID workspaceId, Path workspaceRoot) {
        if (workspaceId == null || workspaceRoot == null || !Files.isDirectory(workspaceRoot)) {
            throw new WorkspaceStorageException("工作区运行根目录不可用");
        }
        Path root = workspaceRoot.toAbsolutePath().normalize();
        return contexts.computeIfAbsent(workspaceId, ignored -> createContext(workspaceId, root));
    }

    public void registerProcess(UUID workspaceId, Process process) {
        processes.computeIfAbsent(workspaceId, ignored -> ConcurrentHashMap.newKeySet()).add(process);
    }

    public void unregisterProcess(UUID workspaceId, Process process) {
        Set<Process> running = processes.get(workspaceId);
        if (running != null) {
            running.remove(process);
            if (running.isEmpty()) processes.remove(workspaceId, running);
        }
    }

    /** 删除工作区前停止该工作区的进程和监听，不会触碰其它工作区。 */
    public void cleanup(UUID workspaceId) {
        Set<Process> running = processes.remove(workspaceId);
        if (running != null) running.forEach(process -> {
            if (process.isAlive()) process.destroyForcibly();
        });
        fileChangeMonitor.stop(workspaceId);
        RuntimeContext context = contexts.remove(workspaceId);
        if (context != null) allocatedPorts.remove(context.port());
    }

    public void startFileChangeMonitoring(UUID workspaceId, Path workspaceRoot,
            Consumer<WorkspaceFileChangeMonitor.FileChange> listener) {
        prepare(workspaceId, workspaceRoot);
        fileChangeMonitor.start(workspaceId, workspaceRoot, listener);
    }

    public java.util.List<WorkspaceFileChangeMonitor.FileChange> scanFileChanges(UUID workspaceId,
            Path workspaceRoot) {
        prepare(workspaceId, workspaceRoot);
        return fileChangeMonitor.scan(workspaceId, workspaceRoot);
    }

    public void appendLog(UUID workspaceId, String stream, String content) {
        RuntimeContext context = contexts.get(workspaceId);
        if (context == null) throw new WorkspaceStorageException("工作区运行上下文不存在: " + workspaceId);
        try {
            String line = "[" + Instant.now() + "][" + stream + "]\n" + content;
            Files.writeString(context.logDirectory().resolve("runtime.log"), line + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new WorkspaceStorageException("无法写入工作区运行日志", exception);
        }
    }

    private RuntimeContext createContext(UUID workspaceId, Path root) {
        Path runtime = root.resolve(RUNTIME_DIRECTORY).normalize();
        if (!runtime.startsWith(root)) throw new WorkspaceStorageException("运行目录越界");
        try {
            Path build = Files.createDirectories(runtime.resolve("build"));
            Path dependencies = Files.createDirectories(runtime.resolve("dependencies"));
            Path logs = Files.createDirectories(runtime.resolve("logs"));
            Path temporary = Files.createDirectories(runtime.resolve("tmp"));
            return new RuntimeContext(workspaceId, root, build, dependencies, logs, temporary, allocatePort());
        } catch (IOException exception) {
            throw new WorkspaceStorageException("无法创建工作区运行目录", exception);
        }
    }

    private int allocatePort() {
        for (int port = PORT_START; port <= PORT_END; port++) {
            if (allocatedPorts.add(port)) {
                try (ServerSocket ignored = new ServerSocket(port)) {
                    return port;
                } catch (IOException exception) {
                    allocatedPorts.remove(port);
                }
            }
        }
        throw new WorkspaceStorageException("没有可用的工作区运行端口");
    }

    public record RuntimeContext(UUID workspaceId, Path workspaceRoot, Path buildDirectory,
            Path dependencyDirectory, Path logDirectory, Path temporaryDirectory, int port) {
        public Map<String, String> environment() {
            return Map.of(
                    "NEXUM_WORKSPACE_ID", workspaceId.toString(),
                    "NEXUM_WORKSPACE_ROOT", workspaceRoot.toString(),
                    "NEXUM_WORKSPACE_BUILD_DIR", buildDirectory.toString(),
                    "NEXUM_WORKSPACE_DEPENDENCY_DIR", dependencyDirectory.toString(),
                    "NEXUM_WORKSPACE_LOG_DIR", logDirectory.toString(),
                    "NEXUM_WORKSPACE_TMP_DIR", temporaryDirectory.toString(),
                    "NEXUM_WORKSPACE_PORT", Integer.toString(port),
                    "PORT", Integer.toString(port),
                    "VITE_PORT", Integer.toString(port));
        }
    }
}
