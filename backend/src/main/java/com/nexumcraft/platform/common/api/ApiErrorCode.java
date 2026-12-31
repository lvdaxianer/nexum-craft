package com.nexumcraft.platform.common.api;

import org.springframework.http.HttpStatus;

/**
 * 平台统一错误码注册表。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public enum ApiErrorCode {
    /** 请求参数不符合服务端契约。 */
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "参数校验失败"),
    /** 请求媒体类型不受支持。 */
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "不支持的媒体类型"),
    /** 请求方法不受支持。 */
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "不支持的请求方法"),
    /** 请求资源不存在。 */
    NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "资源不存在"),
    /** 请求缺少有效身份。 */
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "未认证"),
    /** 当前身份没有操作权限。 */
    FORBIDDEN(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权限"),
    /** 用户名或密码校验失败。 */
    AUTHENTICATION_FAILED(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_FAILED", "用户名或密码错误"),
    /** 验证码缺失、错误、过期或已消费。 */
    CAPTCHA_INVALID(HttpStatus.BAD_REQUEST, "CAPTCHA_INVALID", "验证码无效"),
    /** 密码不符合平台安全策略。 */
    PASSWORD_POLICY_VIOLATION(HttpStatus.BAD_REQUEST, "PASSWORD_POLICY_VIOLATION", "密码不符合安全策略"),
    /** 密码没有按应用层加密协议提交。 */
    PASSWORD_ENCRYPTION_REQUIRED(HttpStatus.BAD_REQUEST,
            "PASSWORD_ENCRYPTION_REQUIRED", "密码必须使用安全加密方式提交"),
    /** 密码加密载荷无法安全解密或校验。 */
    PASSWORD_ENCRYPTION_INVALID(HttpStatus.BAD_REQUEST,
            "PASSWORD_ENCRYPTION_INVALID", "密码加密数据无效"),
    /** 密码加密载荷已经超出允许时间窗口。 */
    PASSWORD_ENCRYPTION_EXPIRED(HttpStatus.BAD_REQUEST,
            "PASSWORD_ENCRYPTION_EXPIRED", "密码加密数据已过期"),
    /** 密码加密载荷的 nonce 已经被使用。 */
    PASSWORD_ENCRYPTION_REPLAYED(HttpStatus.CONFLICT,
            "PASSWORD_ENCRYPTION_REPLAYED", "密码加密数据已被使用"),
    /** 用户已被管理员禁用。 */
    ACCOUNT_DISABLED(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号不可用"),
    /** 会话缺失、过期或已撤销。 */
    SESSION_INVALID(HttpStatus.UNAUTHORIZED, "SESSION_INVALID", "会话无效"),
    /** 请求与当前资源状态冲突。 */
    CONFLICT(HttpStatus.CONFLICT, "CONFLICT", "请求冲突"),
    /** 组织资源仍有关联成员或子资源，不允许删除。 */
    ORGANIZATION_DELETE_BLOCKED(HttpStatus.CONFLICT,
            "ORGANIZATION_DELETE_BLOCKED", "组织资源仍有关联数据，无法删除"),
    /** 内置角色不可删除。 */
    ORGANIZATION_BUILT_IN_PROTECTED(HttpStatus.CONFLICT,
            "ORGANIZATION_BUILT_IN_PROTECTED", "内置角色不可删除"),
    /** 内置角色及其权限不可修改。 */
    ORGANIZATION_BUILT_IN_IMMUTABLE(HttpStatus.CONFLICT,
            "ORGANIZATION_BUILT_IN_IMMUTABLE", "内置角色及其权限不可修改"),
    /** 交付资源不存在。 */
    DELIVERY_NOT_FOUND(HttpStatus.NOT_FOUND, "DELIVERY_NOT_FOUND", "交付资源不存在"),
    /** 交付状态不允许当前操作。 */
    DELIVERY_INVALID_STATE(HttpStatus.CONFLICT, "DELIVERY_INVALID_STATE", "交付状态不允许当前操作"),
    /** 交付版本已发生变化。 */
    DELIVERY_VERSION_CONFLICT(HttpStatus.CONFLICT, "DELIVERY_VERSION_CONFLICT", "交付版本已发生变化"),
    /** 交付执行失败。 */
    DELIVERY_EXECUTION_FAILED(HttpStatus.BAD_REQUEST, "DELIVERY_EXECUTION_FAILED", "交付执行失败"),
    /** Nexum Runtime 不可用或返回了不可解析的响应。 */
    DELIVERY_NEXUM_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "DELIVERY_NEXUM_UNAVAILABLE", "Nexum Runtime 暂不可用"),
    /** 模型连接探测未通过。 */
    MODEL_PROBE_FAILED(HttpStatus.BAD_REQUEST, "MODEL_PROBE_FAILED", "模型探测失败"),
    /** 项目绑定的模型不满足存在、启用或类型约束。 */
    PROJECT_MODEL_INVALID(HttpStatus.BAD_REQUEST, "PROJECT_MODEL_INVALID", "项目模型绑定无效"),
    /** 项目 Git 仓库配置缺少有效来源、分支或目录名。 */
    PROJECT_REPOSITORY_INVALID(HttpStatus.BAD_REQUEST,
            "PROJECT_REPOSITORY_INVALID", "项目 Git 仓库配置无效"),
    /** 项目 Git 仓库来源或目标目录发生重复冲突。 */
    PROJECT_REPOSITORY_CONFLICT(HttpStatus.CONFLICT,
            "PROJECT_REPOSITORY_CONFLICT", "项目 Git 仓库来源或目录重复"),
    /** Git 凭据字段或来源格式不符合要求。 */
    GIT_CREDENTIAL_INVALID(HttpStatus.BAD_REQUEST, "GIT_CREDENTIAL_INVALID", "Git 凭据参数无效"),
    /** Git 凭据地址前缀匹配到多个同级启用凭据。 */
    GIT_CREDENTIAL_CONFLICT(HttpStatus.CONFLICT, "GIT_CREDENTIAL_CONFLICT", "Git 凭据匹配冲突"),
    /** Git 凭据加密主密钥未配置或不可用。 */
    GIT_CREDENTIAL_KEY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "GIT_CREDENTIAL_KEY_UNAVAILABLE", "Git 凭据服务暂不可用"),
    /** Git 凭据未配置可复制的主密钥。 */
    GIT_CREDENTIAL_SECRET_NOT_CONFIGURED(HttpStatus.BAD_REQUEST,
            "GIT_CREDENTIAL_SECRET_NOT_CONFIGURED", "Git 凭据未配置主密钥"),
    /** Git 凭据资源不存在或不属于当前用户。 */
    GIT_CREDENTIAL_NOT_FOUND(HttpStatus.NOT_FOUND, "GIT_CREDENTIAL_NOT_FOUND", "Git 凭据不存在"),
    /** 私有 Git 来源缺少当前用户的匹配凭据。 */
    GIT_CREDENTIAL_REQUIRED(HttpStatus.BAD_REQUEST, "GIT_CREDENTIAL_REQUIRED", "请先配置匹配的 Git 凭据"),
    /** Git 来源认证失败。 */
    GIT_AUTH_FAILED(HttpStatus.BAD_REQUEST, "GIT_AUTH_FAILED", "Git 来源认证失败"),
    /** SSH 主机未通过严格主机校验。 */
    GIT_HOST_UNTRUSTED(HttpStatus.BAD_REQUEST, "GIT_HOST_UNTRUSTED", "Git SSH 主机未通过校验"),
    /** Git 来源克隆失败。 */
    GIT_CLONE_FAILED(HttpStatus.BAD_REQUEST, "GIT_CLONE_FAILED", "Git 来源准备失败"),
    /** Git 提交人身份缺少可用的 name 或 email。 */
    GIT_COMMIT_IDENTITY_REQUIRED(HttpStatus.BAD_REQUEST,
            "GIT_COMMIT_IDENTITY_REQUIRED", "请先完善 Git 提交人姓名和邮箱"),
    /** CUSTOM 项目必须绑定一个已发布 Prompt。 */
    PROJECT_PROMPT_REQUIRED(HttpStatus.BAD_REQUEST, "PROJECT_PROMPT_REQUIRED", "CUSTOM 项目必须选择已发布 Prompt"),
    /** 项目已归档，不允许执行写操作。 */
    PROJECT_ARCHIVED(HttpStatus.CONFLICT, "PROJECT_ARCHIVED", "项目已归档，请先恢复项目"),
    /** 仅已归档项目允许删除。 */
    PROJECT_ARCHIVE_REQUIRED(HttpStatus.CONFLICT,
            "PROJECT_ARCHIVE_REQUIRED", "请先归档项目后再删除"),
    /** 项目资料名称在分组中重复。 */
    PROJECT_MATERIAL_TITLE_CONFLICT(HttpStatus.CONFLICT,
            "PROJECT_MATERIAL_TITLE_CONFLICT", "同一分组中已存在同名资料"),
    /** 项目资料版本已经过期。 */
    PROJECT_MATERIAL_VERSION_CONFLICT(HttpStatus.CONFLICT,
            "PROJECT_MATERIAL_VERSION_CONFLICT", "资料已被更新，请重新载入后再保存"),
    /** 项目资料状态不允许当前操作。 */
    PROJECT_MATERIAL_INVALID_STATE(HttpStatus.CONFLICT,
            "PROJECT_MATERIAL_INVALID_STATE", "资料当前状态不允许此操作"),
    /** 项目资料上传类型或大小不受支持。 */
    PROJECT_MATERIAL_UPLOAD_INVALID(HttpStatus.BAD_REQUEST,
            "PROJECT_MATERIAL_UPLOAD_INVALID", "资料文件类型或大小不受支持"),
    /** 工作区已归档，不允许进入或执行写操作。 */
    WORKSPACE_ARCHIVED(HttpStatus.CONFLICT, "WORKSPACE_ARCHIVED", "工作区已归档，请先恢复工作区"),
    /** 只有 Git 工作区支持远程分支。 */
    WORKSPACE_GIT_ONLY(HttpStatus.BAD_REQUEST, "WORKSPACE_GIT_ONLY", "只有 Git 工作区支持分支操作"),
    /** Fork 请求中的 Git 分支不存在或不可用。 */
    WORKSPACE_BRANCH_INVALID(HttpStatus.BAD_REQUEST, "WORKSPACE_BRANCH_INVALID", "Git 分支不存在或不可用"),
    /** 工作区恢复失败，保留可重试的恢复中状态。 */
    WORKSPACE_RECOVERY_FAILED(HttpStatus.SERVICE_UNAVAILABLE,
            "WORKSPACE_RECOVERY_FAILED", "工作区恢复失败，请稍后重试"),
    /** 平台根目录为空或格式不合法。 */
    ROOT_INVALID(HttpStatus.BAD_REQUEST, "ROOT_INVALID", "平台根目录无效"),
    /** 平台根目录不可用或不可写。 */
    ROOT_UNAVAILABLE(HttpStatus.CONFLICT, "ROOT_UNAVAILABLE", "平台根目录不可用"),
    /** 资源路径越过平台存储边界。 */
    PATH_OUT_OF_BOUND(HttpStatus.FORBIDDEN, "PATH_OUT_OF_BOUND", "资源路径越过平台边界"),
    /** 幂等键已经对应其它请求。 */
    IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT", "幂等键对应的请求不一致"),
    /** 工作区任务当前不允许执行目标操作。 */
    WORKSPACE_TASK_INVALID(HttpStatus.CONFLICT, "WORKSPACE_TASK_INVALID", "工作区任务状态不允许当前操作"),
    /** 当前工作区版本数量达到配置上限。 */
    VERSION_LIMIT_REACHED(HttpStatus.CONFLICT, "VERSION_LIMIT_REACHED", "版本数量已达到上限"),
    /** 当前差异文件数量达到服务端安全上限。 */
    WORKSPACE_DIFF_LIMIT(HttpStatus.CONFLICT, "WORKSPACE_DIFF_LIMIT", "差异文件数量超过上限"),
    /** 文章分享记录不存在或不属于当前会话。 */
    ARTICLE_SHARE_NOT_FOUND(HttpStatus.NOT_FOUND, "ARTICLE_SHARE_NOT_FOUND", "文章分享不存在"),
    /** 文章分享链接当前状态不允许目标操作。 */
    ARTICLE_SHARE_INVALID_STATE(HttpStatus.CONFLICT,
            "ARTICLE_SHARE_INVALID_STATE", "文章分享状态不允许此操作"),
    /** 文章分享源文件路径不符合工作区边界。 */
    ARTICLE_SHARE_PATH_INVALID(HttpStatus.BAD_REQUEST,
            "ARTICLE_SHARE_PATH_INVALID", "文章分享文件路径无效"),
    /** 当前会话绑定的文章分享工作区根目录不可用。 */
    ARTICLE_SHARE_WORKSPACE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "ARTICLE_SHARE_WORKSPACE_UNAVAILABLE", "文章分享工作区暂不可用"),
    /** 文章分享源文件类型或大小不符合约束。 */
    ARTICLE_SHARE_CONTENT_INVALID(HttpStatus.BAD_REQUEST,
            "ARTICLE_SHARE_CONTENT_INVALID", "文章分享内容无效"),
    /** 文章分享令牌无效、撤销或已过期。 */
    ARTICLE_SHARE_TOKEN_INVALID(HttpStatus.NOT_FOUND,
            "ARTICLE_SHARE_TOKEN_INVALID", "文章分享链接不可用"),
    /** 文章分享请求的幂等键与既有请求冲突。 */
    ARTICLE_SHARE_IDEMPOTENCY_CONFLICT(HttpStatus.CONFLICT,
            "ARTICLE_SHARE_IDEMPOTENCY_CONFLICT", "文章分享请求已存在冲突"),
    /** 当前工作区 raw 资料清单数量达到服务端安全上限。 */
    WORKSPACE_MATERIAL_LIST_LIMIT(HttpStatus.CONFLICT,
            "WORKSPACE_MATERIAL_LIST_LIMIT", "工作区资料数量超过清单上限"),
    /** 当前工作副本与最近版本没有变化。 */
    NO_CHANGES(HttpStatus.CONFLICT, "NO_CHANGES", "当前工作副本没有新变化"),
    /** 基线版本不可删除或修改。 */
    BASELINE_IMMUTABLE(HttpStatus.BAD_REQUEST, "BASELINE_IMMUTABLE", "基线版本不可删除"),
    /** Skill 请求内容不符合包或元数据约束。 */
    SKILL_INVALID_RESOURCE(HttpStatus.BAD_REQUEST, "SKILL_INVALID_RESOURCE", "Skill 资源无效"),
    /** Skill 尚未审核通过。 */
    SKILL_REVIEW_REQUIRED(HttpStatus.CONFLICT, "SKILL_REVIEW_REQUIRED", "Skill 尚未审核通过"),
    /** Skill 当前状态不允许删除。 */
    SKILL_DELETE_NOT_ALLOWED(HttpStatus.CONFLICT,
            "SKILL_DELETE_NOT_ALLOWED", "Skill 当前状态不允许删除"),
    /** Skill 版本已发生变化。 */
    SKILL_VERSION_CONFLICT(HttpStatus.CONFLICT,
            "SKILL_VERSION_CONFLICT", "Skill 版本已发生变化"),
    /** Skill 版本内容重复。 */
    SKILL_DUPLICATE_VERSION_CONTENT(HttpStatus.CONFLICT,
            "SKILL_DUPLICATE_VERSION_CONTENT", "Skill 版本内容已存在"),
    /** 当前版本切换需要先审核通过。 */
    SKILL_CURRENT_VERSION_REQUIRED(HttpStatus.CONFLICT,
            "SKILL_CURRENT_VERSION_REQUIRED", "Skill 当前版本必须审核通过"),
    /** Skill 当前状态不允许目标操作。 */
    SKILL_INVALID_STATE(HttpStatus.CONFLICT, "SKILL_INVALID_STATE", "Skill 状态不允许当前操作"),
    /** Skill 不满足 Runtime Global 引用条件。 */
    SKILL_GLOBAL_REFERENCE_NOT_ALLOWED(HttpStatus.CONFLICT,
            "SKILL_GLOBAL_REFERENCE_NOT_ALLOWED", "Skill 当前不满足全局引用条件"),
    /** Runtime Global Skill 操作不可用。 */
    SKILL_GLOBAL_RUNTIME_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "SKILL_GLOBAL_RUNTIME_UNAVAILABLE", "Runtime 全局 Skill 操作不可用"),
    /** Skill 资源不存在。 */
    SKILL_NOT_FOUND(HttpStatus.NOT_FOUND, "SKILL_NOT_FOUND", "Skill 资源不存在"),
    /** MCP 配置或文件不符合安全约束。 */
    MCP_INVALID_RESOURCE(HttpStatus.BAD_REQUEST, "MCP_INVALID_RESOURCE", "MCP 配置无效"),
    /** MCP 资源当前状态不允许目标操作。 */
    MCP_INVALID_STATE(HttpStatus.CONFLICT, "MCP_INVALID_STATE", "MCP 状态不允许当前操作"),
    /** MCP 资源不存在或不属于当前平台。 */
    MCP_NOT_FOUND(HttpStatus.NOT_FOUND, "MCP_NOT_FOUND", "MCP 资源不存在"),
    /** MCP 资源锁版本已过期。 */
    MCP_VERSION_CONFLICT(HttpStatus.CONFLICT, "MCP_VERSION_CONFLICT", "MCP 资源已发生变化"),
    /** Runtime 内部 MCP 请求认证或平台范围无效。 */
    MCP_RUNTIME_UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "MCP_RUNTIME_UNAUTHORIZED", "Runtime 请求未认证"),
    /** Skill 包下发到工作区失败。 */
    SKILL_PROVISION_FAILED(HttpStatus.SERVICE_UNAVAILABLE,
            "SKILL_PROVISION_FAILED", "Skill 包下发失败，请稍后重试"),
    /** Prompt 资源或正文不符合约束。 */
    PROMPT_INVALID_RESOURCE(HttpStatus.BAD_REQUEST, "PROMPT_INVALID_RESOURCE", "Prompt 资源无效"),
    /** Prompt 尚未审核通过。 */
    PROMPT_REVIEW_REQUIRED(HttpStatus.CONFLICT, "PROMPT_REVIEW_REQUIRED", "Prompt 尚未审核通过"),
    /** Prompt 当前状态不允许目标操作。 */
    PROMPT_INVALID_STATE(HttpStatus.CONFLICT, "PROMPT_INVALID_STATE", "Prompt 状态不允许当前操作"),
    /** Prompt 资源不存在。 */
    PROMPT_NOT_FOUND(HttpStatus.NOT_FOUND, "PROMPT_NOT_FOUND", "Prompt 资源不存在"),
    /** 场景模板资源或引用快照不符合约束。 */
    TEMPLATE_INVALID_RESOURCE(HttpStatus.BAD_REQUEST, "TEMPLATE_INVALID_RESOURCE", "场景模板资源无效"),
    /** 场景模板尚未审核通过。 */
    TEMPLATE_REVIEW_REQUIRED(HttpStatus.CONFLICT, "TEMPLATE_REVIEW_REQUIRED", "场景模板尚未审核通过"),
    /** 场景模板当前状态不允许目标操作。 */
    TEMPLATE_INVALID_STATE(HttpStatus.CONFLICT, "TEMPLATE_INVALID_STATE", "场景模板状态不允许当前操作"),
    /** 场景模板资源不存在。 */
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "TEMPLATE_NOT_FOUND", "场景模板资源不存在"),
    /** 请求超过服务端限流边界。 */
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "请求过于频繁"),
    /** 服务端发生未预期异常。 */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "服务暂时不可用");

    private final HttpStatus status;
    private final String code;
    private final String message;

    /**
     * 创建统一错误码。
     *
     * @param status HTTP 状态
     * @param code 机器可读错误码
     * @param message 默认中文提示
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    ApiErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    /**
     * 返回 HTTP 状态。
     *
     * @return HTTP 状态
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public HttpStatus status() {
        return status;
    }

    /**
     * 返回机器可读错误码。
     *
     * @return 错误码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String code() {
        return code;
    }

    /**
     * 返回默认中文提示。
     *
     * @return 中文提示
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String message() {
        return message;
    }
}
