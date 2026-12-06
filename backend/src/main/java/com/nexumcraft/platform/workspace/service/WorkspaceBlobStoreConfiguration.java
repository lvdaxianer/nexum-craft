package com.nexumcraft.platform.workspace.service;

import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import io.github.lvdaxianer.dinghai.filestorage.spring.FileStorageAutoConfiguration;
import io.github.lvdaxianer.dinghai.filestorage.spring.FileStorageProperties;
import io.github.lvdaxianer.dinghai.filestorage.spring.FileStorageProviderFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * 创建与 Skill bucket 隔离的 workspace-versions blob 存储通道。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Configuration
@EnableConfigurationProperties(WorkspaceVersionProperties.class)
public class WorkspaceBlobStoreConfiguration {
    /**
     * 创建不注册为通用 FileStorage 类型的 workspace blob 端口，避免污染 Skill 注入点。
     *
     * @param environment Spring 环境
     * @param providerFactories Dinghai provider 工厂
     * @return workspace blob 存储端口
     */
    @Bean
    public WorkspaceBlobStore workspaceBlobStore(
            Environment environment,
            ObjectProvider<FileStorageProviderFactory> providerFactories) {
        FileStorageProperties properties = Binder.get(environment)
                .bind("dinghai.file-storage.buckets.versions", Bindable.of(FileStorageProperties.class))
                .orElseThrow(() -> new IllegalStateException("workspace versions storage is required"));
        FileStorage fileStorage = new FileStorageAutoConfiguration().fileStorage(
                properties, environment, providerFactories);
        return new DinghaiWorkspaceBlobStore(fileStorage);
    }
}
