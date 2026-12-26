package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * 统一执行个人 Skill 的指纹判断、物化、Runtime 对账和目录清理。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Service
public class PersonalSkillRuntimeSynchronizer {
    private final PersonalSkillLibraryService libraryService;
    private final PersonalSkillFingerprintService fingerprintService;
    private final PersonalSkillWorkspaceProvisioner provisioner;
    private final NexumSkillGateway gateway;

    public PersonalSkillRuntimeSynchronizer(
            PersonalSkillLibraryService libraryService,
            PersonalSkillFingerprintService fingerprintService,
            PersonalSkillWorkspaceProvisioner provisioner,
            NexumSkillGateway gateway) {
        this.libraryService = libraryService;
        this.fingerprintService = fingerprintService;
        this.provisioner = provisioner;
        this.gateway = gateway;
    }

    /**
     * 在个人集合变化时完成受控 Runtime 对账，并返回待持久化的快照。
     *
     * @param target 同步目标和已持久化快照
     * @return 本次同步得到的指纹、名称快照和变更标记
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SyncResult synchronize(SyncTarget target) {
        List<SkillResource> resources = libraryService.list(
                target.actor().platformId(), target.actor().id());
        String fingerprint = fingerprintService.calculate(resources);
        if (Objects.equals(target.storedFingerprint(), fingerprint)) {
            return new SyncResult(fingerprint, target.previousSkillNames(), false,
                    target.skillVersion());
        }
        return synchronizeChanged(target, resources, fingerprint);
    }

    /** 使用短读事务 materialize 的资源快照执行事务外对账；版本变化时不再重复依赖 fingerprint 短路。 */
    public SyncResult synchronize(SyncTarget target, List<SkillResource> resources) {
        String fingerprint = fingerprintService.calculate(resources);
        return synchronizeChanged(target, resources, fingerprint);
    }

    private SyncResult synchronizeChanged(
            SyncTarget target, List<SkillResource> resources, String fingerprint) {
        List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> provisioned =
                provision(resources, target.workspaceDirectory());
        replaceRuntimeSkills(target, provisioned);
        provisioner.cleanupStale(target.workspaceDirectory(), provisioned);
        return new SyncResult(fingerprint, skillNames(provisioned), true, target.skillVersion());
    }

    /**
     * 将个人 Skill 资源转换为受控工作区目录。
     *
     * @param resources 当前用户的个人 Skill 资源
     * @param workspaceDirectory 受控工作区目录
     * @return 已物化的 Skill 目录
     */
    private List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> provision(
            List<SkillResource> resources, Path workspaceDirectory) {
        List<PersonalSkillWorkspaceProvisioner.PersonalSkillRef> refs = resources.stream()
                .map(resource -> new PersonalSkillWorkspaceProvisioner.PersonalSkillRef(
                        resource.getId(), resource.getName(), resource.getVersion(), resource.getObjectKey()))
                .toList();
        return provisioner.provision(workspaceDirectory, refs);
    }

    /**
     * 用完整个人 Skill 集合替换 Runtime 中旧的个人来源。
     *
     * @param target 同步目标和旧名称快照
     * @param provisioned 已物化的 Skill 目录
     */
    private void replaceRuntimeSkills(
            SyncTarget target, List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> provisioned) {
        List<NexumSkillGateway.SessionSkillSource> sources = provisioned.stream()
                .map(skill -> new NexumSkillGateway.SessionSkillSource(skill.name(), skill.directory()))
                .toList();
        gateway.replacePersonalSessionSkills(target.runtimeSessionId(), target.previousSkillNames(), sources);
    }

    /**
     * 提取去重后的个人 Skill 名称快照。
     *
     * @param provisioned 已物化的 Skill 目录
     * @return 去重后的 Skill 名称
     */
    private List<String> skillNames(
            List<PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill> provisioned) {
        return provisioned.stream().map(PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill::name)
                .distinct().toList();
    }

    public record SyncTarget(
            AuthenticatedUser actor,
            String runtimeSessionId,
            String storedFingerprint,
            List<String> previousSkillNames,
            Path workspaceDirectory,
            Long skillVersion) {
        public SyncTarget(
                AuthenticatedUser actor,
                String runtimeSessionId,
                String storedFingerprint,
                List<String> previousSkillNames,
                Path workspaceDirectory) {
            this(actor, runtimeSessionId, storedFingerprint, previousSkillNames,
                    workspaceDirectory, null);
        }
    }

    public record SyncResult(
            String fingerprint, List<String> skillNames, boolean changed, Long skillVersion) {
        public SyncResult(String fingerprint, List<String> skillNames, boolean changed) {
            this(fingerprint, skillNames, changed, null);
        }
    }
}
