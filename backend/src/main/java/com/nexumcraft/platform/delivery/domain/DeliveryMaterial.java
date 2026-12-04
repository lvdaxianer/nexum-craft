package com.nexumcraft.platform.delivery.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "delivery_materials")
public class DeliveryMaterial extends BasePlatformEntity {
    @Column(name = "workspace_id", nullable = false, length = 128)
    private String workspaceId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    protected DeliveryMaterial() {
    }

    public DeliveryMaterial(String platformId, String workspaceId, String title, String content) {
        super(platformId);
        this.workspaceId = workspaceId;
        this.title = title;
        this.content = content;
    }

    public void update(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public String getWorkspaceId() { return workspaceId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
}
