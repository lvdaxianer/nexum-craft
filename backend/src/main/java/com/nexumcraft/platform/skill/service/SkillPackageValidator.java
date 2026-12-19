package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 对 Skill ZIP 包执行有界的路径、内容和多包结构校验。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillPackageValidator {
    private static final int ENTRY_BUFFER_BYTES = 4096;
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

    /** 校验 ZIP 包。 */
    public void validate(InputStream input) {
        inspect(input, "skill.zip");
    }

    /**
     * 校验并解析 Skill ZIP 包。
     *
     * @param input ZIP 输入流
     * @param originalFilename 上传文件名
     * @return 一个或多个独立 Skill 摘要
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
        if (scan.skillMarkdownEntry() != null) {
            return flatInspection(scan, originalFilename);
        }
        return wrappedInspection(scan);
    }

    private SkillPackageInspection flatInspection(PackageScan scan, String originalFilename) {
        String packageName = packageNameFromFilename(originalFilename);
        String description = extractDescription(scan.entry(SKILL_MARKDOWN_NAME).content());
        List<SkillPackageEntry> entries = scan.entries().stream()
                .map(entry -> new SkillPackageEntry(entry.name(), entry.directory(), entry.content()))
                .toList();
        return new SkillPackageInspection(List.of(new SkillPackage(
                packageName, description, entries)));
    }

    private SkillPackageInspection wrappedInspection(PackageScan scan) {
        List<SkillPackage> packages = new ArrayList<>();
        for (String topLevel : scan.topLevelSegments()) {
            String markdownPath = topLevel + "/" + SKILL_MARKDOWN_NAME;
            ZipEntryData markdown = scan.entry(markdownPath);
            if (markdown == null || markdown.directory()) {
                throw invalidPackage();
            }
            List<SkillPackageEntry> entries = scan.entries().stream()
                    .filter(entry -> entry.name().equals(topLevel)
                            || entry.name().startsWith(topLevel + "/"))
                    .map(entry -> relativeEntry(topLevel, entry))
                    .toList();
            packages.add(new SkillPackage(topLevel,
                    extractDescription(markdown.content()), entries, markdownPath));
        }
        return new SkillPackageInspection(packages);
    }

    private SkillPackageEntry relativeEntry(String topLevel, ZipEntryData entry) {
        String prefix = topLevel + "/";
        String relative = entry.name().equals(topLevel)
                ? ""
                : entry.name().substring(prefix.length());
        return new SkillPackageEntry(relative, entry.directory(), entry.content());
    }

    private PackageScan scanEntries(ZipInputStream zip) throws IOException {
        EntryScan scan = new EntryScan(maxEntryCount, maxExpandedBytes);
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
        byte[] content = readEntry(zip, scan, entry.isDirectory());
        scan.add(new ZipEntryData(entry.getName(), entry.isDirectory(), content));
    }

    private byte[] readEntry(ZipInputStream zip, EntryScan scan, boolean directory)
            throws IOException {
        if (directory) {
            return new byte[0];
        }
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        byte[] buffer = new byte[ENTRY_BUFFER_BYTES];
        int read;
        while ((read = zip.read(buffer)) != -1) {
            scan.addExpandedBytes(read);
            content.write(buffer, 0, read);
        }
        return content.toByteArray();
    }

    private void validateLayout(PackageScan scan) {
        if (scan.skillMarkdownEntry() != null) {
            boolean hasWrappedMarkdown = scan.entries().stream()
                    .anyMatch(entry -> !entry.directory()
                            && WRAPPED_SKILL_MARKDOWN.matcher(entry.name()).matches());
            if (hasWrappedMarkdown) {
                throw invalidPackage();
            }
            return;
        }
        if (scan.hasRootFile() || scan.topLevelSegments().isEmpty()) {
            throw invalidPackage();
        }
        for (String topLevel : scan.topLevelSegments()) {
            String markdownPath = topLevel + "/" + SKILL_MARKDOWN_NAME;
            if (scan.entry(markdownPath) == null) {
                throw invalidPackage();
            }
        }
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
                ? filename.substring(0, filename.length() - 4) : filename;
    }

    private String extractDescription(byte[] content) {
        if (content == null || content.length == 0) {
            return "";
        }
        String markdown = new String(content, StandardCharsets.UTF_8);
        if (!markdown.startsWith("---")) {
            return "";
        }
        int start = markdown.indexOf('\n');
        int end = start < 0 ? -1 : markdown.indexOf("\n---", start + 1);
        if (end < 0) {
            return "";
        }
        for (String line : markdown.substring(start + 1, end).split("\\R")) {
            if (line.startsWith("description:")) {
                return unquote(line.substring("description:".length()).trim());
            }
        }
        return "";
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

    private record ZipEntryData(String name, boolean directory, byte[] content) {
    }

    private record PackageScan(List<ZipEntryData> entries, Set<String> topLevelSegments,
                               boolean hasRootFile, String skillMarkdownEntry) {
        private ZipEntryData entry(String name) {
            return entries.stream().filter(item -> item.name().equals(name)).findFirst().orElse(null);
        }
    }

    private static final class EntryScan {
        private final int maxEntryCount;
        private final long maxExpandedBytes;
        private final Set<String> names = new HashSet<>();
        private final Set<String> topLevelSegments = new LinkedHashSet<>();
        private final List<ZipEntryData> entries = new ArrayList<>();
        private boolean hasRootFile;
        private String skillMarkdownEntry;
        private long expandedBytes;
        private int entryCount;

        private EntryScan(int maxEntryCount, long maxExpandedBytes) {
            this.maxEntryCount = maxEntryCount;
            this.maxExpandedBytes = maxExpandedBytes;
        }

        private void incrementEntryCount() {
            entryCount++;
            if (entryCount > maxEntryCount) {
                throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
            }
        }

        private void recordLayout(ZipEntry entry) {
            String topLevel = topLevelSegment(entry.getName());
            if (!topLevel.isBlank()) {
                topLevelSegments.add(topLevel);
            } else if (!entry.isDirectory()) {
                hasRootFile = true;
            }
            if (!entry.isDirectory() && SKILL_MARKDOWN_NAME.equals(entry.getName())) {
                skillMarkdownEntry = entry.getName();
            }
        }

        private void add(ZipEntryData entry) {
            entries.add(entry);
        }

        private void addExpandedBytes(long bytes) {
            expandedBytes += bytes;
            if (expandedBytes > maxExpandedBytes) {
                throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
            }
        }

        private PackageScan result() {
            return new PackageScan(List.copyOf(entries),
                    Collections.unmodifiableSet(new LinkedHashSet<>(topLevelSegments)),
                    hasRootFile, skillMarkdownEntry);
        }

        private Set<String> names() {
            return names;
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
