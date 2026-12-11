package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersion;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersionSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionSkillRepository;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateVersionDetailResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateVersionSkillResponse;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateVersionSummaryResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 场景模板版本发布与只读查询服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Service
public class ScenarioTemplateVersionService {
    private static final int FIRST_TEMPLATE_VERSION = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int HASH_FIXED_PARTS = 6;

    private final ScenarioTemplateSkillRepository templateSkillRepository;
    private final ScenarioTemplateVersionRepository versionRepository;
    private final ScenarioTemplateVersionSkillRepository versionSkillRepository;
    private final PromptVersionRepository promptVersionRepository;

    /**
     * 创建场景模板版本服务。
     *
     * @param repositories 场景模板仓储集合
     * @param sources 场景模板源资源仓储集合
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateVersionService(ScenarioTemplateRepositories repositories,
                                          ScenarioTemplateSourceRepositories sources) {
        this.templateSkillRepository = repositories.templateSkillRepository();
        this.versionRepository = repositories.versionRepository();
        this.versionSkillRepository = repositories.versionSkillRepository();
        this.promptVersionRepository = sources.promptVersionRepository();
    }

    /**
     * 发布当前草稿并固化不可变版本；相同摘要发布保持幂等。
     *
     * @param template 已锁定的模板聚合
     * @param publisher 发布人
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public void publish(ScenarioTemplate template, String publisher) {
        List<ScenarioTemplateSkill> skills = templateSkillRepository
                .findByTemplateIdOrderBySortOrderAscIdAsc(template.getId());
        String contentHash = contentHash(template, skills);
        ScenarioTemplateVersion latest = versionRepository
                .findTopByPlatformIdAndTemplateIdOrderByVersionDesc(template.getPlatformId(), template.getId())
                .orElse(null);
        if (latest != null && latest.getContentHash().equals(contentHash)) return;
        int nextVersion = latest == null ? FIRST_TEMPLATE_VERSION : latest.getVersion() + 1;
        ScenarioTemplateVersion version = saveVersion(template, contentHash, nextVersion, publisher);
        versionSkillRepository.saveAll(versionSkills(version.getId(), skills));
        versionSkillRepository.flush();
        template.markPublishedVersion(nextVersion);
    }

    /**
     * 分页查询模板版本历史。
     *
     * @param platformId 平台标识
     * @param template 模板聚合
     * @param page 页码
     * @param pageSize 页大小
     * @return 版本列表分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    @Transactional(readOnly = true)
    public PageResponse<ScenarioTemplateVersionSummaryResponse> list(
            String platformId, ScenarioTemplate template, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), MAX_PAGE_SIZE);
        Page<ScenarioTemplateVersion> versions = versionRepository
                .findByPlatformIdAndTemplateIdOrderByVersionDesc(platformId, template.getId(),
                        PageRequest.of(safePage - 1, safeSize));
        Map<UUID, Integer> skillCounts = skillCounts(versions.getContent());
        Map<UUID, Integer> promptVersions = promptVersions(versions.getContent());
        List<ScenarioTemplateVersionSummaryResponse> items = versions.getContent().stream()
                .map(version -> summary(version, template.getPublishedVersion(),
                        promptVersions.getOrDefault(version.getPromptVersionId(), 0),
                        skillCounts.getOrDefault(version.getId(), 0))).toList();
        return PageResponse.of(items, safePage, safeSize, versions.getTotalElements());
    }

    /**
     * 查询指定模板版本的只读详情。
     *
     * @param platformId 平台标识
     * @param template 模板聚合
     * @param version 版本号
     * @return 版本详情
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    @Transactional(readOnly = true)
    public ScenarioTemplateVersionDetailResponse get(
            String platformId, ScenarioTemplate template, int version) {
        ScenarioTemplateVersion snapshot = versionRepository
                .findByPlatformIdAndTemplateIdAndVersion(platformId, template.getId(), version)
                .orElseThrow(() -> new ScenarioTemplateDomainException(
                        com.nexumcraft.platform.common.api.ApiErrorCode.TEMPLATE_NOT_FOUND));
        List<ScenarioTemplateVersionSkillResponse> skills = versionSkillRepository
                .findByVersionIdOrderBySortOrderAscIdAsc(snapshot.getId()).stream()
                .map(ScenarioTemplateVersionSkillResponse::from).toList();
        return detail(snapshot, skills, template.getPublishedVersion());
    }

    /** 保存版本快照并返回带主键的实体。 */
    private ScenarioTemplateVersion saveVersion(ScenarioTemplate template, String contentHash,
                                                int version, String publisher) {
        Instant publishedAt = Instant.now();
        return versionRepository.saveAndFlush(new ScenarioTemplateVersion(
                new ScenarioTemplateVersion.Snapshot(template.getPlatformId(), template.getId(), version,
                        template.getName(), template.getIcon(), template.getDescription(), template.getPromptId(),
                        template.getPromptVersionId(), template.getPromptSnapshot(), contentHash, publisher,
                        publishedAt)));
    }

    /** 创建版本内的 Skill 快照集合。 */
    private List<ScenarioTemplateVersionSkill> versionSkills(UUID versionId,
                                                              List<ScenarioTemplateSkill> skills) {
        return skills.stream().map(skill -> new ScenarioTemplateVersionSkill(
                new ScenarioTemplateVersionSkill.Snapshot(versionId, skill.getSkillId(),
                        skill.getSkillVersion(), skill.getSkillName(), skill.getObjectKey(), skill.getSortOrder())))
                .toList();
    }

    /** 计算模板草稿和 Skill 组合的稳定摘要。 */
    private String contentHash(ScenarioTemplate template, List<ScenarioTemplateSkill> skills) {
        List<String> parts = new ArrayList<>(HASH_FIXED_PARTS + skills.size());
        parts.add(template.getName());
        parts.add(template.getIcon());
        parts.add(template.getDescription());
        parts.add(template.getPromptId().toString());
        parts.add(template.getPromptVersionId().toString());
        parts.add(template.getPromptSnapshot());
        parts.addAll(skills.stream().map(this::skillDigest).toList());
        return sha256(String.join("\n", parts));
    }

    /** 计算 UTF-8 字符串的 SHA-256 十六进制摘要。 */
    private String sha256(String payload) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) hex.append(String.format("%02x", value));
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 算法不可用", exception);
        }
    }

    /** 生成单个 Skill 快照的摘要片段。 */
    private String skillDigest(ScenarioTemplateSkill skill) {
        return String.join("|", skill.getSkillId().toString(), Long.toString(skill.getSkillVersion()),
                skill.getSkillName(), skill.getObjectKey(), Integer.toString(skill.getSortOrder()));
    }

    /** 统计版本列表中的 Skill 数量，避免循环内逐条查询数据库。 */
    private Map<UUID, Integer> skillCounts(List<ScenarioTemplateVersion> versions) {
        List<UUID> ids = versions.stream().map(ScenarioTemplateVersion::getId).toList();
        if (ids.isEmpty()) return Map.of();
        return versionSkillRepository.findByVersionIdInOrderByVersionIdAscSortOrderAscIdAsc(ids).stream()
                .collect(Collectors.groupingBy(ScenarioTemplateVersionSkill::getVersionId,
                        Collectors.collectingAndThen(Collectors.counting(), Long::intValue)));
    }

    /** 批量读取版本引用的 Prompt 版本号。 */
    private Map<UUID, Integer> promptVersions(List<ScenarioTemplateVersion> versions) {
        List<UUID> ids = versions.stream().map(ScenarioTemplateVersion::getPromptVersionId).toList();
        return promptVersionRepository.findAllById(ids).stream().collect(Collectors.toMap(
                PromptVersion::getId, PromptVersion::getVersion));
    }

    /** 创建版本历史列表项。 */
    private ScenarioTemplateVersionSummaryResponse summary(ScenarioTemplateVersion version,
                                                            int currentVersion,
                                                            int promptVersion,
                                                            int skillCount) {
        return new ScenarioTemplateVersionSummaryResponse(version.getVersion(), version.getName(),
                promptVersion, skillCount, version.getContentHash(), version.getPublishedBy(),
                version.getPublishedAt(), version.getVersion() == currentVersion);
    }

    /** 创建版本详情响应。 */
    private ScenarioTemplateVersionDetailResponse detail(ScenarioTemplateVersion version,
                                                         List<ScenarioTemplateVersionSkillResponse> skills,
                                                         int currentVersion) {
        return new ScenarioTemplateVersionDetailResponse(version.getVersion(), version.getName(),
                version.getIcon(), version.getDescription(), version.getPromptId(),
                version.getPromptVersionId(), version.getPromptContent(), skills, version.getContentHash(),
                version.getPublishedBy(), version.getPublishedAt(), version.getVersion() == currentVersion);
    }
}
