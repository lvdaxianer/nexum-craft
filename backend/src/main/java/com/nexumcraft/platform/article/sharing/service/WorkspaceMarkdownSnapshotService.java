package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * 在工作区边界内安全读取文件并生成不可变预览快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
@Service
public class WorkspaceMarkdownSnapshotService {
    /** 公开文章快照允许的最大原始字节数（20 MiB），兼顾 PDF/Office 二进制文档与普通文本。 */
    public static final int MAX_SNAPSHOT_BYTES = 20 * 1024 * 1024;
    private static final String SHA_256 = "SHA-256";

    /**
     * 读取并校验当前工作区中的任意安全文件。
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
        String contentType = contentType(file);
        String binaryKind = binaryPreviewKind(file, contentType);
        String previewKind;
        String contentEncoding;
        String content;
        if (binaryKind != null) {
            previewKind = binaryKind;
            contentEncoding = "BASE64";
            content = Base64.getEncoder().encodeToString(bytes);
        } else {
            String utf8 = decodeUtf8(bytes);
            if (utf8 != null) {
                previewKind = isMarkdown(file, contentType) ? "MARKDOWN" : "TEXT";
                contentEncoding = "UTF8";
                content = utf8;
            } else if (isUtf16Text(bytes)) {
                previewKind = isMarkdown(file, contentType) ? "MARKDOWN" : "TEXT";
                contentEncoding = "BASE64";
                content = Base64.getEncoder().encodeToString(bytes);
            } else {
                previewKind = "BINARY";
                contentEncoding = "BASE64";
                content = Base64.getEncoder().encodeToString(bytes);
            }
        }
        return new WorkspaceArticleSnapshot(
                relative.toString(), resolveTitle(file, requestedTitle), content,
                sha256(bytes), bytes.length, file.getFileName().toString(), contentType,
                previewKind, contentEncoding);
    }

    private Path resolveRoot(Path workspaceRoot) {
        if (workspaceRoot == null) throw workspaceUnavailable();
        try {
            Path root = workspaceRoot.toRealPath();
            if (!Files.isDirectory(root)) throw workspaceUnavailable();
            return root;
        } catch (IOException | SecurityException exception) {
            throw workspaceUnavailable();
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
            if (!Files.isRegularFile(realFile)) throw contentInvalid();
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
            String content = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            if (content.indexOf('\0') >= 0) return null;
            return content.startsWith("\uFEFF") ? content.substring(1) : content;
        } catch (CharacterCodingException exception) {
            return null;
        }
    }

    private boolean isUtf16Text(byte[] bytes) {
        if (bytes.length < 4) return false;
        boolean littleEndian = (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE;
        boolean bigEndian = (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF;
        if (!littleEndian && !bigEndian) return false;
        try {
            Charset charset = littleEndian ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16BE;
            String content = charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, 2, bytes.length - 2)).toString();
            return content.indexOf('\0') < 0;
        } catch (CharacterCodingException exception) {
            return false;
        }
    }

    private String contentType(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        String extension = extension(name);
        String known = switch (extension) {
            case "md", "markdown", "mdx" -> "text/markdown";
            case "txt", "properties", "log", "ini", "conf", "env", "gitignore", "gitattributes", "editorconfig" -> "text/plain";
            case "json" -> "application/json";
            case "yaml", "yml" -> "application/yaml";
            case "xml" -> "application/xml";
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "doc" -> "application/msword";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "xls" -> "application/vnd.ms-excel";
            case "csv" -> "text/csv";
            case "tsv" -> "text/tab-separated-values";
            default -> null;
        };
        if (known != null) return known;
        try {
            String detected = Files.probeContentType(file);
            return detected == null || detected.isBlank() ? "application/octet-stream" : detected;
        } catch (IOException | SecurityException exception) {
            return "application/octet-stream";
        }
    }

    private String binaryPreviewKind(Path file, String contentType) {
        String extension = extension(file.getFileName().toString().toLowerCase(Locale.ROOT));
        if ("pdf".equals(extension) || contentType.equals("application/pdf")) return "PDF";
        if ("docx".equals(extension) || contentType.endsWith("wordprocessingml.document")) return "DOCX";
        if (Set.of("xls", "xlsx").contains(extension) || contentType.contains("spreadsheet")
                || contentType.equals("application/vnd.ms-excel")) return "XLSX";
        if (contentType.startsWith("image/")) return "IMAGE";
        return null;
    }

    private boolean isMarkdown(Path file, String contentType) {
        String extension = extension(file.getFileName().toString().toLowerCase(Locale.ROOT));
        return Set.of("md", "markdown", "mdx").contains(extension)
                || contentType.equals("text/markdown");
    }

    private String extension(String name) {
        int index = name.lastIndexOf('.');
        return index >= 0 && index < name.length() - 1 ? name.substring(index + 1) : name;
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

    private WorkspaceException workspaceUnavailable() {
        return new WorkspaceException(ApiErrorCode.ARTICLE_SHARE_WORKSPACE_UNAVAILABLE);
    }

    private WorkspaceException contentInvalid() {
        return new WorkspaceException(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);
    }
}
