package com.nexumcraft.platform.workspace.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

/**
 * 在平台工作区边界内读取 Git 远程分支。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
@Service
public class GitBranchService {
    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration OUTPUT_READ_TIMEOUT = Duration.ofSeconds(1);
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;
    private static final int OUTPUT_BUFFER_BYTES = 4096;
    private static final Pattern HEAD_POINTER = Pattern.compile("\\s*[^/]+/HEAD\\s+->\\s+.*");

    /**
     * 查询 Git 远程分支，失败时返回当前分支降级结果。
     *
     * @param gitRoot Git 工作目录
     * @param fallbackBranch 工作区持久化的当前分支
     * @return 分支列表及可用性提示
     */
    public Result list(Path gitRoot, String fallbackBranch) {
        String fallback = fallbackBranch == null ? "" : fallbackBranch.trim();
        if (!Files.isDirectory(gitRoot)) return degraded(fallback, "Git 目录尚未准备好");
        try {
            CommandResult result = run(gitRoot, "branch", "-r");
            if (result.exitCode() != 0) return degraded(fallback, "远程分支列表暂不可用");
            Set<String> branches = parseRemoteBranches(result.output());
            if (branches.isEmpty()) return degraded(fallback, "远程分支列表为空");
            String current = currentBranch(gitRoot, fallback);
            return new Result(List.copyOf(branches), current, true, null);
        } catch (IOException exception) {
            return degraded(fallback, "远程分支列表暂不可用");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return degraded(fallback, "远程分支列表读取被中断");
        }
    }

    /**
     * 判断目标分支是否可以作为 Fork 分支。
     *
     * @param gitRoot Git 工作目录
     * @param branch 目标分支
     * @param fallbackBranch 工作区持久化的当前分支
     * @return 是否允许使用目标分支
     */
    public boolean isAvailable(Path gitRoot, String branch, String fallbackBranch) {
        String candidate = branch == null ? "" : branch.trim();
        if (candidate.isEmpty()) return true;
        Result result = list(gitRoot, fallbackBranch);
        return result.branches().contains(candidate)
                || candidate.equals(result.currentBranch());
    }

    private Result degraded(String fallback, String warning) {
        return new Result(fallback.isBlank() ? List.of() : List.of(fallback), fallback, false, warning);
    }

    private Set<String> parseRemoteBranches(String output) {
        Set<String> branches = new LinkedHashSet<>();
        for (String line : output.split("\\R")) {
            String value = line.trim();
            if (value.isEmpty() || HEAD_POINTER.matcher(value).matches()) continue;
            branches.add(value);
        }
        return branches;
    }

    private String currentBranch(Path gitRoot, String fallback) throws IOException, InterruptedException {
        CommandResult result = run(gitRoot, "branch", "--show-current");
        String current = result.exitCode() == 0 ? result.output().trim() : "";
        return current.isBlank() ? fallback : current;
    }

    private CommandResult run(Path gitRoot, String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command)
                .directory(gitRoot.toFile())
                .redirectErrorStream(true)
                .start();
        FutureTask<String> outputTask = new FutureTask<>(() -> readOutput(process.getInputStream()));
        Thread.startVirtualThread(outputTask);
        boolean completed = process.waitFor(COMMAND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        if (!completed) {
            process.destroyForcibly();
            return new CommandResult(-1, readOutputAfterTimeout(outputTask));
        }
        return new CommandResult(process.exitValue(), readOutputAfterTimeout(outputTask));
    }

    private String readOutputAfterTimeout(FutureTask<String> outputTask) throws InterruptedException {
        try {
            return outputTask.get(OUTPUT_READ_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException | TimeoutException exception) {
            return "";
        }
    }

    private String readOutput(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(MAX_OUTPUT_BYTES, OUTPUT_BUFFER_BYTES));
        byte[] buffer = new byte[OUTPUT_BUFFER_BYTES];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            int remaining = MAX_OUTPUT_BYTES - total;
            if (remaining > 0) {
                int accepted = Math.min(read, remaining);
                output.write(buffer, 0, accepted);
                total += accepted;
            }
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    public record Result(List<String> branches, String currentBranch, boolean available, String warning) {
        public Result {
            branches = branches == null ? List.of() : List.copyOf(branches);
            currentBranch = currentBranch == null ? "" : currentBranch;
        }
    }

    private record CommandResult(int exitCode, String output) {
    }
}
