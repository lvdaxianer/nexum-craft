package com.nexumcraft.platform.common.web;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.ApiErrorResponse;
import com.nexumcraft.platform.auth.service.AuthException;
import com.nexumcraft.platform.model.service.ModelException;
import com.nexumcraft.platform.delivery.domain.DeliveryWorkflowException;
import com.nexumcraft.platform.delivery.service.DeliveryException;
import com.nexumcraft.platform.organization.service.OrganizationException;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.mcp.domain.McpDomainException;
import com.nexumcraft.platform.mcp.service.McpConfigValidationException;
import com.nexumcraft.platform.prompt.service.PromptDomainException;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateDomainException;
import com.nexumcraft.platform.audit.service.TokenUsageException;
import com.nexumcraft.platform.session.service.ConversationSessionException;
import com.nexumcraft.platform.article.sharing.service.ArticleShareException;
import com.nexumcraft.platform.audit.service.AuditLogException;
import com.nexumcraft.platform.identity.service.GitCredentialException;
import com.nexumcraft.platform.identity.service.GitCommitIdentityException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 将框架异常收敛为稳定、安全的公共错误响应。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INVALID_PARAMETER_MESSAGE = "参数不合法";

    /**
     * 处理请求体字段校验失败。
     *
     * @param exception 校验异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception) {
        return validationResponse(validationDetails(exception));
    }

    /**
     * 处理认证流程中的安全业务异常。
     *
     * @param exception 认证业务异常
     * @return 统一认证错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthException(AuthException exception) {
        LOG.warn("[认证拒绝] authentication request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    /**
     * 处理 Runtime Token 用量内部接收异常。
     *
     * @param exception Token 用量业务异常
     * @return 统一错误响应
     */
    @ExceptionHandler(TokenUsageException.class)
    public ResponseEntity<ApiErrorResponse> handleTokenUsageException(TokenUsageException exception) {
        LOG.warn("[Token用量拒绝] token usage request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /**
     * 处理审计查询业务异常。
     *
     * @param exception 审计业务异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @ExceptionHandler(AuditLogException.class)
    public ResponseEntity<ApiErrorResponse> handleAuditLogException(AuditLogException exception) {
        LOG.warn("[审计拒绝] audit request rejected errorCode={}", exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    /**
     * 处理组织查询中的安全业务异常。
     *
     * @param exception 组织业务异常
     * @return 统一组织错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(OrganizationException.class)
    public ResponseEntity<ApiErrorResponse> handleOrganizationException(
            OrganizationException exception) {
        LOG.warn("[组织拒绝] organization request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    /**
     * 处理模型管理中的安全业务异常。
     *
     * @param exception 模型业务异常
     * @return 统一模型错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @ExceptionHandler(ModelException.class)
    public ResponseEntity<ApiErrorResponse> handleModelException(ModelException exception) {
        LOG.warn("[模型拒绝] model request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /**
     * 处理 Git 凭据管理中的安全业务异常。
     *
     * @param exception Git 凭据业务异常
     * @return 统一 Git 凭据错误响应
     */
    @ExceptionHandler(GitCredentialException.class)
    public ResponseEntity<ApiErrorResponse> handleGitCredentialException(
            GitCredentialException exception) {
        LOG.warn("[Git凭据拒绝] git credential request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /** 处理 Git 提交人身份配置和提交前解析异常。 */
    @ExceptionHandler(GitCommitIdentityException.class)
    public ResponseEntity<ApiErrorResponse> handleGitCommitIdentityException(
            GitCommitIdentityException exception) {
        LOG.warn("[Git提交身份拒绝] git commit identity request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /**
     * 处理项目模型绑定和资源范围业务异常。
     *
     * @param exception 项目业务异常
     * @return 统一项目错误响应
     */
    @ExceptionHandler(ProjectException.class)
    public ResponseEntity<ApiErrorResponse> handleProjectException(ProjectException exception) {
        LOG.warn("[项目拒绝] project request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /** 处理快速会话元数据业务异常。 */
    @ExceptionHandler(ConversationSessionException.class)
    public ResponseEntity<ApiErrorResponse> handleConversationSessionException(
            ConversationSessionException exception) {
        LOG.warn("[会话拒绝] conversation session request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /** 处理工作区范围、任务和快照业务异常。 */
    @ExceptionHandler(WorkspaceException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkspaceException(WorkspaceException exception) {
        LOG.warn("[工作区拒绝] workspace request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /** 处理文章共享范围、令牌和快照业务异常。 */
    @ExceptionHandler(ArticleShareException.class)
    public ResponseEntity<ApiErrorResponse> handleArticleShareException(ArticleShareException exception) {
        LOG.warn("[文章共享拒绝] article share request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /**
     * 处理 Skill 资源领域异常。
     *
     * @param exception Skill 领域异常
     * @return 统一 Skill 错误响应
     */
    @ExceptionHandler(SkillDomainException.class)
    public ResponseEntity<ApiErrorResponse> handleSkillException(SkillDomainException exception) {
        LOG.warn("[Skill拒绝] skill request rejected errorCode={}", exception.getCode());
        ApiErrorCode errorCode = skillApiError(exception.getCode());
        String message = exception.getUserMessage().isBlank()
                ? errorCode.message() : exception.getUserMessage();
        return response(errorCode, message, Map.of());
    }

    /** 处理 MCP 配置和生命周期业务异常。 */
    @ExceptionHandler(McpDomainException.class)
    public ResponseEntity<ApiErrorResponse> handleMcpException(McpDomainException exception) {
        LOG.warn("[MCP拒绝] mcp request rejected errorCode={}", exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    /** 处理 MCP 配置解析和安全校验异常。 */
    @ExceptionHandler(McpConfigValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleMcpConfigException(
            McpConfigValidationException exception) {
        LOG.warn("[MCP配置拒绝] mcp config rejected");
        return response(ApiErrorCode.MCP_INVALID_RESOURCE, Map.of());
    }

    /** 处理 Prompt 资源领域异常。 */
    @ExceptionHandler(PromptDomainException.class)
    public ResponseEntity<ApiErrorResponse> handlePromptException(PromptDomainException exception) {
        LOG.warn("[Prompt拒绝] prompt request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    /** 处理场景模板领域异常。 */
    @ExceptionHandler(ScenarioTemplateDomainException.class)
    public ResponseEntity<ApiErrorResponse> handleScenarioTemplateException(
            ScenarioTemplateDomainException exception) {
        LOG.warn("[场景模板拒绝] scenario template request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), Map.of());
    }

    private ApiErrorCode skillApiError(SkillErrorCode code) {
        return switch (code) {
            case INVALID_RESOURCE -> ApiErrorCode.SKILL_INVALID_RESOURCE;
            case REVIEW_REQUIRED -> ApiErrorCode.SKILL_REVIEW_REQUIRED;
            case DELETE_NOT_ALLOWED -> ApiErrorCode.SKILL_DELETE_NOT_ALLOWED;
            case VERSION_CONFLICT -> ApiErrorCode.SKILL_VERSION_CONFLICT;
            case DUPLICATE_VERSION_CONTENT -> ApiErrorCode.SKILL_DUPLICATE_VERSION_CONTENT;
            case CURRENT_VERSION_REQUIRED -> ApiErrorCode.SKILL_CURRENT_VERSION_REQUIRED;
            case INVALID_STATE -> ApiErrorCode.SKILL_INVALID_STATE;
            case GLOBAL_REFERENCE_NOT_ALLOWED -> ApiErrorCode.SKILL_GLOBAL_REFERENCE_NOT_ALLOWED;
            case NOT_FOUND -> ApiErrorCode.SKILL_NOT_FOUND;
        };
    }

    /** 处理交付领域业务异常。 */
    @ExceptionHandler(DeliveryException.class)
    public ResponseEntity<ApiErrorResponse> handleDeliveryException(DeliveryException exception) {
        LOG.warn("[交付拒绝] delivery request rejected errorCode={}",
                exception.getErrorCode().code());
        return response(exception.getErrorCode(), exception.getDetails());
    }

    /** 处理纯领域状态机拒绝。 */
    @ExceptionHandler(DeliveryWorkflowException.class)
    public ResponseEntity<ApiErrorResponse> handleDeliveryWorkflowException(
            DeliveryWorkflowException exception) {
        LOG.warn("[交付状态] delivery transition rejected");
        return response(ApiErrorCode.DELIVERY_INVALID_STATE,
                Map.of("reason", exception.getReason()));
    }

    /**
     * 处理方法参数约束失败。
     *
     * @param exception 约束异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
            ConstraintViolationException exception) {
        Map<String, Object> details = exception.getConstraintViolations().stream()
                .collect(Collectors.toMap(
                        violation -> violation.getPropertyPath().toString(),
                        violation -> INVALID_PARAMETER_MESSAGE,
                        (first, ignored) -> first,
                        LinkedHashMap::new));
        return validationResponse(details);
    }

    /**
     * 处理无法解析的 JSON 请求体。
     *
     * @param exception 消息解析异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(
            HttpMessageNotReadableException exception) {
        LOG.warn("[请求校验] request body is unreadable");
        if (containsPlaintextPasswordPayload(exception)) {
            return response(ApiErrorCode.PASSWORD_ENCRYPTION_REQUIRED, Map.of());
        }
        return response(ApiErrorCode.VALIDATION_ERROR, Map.of("body", "请求体格式不正确"));
    }

    /**
     * 识别把明文字符串提交到加密密码字段的请求。
     *
     * @param exception 消息解析异常
     * @return 是否为明文密码载荷
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private boolean containsPlaintextPasswordPayload(Throwable exception) {
        Throwable current = exception;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains("EncryptedPassword")
                    && message.contains("String")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * 处理不支持的请求媒体类型。
     *
     * @param exception 媒体类型异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception) {
        LOG.warn("[请求校验] unsupported media type");
        return response(ApiErrorCode.UNSUPPORTED_MEDIA_TYPE, Map.of());
    }

    /**
     * 处理缺失的查询参数。
     *
     * @param exception 参数缺失异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException exception) {
        Map<String, Object> details = Map.of("parameter", exception.getParameterName());
        return validationResponse(details);
    }

    /**
     * 处理查询参数类型不匹配，避免框架异常泄露为服务端错误。
     *
     * @param exception 参数类型异常
     * @return 统一校验错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception) {
        return validationResponse(Map.of("parameter", exception.getName()));
    }

    /**
     * 处理数据库唯一约束冲突。
     *
     * @param exception 数据完整性异常
     * @return 统一冲突响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {
        LOG.warn("[请求冲突] database constraint rejected request");
        return response(ApiErrorCode.CONFLICT, Map.of());
    }

    /**
     * 处理乐观锁版本冲突。
     *
     * @param exception 乐观锁异常
     * @return 统一冲突响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiErrorResponse> handleOptimisticLockConflict(
            ObjectOptimisticLockingFailureException exception) {
        LOG.warn("[请求冲突] optimistic version rejected request");
        return response(ApiErrorCode.CONFLICT, Map.of());
    }

    /**
     * 处理不支持的 HTTP 方法。
     *
     * @param exception 方法异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception) {
        LOG.warn("[请求校验] method is not supported");
        return response(ApiErrorCode.METHOD_NOT_ALLOWED, Map.of());
    }

    /**
     * 处理找不到的资源。
     *
     * @param exception 资源异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(NoResourceFoundException exception) {
        LOG.warn("[请求校验] resource is not found");
        return response(ApiErrorCode.NOT_FOUND, Map.of());
    }

    /**
     * 兜底处理未预期异常，记录完整堆栈但不向调用方泄露内部细节。
     *
     * @param exception 未预期异常
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception) {
        LOG.error("[全局异常] unexpected request failure", exception);
        return response(ApiErrorCode.INTERNAL_ERROR, Map.of());
    }

    /**
     * 将字段错误转换成不包含原始输入值的安全详情。
     *
     * @param exception 校验异常
     * @return 字段到安全提示的映射
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Map<String, Object> validationDetails(MethodArgumentNotValidException exception) {
        return exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(
                        fieldError -> fieldError.getField(),
                        ignored -> INVALID_PARAMETER_MESSAGE,
                        (first, ignored) -> first,
                        LinkedHashMap::new));
    }

    /**
     * 记录安全的校验摘要并构建校验响应。
     *
     * @param details 字段到安全提示的映射
     * @return 校验错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private ResponseEntity<ApiErrorResponse> validationResponse(Map<String, Object> details) {
        LOG.warn("[请求校验] validation failed fields={}", details.keySet());
        return response(ApiErrorCode.VALIDATION_ERROR, details);
    }

    /**
     * 构建带 traceId 的响应实体。
     *
     * @param errorCode 错误码
     * @param details 安全详情
     * @return 错误响应实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private ResponseEntity<ApiErrorResponse> response(
            ApiErrorCode errorCode, Map<String, Object> details) {
        return response(errorCode, errorCode.message(), details);
    }

    /**
     * 构建带自定义用户提示的错误响应。
     *
     * @param errorCode 错误码
     * @param message 用户安全提示
     * @param details 安全详情
     * @return 错误响应实体
     */
    private ResponseEntity<ApiErrorResponse> response(
            ApiErrorCode errorCode, String message, Map<String, Object> details) {
        String traceId = TraceContext.current().orElseGet(() -> TraceContext.resolve(null));
        return ResponseEntity.status(errorCode.status())
                .body(new ApiErrorResponse(errorCode.code(), message, traceId, details));
    }

}
