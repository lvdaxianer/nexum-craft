package com.nexumcraft.platform.article.sharing.service;

/** 匿名公开文件下载响应的服务层数据。 */
public record ArticleShareDownload(String fileName, String contentType, byte[] bytes) {
}
