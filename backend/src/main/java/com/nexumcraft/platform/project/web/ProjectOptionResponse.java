package com.nexumcraft.platform.project.web;

import java.util.UUID;

/** 项目筛选器使用的轻量选项。 */
public record ProjectOptionResponse(UUID id, String name, boolean archived) {
}
