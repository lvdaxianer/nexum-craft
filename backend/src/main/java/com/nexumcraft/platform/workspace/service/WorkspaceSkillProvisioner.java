package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.stereotype.Service;

/** 将项目快照中的 Skill 包安全、幂等地下发到工作区。 */
@Service
public class WorkspaceSkillProvisioner {
    private final SkillFileStorage skillFileStorage;

    /** 创建工作区 Skill 下发器。 */
    public WorkspaceSkillProvisioner(SkillFileStorage skillFileStorage) {
        this.skillFileStorage = skillFileStorage;
    }

    /** 解压项目 Skill 包；重复调用会覆盖同版本文件。 */
    public List<ProvisionedSkill> provision(Path workspaceDirectory, List<SkillPackageRef> skills) {
        if (workspaceDirectory == null || skills == null || skills.isEmpty()) return List.of();
        Path workspace = workspaceDirectory.toAbsolutePath().normalize();
        Path targetRoot = workspace.resolve(".nexum").resolve("skills").normalize();
        List<ProvisionedSkill> provisioned = new ArrayList<>();
        for (SkillPackageRef skill : skills) {
            if (skill == null || skill.skillName() == null || skill.skillName().isBlank()
                    || skill.objectKey() == null || skill.objectKey().isBlank()) {
                throw failure();
            }
            String safeName = skill.skillName().replaceAll("[^a-zA-Z0-9._-]", "-");
            Path skillDir = targetRoot.resolve(safeName).normalize();
            if (!skillDir.startsWith(targetRoot)) throw failure();
            try (SkillFileDownload download = skillFileStorage.open(skill.objectKey());
                 ZipInputStream zip = new ZipInputStream(download.content())) {
                Files.createDirectories(skillDir);
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    Path target = skillDir.resolve(entry.getName()).normalize();
                    if (!target.startsWith(skillDir)) throw failure();
                    if (entry.isDirectory()) {
                        Files.createDirectories(target);
                    } else {
                        if (target.getParent() == null) throw failure();
                        Files.createDirectories(target.getParent());
                        Files.copy(zip, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                    zip.closeEntry();
                }
            } catch (ProjectException exception) {
                throw exception;
            } catch (Exception exception) {
                throw failure();
            }
            provisioned.add(new ProvisionedSkill(skill.skillName(), skillDir));
        }
        return List.copyOf(provisioned);
    }

    private ProjectException failure() {
        return new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
    }

    /** 项目 Skill 快照的安全下发引用。 */
    public record SkillPackageRef(String skillName, String objectKey) {
    }

    /**
     * 已解压到工作区、等待绑定到 Runtime Session 的 Skill。
     *
     * @param skillName Skill 名称
     * @param directory 已解压目录
     */
    public record ProvisionedSkill(String skillName, Path directory) {
    }
}
