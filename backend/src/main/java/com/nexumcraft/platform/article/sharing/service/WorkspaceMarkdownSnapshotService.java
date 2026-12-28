package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * 在工作区边界内安全读取 Markdown 文件并生成不可变正文快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
@Service
public class WorkspaceMarkdownSnapshotService {
    /** 公开文章快照允许的最大原始字节数。 */
    public static final int MAX_SNAPSHOT_BYTES = 256_000;
    private static final String SHA_256 = "SHA-256";

    /**
     * 读取并校验当前工作区中的 Markdown 文件。
     *
     * @param workspaceRoot 已授权的工作区物理根目录
     * @param sourcePath 工作区相对路径
     * @param requestedTitle 用户指定标题，可为空
     * @return 不含物理路径的文章快照
     * @throws WorkspaceException 路径、文件类型或正文校验失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public WorkspaceArticleSnapshot snapshot(
            Path workspaceRoot, String sourcePath, String requestedTitle) {
        Path root = resolveRoot(workspaceRoot);
        Path relative = normalizeRelativePath(sourcePath);
        Path file = resolveFile(root, relative);
        byte[] bytes = readBounded(file);
        String content = decodeUtf8(bytes);
        rejectNul(content);
        return new WorkspaceArticleSnapshot(
                relative.toString(), resolveTitle(file, requestedTitle), content,
                sha256(bytes), bytes.length);
    }

    private Path resolveRoot(Path workspaceRoot) {
        if (workspaceRoot == null) throw pathInvalid();
        try {
            Path root = workspaceRoot.toRealPath();
            if (!Files.isDirectory(root)) throw pathInvalid();
            return root;
        } catch (IOException | SecurityException exception) {
            throw pathInvalid();
        }
    }

    private Path normalizeRelativePath(String sourcePath) {
        if (sourcePath == null || sourcePath.isBlank() || sourcePath.indexOf('\\') >= 0
                || isWindowsAbsolute(sourcePath.trim())) {
            throw pathInvalid();
        }
        try {
            Path relative = Path.of(sourcePath.trim()).normalize();
            if (relative.isAbsolute() || relative.getNameCount() == 0
                    || relative.iterator().next().toString().equals("..")) {
                throw pathInvalid();
            }
            for (Path part : relative) {
                if (part.toString().equals("..")) throw pathInvalid();
            }
            return relative;
        } catch (InvalidPathException exception) {
            throw pathInvalid();
        }
    }

    private boolean isWindowsAbsolute(String sourcePath) {
        return sourcePath.length() >= 3 && Character.isLetter(sourcePath.charAt(0))
                && sourcePath.charAt(1) == ':' && sourcePath.charAt(2) == '/';
    }

    private Path resolveFile(Path root, Path relative) {
        Path candidate = root.resolve(relative).normalize();
        if (!candidate.startsWith(root)) throw pathInvalid();
        try {
            Path realFile = candidate.toRealPath();
            if (!realFile.startsWith(root)) throw pathInvalid();
            if (!Files.isRegularFile(realFile) || !isMarkdown(realFile)) throw contentInvalid();
            return realFile;
        } catch (IOException | SecurityException exception) {
            throw contentInvalid();
        }
    }

    private byte[] readBounded(Path file) {
        try {
            if (Files.size(file) > MAX_SNAPSHOT_BYTES) throw contentInvalid();
            byte[] bytes = Files.readAllBytes(file);
            if (bytes.length > MAX_SNAPSHOT_BYTES) throw contentInvalid();
            return bytes;
        } catch (IOException | SecurityException exception) {
            throw contentInvalid();
        }
    }

    private String decodeUtf8(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException exception) {
            throw contentInvalid();
        }
    }

    private void rejectNul(String content) {
        if (content.indexOf('\0') >= 0) throw contentInvalid();
    }

    private boolean isMarkdown(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".md") || name.endsWith(".markdown");
    }

    private String resolveTitle(Path file, String requestedTitle) {
        if (requestedTitle != null && !requestedTitle.isBlank()) {
            String title = requestedTitle.trim();
            if (title.length() <= 255) return title;
            throw contentInvalid();
        }
        String name = file.getFileName().toString();
        int suffix = name.lastIndexOf('.');
        return suffix > 0 ? name.substring(0, suffix) : name;
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(SHA_256).digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }

    private WorkspaceException pathInvalid() {
        return new WorkspaceException(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);
    }

    private WorkspaceException contentInvalid() {
        return new WorkspaceException(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);
    }
}
