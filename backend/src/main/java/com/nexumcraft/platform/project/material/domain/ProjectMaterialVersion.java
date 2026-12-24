package com.nexumcraft.platform.project.material.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

/** 项目资料的不可变正文版本。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@Entity
@Table(name = "project_material_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_project_material_versions_number",
                columnNames = {"material_id", "version"})
})
public class ProjectMaterialVersion extends BasePlatformEntity {
    @Column(name = "material_id", nullable = false)
    private UUID materialId;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    protected ProjectMaterialVersion() {
        super();
    }

    private ProjectMaterialVersion(String platformId, UUID materialId, int version,
                                   String title, String content) {
        super(platformId);
        this.materialId = materialId;
        this.version = version;
        this.title = title;
        this.content = content;
    }

    /** 创建资料正文快照。 */
    public static ProjectMaterialVersion create(String platformId, UUID materialId, int version,
                                                String title, String content) {
        if (platformId == null || platformId.isBlank() || materialId == null || version < 1
                || title == null || title.isBlank() || content == null) {
            throw new IllegalArgumentException("资料版本参数无效");
        }
        return new ProjectMaterialVersion(platformId, materialId, version, title.trim(), content);
    }

    public UUID getMaterialId() { return materialId; }
    public int getVersion() { return version; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
}
