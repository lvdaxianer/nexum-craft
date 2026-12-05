package com.nexumcraft.platform.settings.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 持久化的平台运行设置。 */
@Entity
@Table(name = "platform_settings")
public class PlatformSetting extends BasePlatformEntity {
    @Column(name = "root_directory", nullable = false, length = 1024)
    private String rootDirectory;

    @Column(nullable = false, length = 16)
    private String runtime;

    @Column(name = "cpu_quota", nullable = false)
    private Integer cpuQuota;

    @Column(name = "memory_quota", nullable = false)
    private Integer memoryQuota;

    @Column(name = "storage_quota", nullable = false)
    private Integer storageQuota;

    protected PlatformSetting() {
    }

    public PlatformSetting(
            String platformId,
            String rootDirectory,
            String runtime,
            Integer cpuQuota,
            Integer memoryQuota,
            Integer storageQuota) {
        super(platformId);
        update(rootDirectory, runtime, cpuQuota, memoryQuota, storageQuota);
    }

    public void update(
            String rootDirectory,
            String runtime,
            Integer cpuQuota,
            Integer memoryQuota,
            Integer storageQuota) {
        this.rootDirectory = rootDirectory;
        this.runtime = runtime;
        this.cpuQuota = cpuQuota;
        this.memoryQuota = memoryQuota;
        this.storageQuota = storageQuota;
    }

    public String getRootDirectory() {
        return rootDirectory;
    }

    public String getRuntime() {
        return runtime;
    }

    public Integer getCpuQuota() {
        return cpuQuota;
    }

    public Integer getMemoryQuota() {
        return memoryQuota;
    }

    public Integer getStorageQuota() {
        return storageQuota;
    }
}
