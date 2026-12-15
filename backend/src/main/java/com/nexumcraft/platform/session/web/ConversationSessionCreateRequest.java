package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.project.domain.ProjectType;
import jakarta.validation.constraints.Size;

/** 快速会话创建时允许用户提供的临时工作区资料。 */
public record ConversationSessionCreateRequest(
        @Size(max = 128) String name,
        ProjectType type,
        @Size(max = 128) String branch,
        @Size(max = 10000) String sessionPrompt) {
    public ConversationSessionCreateRequest(String name, ProjectType type, String branch) {
        this(name, type, branch, null);
    }

    public ConversationSessionCreateRequest {
        name = name == null || name.isBlank() ? "快速会话工作区" : name.trim();
        type = type == null ? ProjectType.BLANK : type;
        branch = branch == null || branch.isBlank() ? "main" : branch.trim();
        sessionPrompt = sessionPrompt == null || sessionPrompt.isBlank()
                ? null : sessionPrompt.trim();
    }
}
