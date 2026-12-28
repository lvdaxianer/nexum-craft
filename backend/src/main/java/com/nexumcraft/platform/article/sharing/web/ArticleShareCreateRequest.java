package com.nexumcraft.platform.article.sharing.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 文章共享创建请求。 */
public record ArticleShareCreateRequest(
        @NotBlank @Size(max = 512) String sourcePath,
        @Size(max = 255) String title) {
}
