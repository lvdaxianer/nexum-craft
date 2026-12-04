package com.nexumcraft.platform.delivery.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/** 只执行仓库约定命令的本机 POC 执行器。 */
@Component
public class FixedProjectCommandExecutor {
    private static final Duration TIMEOUT = Duration.ofMinutes(5);
    private static final int MAX_LOG_LENGTH = 12_000;
    private final Duration timeout;
    private final ProcessLauncher processLauncher;

    public FixedProjectCommandExecutor() {
        this(TIMEOUT, (command, directory) -> new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .start());
    }

    FixedProjectCommandExecutor(Duration timeout, ProcessLauncher processLauncher) {
        this.timeout = timeout;
        this.processLauncher = processLauncher;
    }

    public CommandResult runTests(Path repositoryRoot) {
        CommandResult backend = run(List.of("mvn", "test"), repositoryRoot.resolve("backend"));
        if (!backend.success()) {
            return backend;
        }
        return run(List.of("npm", "run", "test:unit"), repositoryRoot.resolve("frontend"));
    }

    public CommandResult build(Path repositoryRoot) {
        CommandResult backend = run(List.of("mvn", "package", "-DskipTests"),
                repositoryRoot.resolve("backend"));
        if (!backend.success()) {
            return backend;
        }
        return run(List.of("npm", "run", "build"), repositoryRoot.resolve("frontend"));
    }

    public CommandResult run(List<String> command, Path directory) {
        if (!isAllowed(command)) {
            throw new IllegalArgumentException("命令不在交付白名单中");
        }
        try {
            Process process = processLauncher.start(command, directory);
            var outputReader = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "delivery-command-output");
                thread.setDaemon(true);
                return thread;
            });
            Future<byte[]> output = outputReader.submit(() -> readOutput(process.getInputStream()));
            boolean finished;
            try {
                finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            } finally {
                outputReader.shutdown();
            }
            if (!finished) {
                process.destroyForcibly();
                outputReader.shutdownNow();
                byte[] timeoutOutput = new byte[0];
                if (output.isDone()) {
                    try {
                        timeoutOutput = output.get();
                    } catch (ExecutionException exception) {
                        timeoutOutput = exception.getMessage() == null
                                ? new byte[0] : exception.getMessage().getBytes(StandardCharsets.UTF_8);
                    }
                }
                return new CommandResult(false, 124, "命令执行超时", truncate(timeoutOutput));
            }
            int exitCode = process.exitValue();
            byte[] capturedOutput;
            try {
                capturedOutput = output.get(5, TimeUnit.SECONDS);
            } catch (ExecutionException | TimeoutException exception) {
                outputReader.shutdownNow();
                return new CommandResult(false, 125, "命令输出读取失败", exception.getMessage());
            }
            return new CommandResult(exitCode == 0, exitCode,
                    exitCode == 0 ? "命令执行成功" : "命令执行失败", truncate(capturedOutput));
        } catch (IOException exception) {
            return new CommandResult(false, 127, "命令启动失败", exception.getMessage());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new CommandResult(false, 130, "命令被中断", exception.getMessage());
        }
    }

    private byte[] readOutput(InputStream inputStream) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int total = 0;
        int read;
        while ((read = inputStream.read(buffer)) != -1) {
            if (total < MAX_LOG_LENGTH) {
                int copyLength = Math.min(read, MAX_LOG_LENGTH - total);
                output.write(buffer, 0, copyLength);
                total += copyLength;
            }
        }
        return output.toByteArray();
    }

    private boolean isAllowed(List<String> command) {
        return command.equals(List.of("mvn", "test"))
                || command.equals(List.of("npm", "run", "test:unit"))
                || command.equals(List.of("mvn", "package", "-DskipTests"))
                || command.equals(List.of("npm", "run", "build"));
    }

    private String truncate(byte[] output) {
        String value = new String(output, StandardCharsets.UTF_8);
        return value.length() <= MAX_LOG_LENGTH
                ? value : value.substring(value.length() - MAX_LOG_LENGTH);
    }

    public record CommandResult(boolean success, int exitCode, String summary, String log) {
    }

    @FunctionalInterface
    interface ProcessLauncher {
        Process start(List<String> command, Path directory) throws IOException;
    }
}
