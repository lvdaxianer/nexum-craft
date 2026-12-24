package com.nexumcraft.platform.project.material.service;

/** 项目资料下载响应的文件元数据和字节内容。 */
public record ProjectMaterialDownload(String filename, String contentType, byte[] content) {
    public ProjectMaterialDownload {
        content = content.clone();
    }
}
