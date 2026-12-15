package com.nexumcraft.platform.session.domain;

import java.util.List;
import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceTagsConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 不属于项目模式的快速会话临时工作区。 */
@Entity
@Table(name = "conversation_session_workspaces")
public class ConversationSessionWorkspace extends BasePlatformEntity {
    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "workspace_type", nullable = false, length = 32)
    private ProjectType type;

    @Column(nullable = false, length = 128)
    private String branch;

    @Column(name = "root_path", nullable = false, length = 1024)
    private String path;

    @Convert(converter = WorkspaceTagsConverter.class)
    @Column(nullable = false, length = 2000)
    private List<String> tags;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ConversationSessionWorkspaceStatus status;

    @Column(nullable = false)
    private boolean archived;

    @Version
    @Column(nullable = false)
    private Long version;

    protected ConversationSessionWorkspace() {
    }

    /**
     * 创建快速会话临时工作区。
     *
     * @param platformId 平台标识
     * @param ownerId 创建者标识
     * @param name 工作区名称
     * @param type 工作区类型
     * @param branch 工作区分支
     * @param path 服务端工作区路径
     * @param tags 工作区标签
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public ConversationSessionWorkspace(
            String platformId, UUID ownerId, String name, ProjectType type,
            String branch, String path, List<String> tags) {
        super(platformId);
        this.ownerId = ownerId;
        this.name = name;
        this.type = type;
        this.branch = branch;
        this.path = path;
        this.tags = List.copyOf(tags == null ? List.of() : tags);
        this.status = ConversationSessionWorkspaceStatus.READY;
        this.archived = false;
        this.version = 0L;
    }

    public UUID getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public ProjectType getType() { return type; }
    public String getBranch() { return branch; }
    public String getPath() { return path; }
    public List<String> getTags() { return tags; }
    public ConversationSessionWorkspaceStatus getStatus() { return status; }
    public Long getVersion() { return version; }
    public boolean isArchived() { return archived; }

    /**
     * 更新服务端生成的工作区路径。
     *
     * @param nextPath 规范化后的绝对路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public void assignPath(String nextPath) {
        this.path = nextPath;
    }
}
