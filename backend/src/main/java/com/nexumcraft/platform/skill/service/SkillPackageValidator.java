package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import java.io.FilterInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 对 Skill ZIP 包执行有界的路径和内容校验。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillPackageValidator {
    private static final int ENTRY_BUFFER_BYTES = 4096;
    private static final int MAX_SKILL_MARKDOWN_BYTES = 1024 * 1024;
    private static final String SKILL_MARKDOWN_NAME = "SKILL.md";
    private static final Pattern WRAPPED_SKILL_MARKDOWN = Pattern.compile("[^/]+/SKILL\\.md");
    private final long maxArchiveBytes;
    private final int maxEntryCount;
    private final long maxExpandedBytes;

    /**
     * 创建 Skill ZIP 校验器。
     *
     * @param maxArchiveBytes 压缩包最大字节数
     * @param maxEntryCount 最大条目数
     * @param maxExpandedBytes 最大解压字节数
     */
    public SkillPackageValidator(long maxArchiveBytes, int maxEntryCount, long maxExpandedBytes) {
        if (maxArchiveBytes <= 0 || maxEntryCount <= 0 || maxExpandedBytes <= 0) {
            throw new IllegalArgumentException("skill package limits must be positive");
        }
        this.maxArchiveBytes = maxArchiveBytes;
        this.maxEntryCount = maxEntryCount;
        this.maxExpandedBytes = maxExpandedBytes;
    }

    /**
     * 校验 ZIP 包路径、条目数量、压缩包大小和解压大小。
     *
     * @param input ZIP 输入流
     */
    public void validate(InputStream input) {
        inspect(input, "skill.zip");
    }

    /**
     * 校验并解析 Skill ZIP 包的结构和元数据。
     *
     * @param input ZIP 输入流
     * @param originalFilename 上传文件名
     * @return 包结构和元数据摘要
     */
    public SkillPackageInspection inspect(InputStream input, String originalFilename) {
        if (input == null) {
            throw invalidPackage();
        }
        try (ZipInputStream zip = new ZipInputStream(
                new BoundedInputStream(input, maxArchiveBytes), StandardCharsets.UTF_8)) {
            return inspectEntries(zip, originalFilename);
        } catch (IOException exception) {
            throw invalidPackage();
        }
    }

    private SkillPackageInspection inspectEntries(ZipInputStream zip, String originalFilename)
            throws IOException {
        PackageScan scan = scanEntries(zip);
        validateLayout(scan);
        boolean flat = SKILL_MARKDOWN_NAME.equals(scan.skillMarkdownEntry());
        String packageName = flat ? packageNameFromFilename(originalFilename)
                : wrappedPackageName(scan.skillMarkdownEntry(), scan.topLevelSegments());
        return new SkillPackageInspection(
                packageName, scan.skillMarkdownEntry(), extractDescription(scan.skillMarkdownContent()));
    }

    private PackageScan scanEntries(ZipInputStream zip) throws IOException {
        EntryScan scan = new EntryScan(maxEntryCount);
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            scanEntry(zip, scan, entry);
        }
        return scan.result();
    }

    private void scanEntry(ZipInputStream zip, EntryScan scan, ZipEntry entry) throws IOException {
        validateEntryName(entry.getName(), scan.names());
        scan.incrementEntryCount();
        scan.recordLayout(entry);
        boolean isSkillMarkdown = !entry.isDirectory()
                && (SKILL_MARKDOWN_NAME.equals(entry.getName())
                || WRAPPED_SKILL_MARKDOWN.matcher(entry.getName()).matches());
        byte[] capture = isSkillMarkdown ? new byte[MAX_SKILL_MARKDOWN_BYTES] : null;
        EntryReadResult result = readEntry(zip, scan.expandedBytes(), capture);
        if (isSkillMarkdown && scan.skillMarkdownEntry() != null) {
            throw invalidPackage();
        }
        scan.update(result, isSkillMarkdown ? entry.getName() : null);
    }

    private void validateLayout(PackageScan scan) {
        if (scan.skillMarkdownEntry() == null) {
            throw invalidPackage();
        }
        boolean flat = SKILL_MARKDOWN_NAME.equals(scan.skillMarkdownEntry());
        if (!flat && scan.hasRootFile()) {
            throw invalidPackage();
        }
    }

    private EntryReadResult readEntry(ZipInputStream zip, long expandedBytes, byte[] capture)
            throws IOException {
        byte[] buffer = new byte[ENTRY_BUFFER_BYTES];
        ByteArrayOutputStream captured = capture == null
                ? null : new ByteArrayOutputStream(Math.min(capture.length, ENTRY_BUFFER_BYTES));
        int read;
        int capturedBytes = 0;
        while ((read = zip.read(buffer)) != -1) {
            expandedBytes += read;
            if (expandedBytes > maxExpandedBytes) {
                throw invalidPackage();
            }
            capturedBytes = captureBytes(captured, capture, buffer, read, capturedBytes);
        }
        return new EntryReadResult(expandedBytes,
                captured == null ? new byte[0] : captured.toByteArray());
    }

    private int captureBytes(ByteArrayOutputStream captured, byte[] capture, byte[] buffer,
                             int read, int capturedBytes) {
        if (captured == null || capturedBytes >= capture.length) {
            return capturedBytes;
        }
        int toCapture = Math.min(read, capture.length - capturedBytes);
        captured.write(buffer, 0, toCapture);
        return capturedBytes + toCapture;
    }

    private void validateEntryName(String name, Set<String> names) {
        if (name == null || name.isBlank() || name.startsWith("/") || name.startsWith("\\")
                || name.contains("\\") || name.matches("^[A-Za-z]:.*")
                || !names.add(name) || hasParentSegment(name)) {
            throw invalidPackage();
        }
    }

    private boolean hasParentSegment(String name) {
        for (String segment : name.split("/")) {
            if (segment.equals("..") || segment.equals(".")) {
                return true;
            }
        }
        return false;
    }

    private static String topLevelSegment(String name) {
        int separator = name.indexOf('/');
        return separator < 0 ? "" : name.substring(0, separator);
    }

    private String packageNameFromFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw invalidPackage();
        }
        String normalized = originalFilename.replace('\\', '/');
        int separator = normalized.lastIndexOf('/');
        String filename = separator < 0 ? normalized : normalized.substring(separator + 1);
        if (filename.isBlank()) {
            throw invalidPackage();
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        return lower.endsWith(".zip")
                ? filename.substring(0, filename.length() - 4)
                : filename;
    }

    private String wrappedPackageName(String skillEntry, Set<String> topLevelSegments) {
        if (!skillEntry.contains("/") || topLevelSegments.size() != 1) {
            throw invalidPackage();
        }
        String packageName = topLevelSegments.iterator().next();
        if (!skillEntry.equals(packageName + "/SKILL.md")) {
            throw invalidPackage();
        }
        return packageName;
    }

    private String extractDescription(byte[] content) {
        if (content == null || content.length == 0) {
            return "";
        }
        String markdown = new String(content, StandardCharsets.UTF_8);
        if (!markdown.startsWith("---")) {
            return "";
        }
        String frontmatter = frontmatter(markdown);
        if (frontmatter.isEmpty()) {
            return "";
        }
        for (String line : frontmatter.split("\\R")) {
            if (!line.startsWith("description:")) {
                continue;
            }
            String value = line.substring("description:".length()).trim();
            return unquote(value);
        }
        return "";
    }

    private String frontmatter(String markdown) {
        int frontmatterStart = markdown.indexOf('\n');
        if (frontmatterStart < 0) {
            return "";
        }
        int frontmatterEnd = markdown.indexOf("\n---", frontmatterStart + 1);
        return frontmatterEnd < 0 ? "" : markdown.substring(frontmatterStart + 1, frontmatterEnd);
    }

    private String unquote(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private SkillDomainException invalidPackage() {
        return new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
    }

    private record EntryReadResult(long expandedBytes, byte[] capturedContent) {
    }

    private record PackageScan(Set<String> topLevelSegments, boolean hasRootFile,
                                String skillMarkdownEntry, byte[] skillMarkdownContent) {
    }

    private static final class EntryScan {
        private final int maxEntryCount;
        private final Set<String> names;
        private final Set<String> topLevelSegments;
        private boolean hasRootFile;
        private String skillMarkdownEntry;
        private byte[] skillMarkdownContent;
        private long expandedBytes;
        private int entryCount;

        private EntryScan(int maxEntryCount) {
            this.maxEntryCount = maxEntryCount;
            this.names = new HashSet<>(maxEntryCount);
            this.topLevelSegments = new HashSet<>(maxEntryCount);
        }

        private void incrementEntryCount() {
            entryCount++;
            if (entryCount > maxEntryCount) {
                throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
            }
        }

        private void recordLayout(ZipEntry entry) {
            String topLevelSegment = topLevelSegment(entry.getName());
            if (!topLevelSegment.isBlank()) {
                topLevelSegments.add(topLevelSegment);
            } else if (!entry.isDirectory()) {
                hasRootFile = true;
            }
        }

        private void update(EntryReadResult result, String skillEntry) {
            expandedBytes = result.expandedBytes();
            if (skillEntry != null) {
                skillMarkdownEntry = skillEntry;
                skillMarkdownContent = result.capturedContent();
            }
        }

        private PackageScan result() {
            return new PackageScan(topLevelSegments, hasRootFile,
                    skillMarkdownEntry, skillMarkdownContent);
        }

        private Set<String> names() {
            return names;
        }

        private long expandedBytes() {
            return expandedBytes;
        }

        private String skillMarkdownEntry() {
            return skillMarkdownEntry;
        }
    }

    private static final class BoundedInputStream extends FilterInputStream {
        private final long maxBytes;
        private long bytesRead;

        private BoundedInputStream(InputStream input, long maxBytes) {
            super(input);
            this.maxBytes = maxBytes;
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value >= 0) {
                ensureWithinLimit(1L);
            }
            return value;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            int read = super.read(bytes, offset, length);
            if (read > 0) {
                ensureWithinLimit(read);
            }
            return read;
        }

        private void ensureWithinLimit(long additionalBytes) throws IOException {
            bytesRead += additionalBytes;
            if (bytesRead > maxBytes) {
                throw new IOException("skill package exceeds archive limit");
            }
        }
    }
}
