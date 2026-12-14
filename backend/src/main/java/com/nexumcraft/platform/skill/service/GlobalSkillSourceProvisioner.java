package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 将平台 Skill 包安全物化到 Runtime 可读的 Global Skill 目录。
 *
 * @author lvdaxianer@yeah.net
 */
@Service
public class GlobalSkillSourceProvisioner {
    private final SkillFileStorage storage;
    private final Path globalRoot;

    @Autowired
    public GlobalSkillSourceProvisioner(
            SkillFileStorage storage,
            @Value("${nexum.skill.global-root}") String globalRoot) {
        this.storage = storage;
        this.globalRoot = Path.of(globalRoot).toAbsolutePath().normalize();
    }

    /**
     * 创建测试可控根目录的 Skill 物化器。
     */
    GlobalSkillSourceProvisioner(SkillFileStorage storage, Path globalRoot) {
        this.storage = storage;
        this.globalRoot = globalRoot.toAbsolutePath().normalize();
    }

    /**
     * 将当前版本 ZIP 解压到确定性 Global Skill 目录并返回绝对路径。
     *
     * @param platformId 平台标识
     * @param skillId Skill 逻辑资源标识
     * @param version 当前资源版本
     * @param objectKey 对象存储 Key
     * @return Runtime 可读的绝对目录
     */
    public Path provision(String platformId, UUID skillId, long version, String objectKey) {
        Path target = targetDirectory(platformId, skillId, version);
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp-" + UUID.randomUUID());
        try {
            Files.createDirectories(temporary);
            extract(objectKey, temporary);
            Path sourceRoot = resolveSourceRoot(temporary);
            Path relativeSourceRoot = temporary.relativize(sourceRoot);
            replaceTarget(temporary, target);
            return target.resolve(relativeSourceRoot);
        } catch (ProjectException exception) {
            deleteQuietly(temporary);
            throw exception;
        } catch (Exception exception) {
            deleteQuietly(temporary);
            throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
        }
    }

    /**
     * 计算并校验当前版本的确定性目标目录。
     */
    private Path targetDirectory(String platformId, UUID skillId, long version) {
        if (platformId == null || platformId.isBlank() || skillId == null || version < 1) {
            throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
        }
        Path target = globalRoot.resolve(safe(platformId)).resolve(skillId.toString()).resolve("v" + version);
        if (!target.startsWith(globalRoot)) throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
        return target;
    }

    /**
     * 从 ZIP 流解压文件，并拒绝越过目标目录边界的条目。
     */
    private void extract(String objectKey, Path target) throws IOException {
        try (SkillFileDownload download = storage.open(objectKey);
             ZipInputStream zip = new ZipInputStream(download.content())) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                Path file = target.resolve(entry.getName()).normalize();
                if (!file.startsWith(target)) throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
                if (entry.isDirectory()) {
                    Files.createDirectories(file);
                } else {
                    if (file.getParent() == null) {
                        throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
                    }
                    Files.createDirectories(file.getParent());
                    Files.copy(zip, file, StandardCopyOption.REPLACE_EXISTING);
                }
                zip.closeEntry();
            }
        }
    }

    /**
     * 解析 Runtime 必须直接读取的 Skill 源目录，保留单目录包的原始层级。
     */
    private Path resolveSourceRoot(Path target) {
        if (Files.isRegularFile(target.resolve("SKILL.md"))) return target;
        try (var children = Files.list(target)) {
            List<Path> entries = children.toList();
            if (entries.size() == 1 && Files.isDirectory(entries.get(0))
                    && Files.isRegularFile(entries.get(0).resolve("SKILL.md"))) {
                return entries.get(0);
            }
        } catch (IOException exception) {
            throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
        }
        throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
    }

    /**
     * 使用临时目录替换目标目录，避免 Runtime 读取到半成品。
     */
    private void replaceTarget(Path temporary, Path target) throws IOException {
        if (Files.exists(target)) deleteTree(target);
        Files.createDirectories(target.getParent());
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * 删除单个受控目录及其内容。
     */
    private void deleteTree(Path directory) throws IOException {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    /**
     * 尝试清理临时目录，不覆盖原始失败原因。
     */
    private void deleteQuietly(Path directory) {
        try {
            deleteTree(directory);
        } catch (IOException ignored) {
            // 清理失败不覆盖原始 Skill 下发错误。
        }
    }

    /**
     * 将平台标识映射为安全的单级目录名。
     */
    private String safe(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "-");
    }
}
