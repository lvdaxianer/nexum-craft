package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 对 Skill ZIP 包执行有界的路径和内容校验。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillPackageValidator {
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
        if (input == null) {
            throw invalidPackage();
        }
        try (ZipInputStream zip = new ZipInputStream(
                new BoundedInputStream(input, maxArchiveBytes), StandardCharsets.UTF_8)) {
            validateEntries(zip);
        } catch (IOException exception) {
            throw invalidPackage();
        }
    }

    private void validateEntries(ZipInputStream zip) throws IOException {
        Set<String> names = new HashSet<>();
        boolean hasSkillMarkdown = false;
        long expandedBytes = 0L;
        int entryCount = 0;
        ZipEntry entry;
        while ((entry = zip.getNextEntry()) != null) {
            validateEntryName(entry.getName(), names);
            entryCount++;
            if (entryCount > maxEntryCount) {
                throw invalidPackage();
            }
            hasSkillMarkdown |= "SKILL.md".equals(entry.getName());
            expandedBytes = readEntry(zip, expandedBytes);
        }
        if (!hasSkillMarkdown) {
            throw invalidPackage();
        }
    }

    private long readEntry(ZipInputStream zip, long expandedBytes) throws IOException {
        byte[] buffer = new byte[4096];
        int read;
        while ((read = zip.read(buffer)) != -1) {
            expandedBytes += read;
            if (expandedBytes > maxExpandedBytes) {
                throw invalidPackage();
            }
        }
        return expandedBytes;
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

    private SkillDomainException invalidPackage() {
        return new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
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
