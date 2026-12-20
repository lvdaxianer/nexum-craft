package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.stereotype.Service;

/** 将个人 Skill 安全物化到与项目模板隔离的会话目录。 */
@Service
public class PersonalSkillWorkspaceProvisioner {
    private static final String PERSONAL_DIRECTORY = ".nexum/skills/personal";
    private final SkillFileStorage skillFileStorage;

    public PersonalSkillWorkspaceProvisioner(SkillFileStorage skillFileStorage) {
        this.skillFileStorage = skillFileStorage;
    }

    /** 将个人 Skill 包写入稳定的资源 ID 和版本目录。 */
    public List<ProvisionedPersonalSkill> provision(
            Path workspaceDirectory, List<PersonalSkillRef> skills) {
        Path root = personalRoot(workspaceDirectory);
        createDirectory(root);
        List<ProvisionedPersonalSkill> result = new ArrayList<>();
        for (PersonalSkillRef skill : skills == null ? List.<PersonalSkillRef>of() : skills) {
            result.add(provisionOne(root, skill));
        }
        return List.copyOf(result);
    }

    /** 同步成功后清理个人来源旧版本，绝不触碰项目模板目录。 */
    public void cleanupStale(Path workspaceDirectory, List<ProvisionedPersonalSkill> current) {
        Path root = personalRoot(workspaceDirectory);
        Set<Path> keep = current == null ? Set.of()
                : current.stream().map(skill -> skill.directory().toAbsolutePath().normalize())
                        .collect(java.util.stream.Collectors.toSet());
        try {
            if (!Files.exists(root)) return;
            try (var children = Files.list(root)) {
                children.forEach(child -> cleanupSkillDirectory(child, keep));
            }
        } catch (IOException | SecurityException exception) {
            throw failure();
        }
    }

    private ProvisionedPersonalSkill provisionOne(Path root, PersonalSkillRef skill) {
        validate(skill);
        Path target = root.resolve(skill.skillId().toString()).resolve("v" + skill.version()).normalize();
        if (!target.startsWith(root)) throw failure();
        Path staging = root.resolve(".staging-" + UUID.randomUUID()).normalize();
        try {
            createDirectory(staging);
            unzip(skill.objectKey(), staging);
            deleteTree(target);
            createDirectory(target.getParent());
            moveDirectory(staging, target);
            return new ProvisionedPersonalSkill(skill.skillName(), target);
        } catch (ProjectException exception) {
            deleteTree(staging);
            throw exception;
        } catch (Exception exception) {
            deleteTree(staging);
            throw failure();
        }
    }

    private void unzip(String objectKey, Path targetRoot) throws IOException {
        try (SkillFileDownload download = skillFileStorage.open(objectKey);
             ZipInputStream zip = new ZipInputStream(download.content())) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                Path relative = Path.of(entry.getName()).normalize();
                if (relative.isAbsolute() || relative.startsWith("..")) throw failure();
                Path target = targetRoot.resolve(relative).normalize();
                if (!target.startsWith(targetRoot)) throw failure();
                if (entry.isDirectory()) createDirectory(target);
                else writeEntry(zip, target);
                zip.closeEntry();
            }
        }
    }

    private void writeEntry(ZipInputStream zip, Path target) throws IOException {
        if (target.getParent() == null) throw failure();
        createDirectory(target.getParent());
        Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private void cleanupSkillDirectory(Path child, Set<Path> keep) {
        if (Files.isSymbolicLink(child)) throw failure();
        try (var versions = Files.list(child)) {
            versions.filter(version -> !keep.contains(version.toAbsolutePath().normalize()))
                    .forEach(this::deleteTree);
        } catch (IOException | SecurityException exception) {
            throw failure();
        }
        if (Files.isDirectory(child)) {
            try (var remaining = Files.list(child)) {
                if (remaining.findAny().isEmpty()) deleteTree(child);
            } catch (IOException | SecurityException exception) {
                throw failure();
            }
        }
    }

    private void validate(PersonalSkillRef skill) {
        if (skill == null || skill.skillId() == null || skill.skillName() == null
                || skill.skillName().isBlank() || skill.version() < 1
                || skill.objectKey() == null || skill.objectKey().isBlank()) {
            throw failure();
        }
    }

    private Path personalRoot(Path workspaceDirectory) {
        if (workspaceDirectory == null) throw failure();
        Path workspace = workspaceDirectory.toAbsolutePath().normalize();
        if (Files.isSymbolicLink(workspace)) throw failure();
        return workspace.resolve(PERSONAL_DIRECTORY).normalize();
    }

    private void createDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException | SecurityException exception) {
            throw failure();
        }
    }

    private void moveDirectory(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void deleteTree(Path path) {
        if (path == null || !Files.exists(path)) return;
        if (Files.isSymbolicLink(path)) throw failure();
        try (var paths = Files.walk(path)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(this::deletePath);
        } catch (IOException | SecurityException exception) {
            throw failure();
        }
    }

    private void deletePath(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw failure();
        }
    }

    private ProjectException failure() {
        return new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
    }

    public record PersonalSkillRef(UUID skillId, String skillName, long version, String objectKey) {
    }

    public record ProvisionedPersonalSkill(String name, Path directory) {
    }
}
