package com.nexumcraft.platform.project.material.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 项目范围内可编辑的 Markdown 资料。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@Entity
@Table(name = "project_materials")
public class ProjectMaterial extends BasePlatformEntity {
    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "content_type", length = 128)
    private String contentType;

    @Column(name = "file_size")
    private Long fileSize;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "binary_content")
    private byte[] binaryContent;

    @Column(name = "group_name", length = 128)
    private String groupName;

    @Column(name = "tags_json", nullable = false, columnDefinition = "TEXT")
    private String tagsJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProjectMaterialStatus status;

    @Column(name = "ai_searchable", nullable = false)
    private boolean aiSearchable;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected ProjectMaterial() {
        super();
    }

    private ProjectMaterial(String platformId, UUID projectId, String title, String content) {
        super(platformId);
        this.projectId = projectId;
        this.title = normalizeTitle(title);
        this.content = normalizeContent(content);
        this.tagsJson = "[]";
        this.status = ProjectMaterialStatus.ACTIVE;
        this.aiSearchable = true;
        this.currentVersion = 1;
        this.lockVersion = 0L;
    }

    /** 创建正常状态的项目资料。 */
    public static ProjectMaterial create(String platformId, UUID projectId, String title, String content) {
        if (platformId == null || platformId.isBlank() || projectId == null) {
            throw new IllegalArgumentException("项目资料归属参数无效");
        }
        return new ProjectMaterial(platformId, projectId, title, content);
    }

    /** 更新资料标题和正文并创建新的逻辑版本。 */
    public void update(String title, String content) {
        this.title = normalizeTitle(title);
        this.content = normalizeContent(content);
        this.currentVersion += 1;
    }

    /** 标记资料已废弃。 */
    public void deprecate() {
        status = ProjectMaterialStatus.DEPRECATED;
    }

    /** 恢复资料为正常状态。 */
    public void restore() {
        status = ProjectMaterialStatus.ACTIVE;
    }

    /** 设置资料分组。 */
    public void moveTo(String groupName) {
        this.groupName = normalizeGroupName(groupName);
    }

    /** 设置资料标签 JSON。 */
    public void setTagsJson(String tagsJson) {
        this.tagsJson = tagsJson == null || tagsJson.isBlank() ? "[]" : tagsJson;
    }

    /** 设置 AI 是否可以读取资料。 */
    public void setAiSearchable(boolean aiSearchable) {
        this.aiSearchable = aiSearchable;
    }

    /** 保存上传文件的原始元数据和内容。 */
    public void attachFile(String originalFilename, String contentType, byte[] binaryContent) {
        if (originalFilename == null || originalFilename.isBlank() || binaryContent == null) {
            throw new IllegalArgumentException("上传文件参数无效");
        }
        this.originalFilename = originalFilename.trim();
        this.contentType = contentType == null || contentType.isBlank()
                ? "application/octet-stream" : contentType.trim();
        this.fileSize = (long) binaryContent.length;
        this.binaryContent = binaryContent.clone();
    }

    /** 返回用于下载的资料字节，在线创建的 Markdown 按正文生成文件。 */
    public byte[] downloadContent() {
        return binaryContent == null || isTextAttachment()
                ? content.getBytes(java.nio.charset.StandardCharsets.UTF_8)
                : binaryContent.clone();
    }

    private boolean isTextAttachment() {
        return contentType != null && contentType.toLowerCase(java.util.Locale.ROOT).startsWith("text/")
                || originalFilename != null && (originalFilename.toLowerCase(java.util.Locale.ROOT).endsWith(".md")
                || originalFilename.toLowerCase(java.util.Locale.ROOT).endsWith(".markdown")
                || originalFilename.toLowerCase(java.util.Locale.ROOT).endsWith(".txt"));
    }

    private static String normalizeTitle(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 160) {
            throw new IllegalArgumentException("资料标题无效");
        }
        return value.trim();
    }

    private static String normalizeContent(String value) {
        if (value == null || value.length() > 200_000) {
            throw new IllegalArgumentException("资料正文无效");
        }
        return value;
    }

    private static String normalizeGroupName(String value) {
        if (value == null || value.isBlank()) return null;
        if (value.trim().length() > 128) throw new IllegalArgumentException("资料分组无效");
        return value.trim();
    }

    public UUID getProjectId() { return projectId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public Long getFileSize() { return fileSize; }
    public boolean isDownloadable() { return binaryContent != null || !content.isBlank(); }
    public String getGroupName() { return groupName; }
    public String getTagsJson() { return tagsJson; }
    public ProjectMaterialStatus getStatus() { return status; }
    public boolean isAiSearchable() { return aiSearchable; }
    public int getCurrentVersion() { return currentVersion; }
    public Long getLockVersion() { return lockVersion; }
}
