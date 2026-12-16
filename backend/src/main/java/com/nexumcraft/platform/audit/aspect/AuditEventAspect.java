package com.nexumcraft.platform.audit.aspect;

import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.auth.service.AuthException;
import com.nexumcraft.platform.auth.web.LoginResponse;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 解析认证入口注解并写入登录审计记录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
@Aspect
@Component
public class AuditEventAspect {
    private static final Logger LOG = LoggerFactory.getLogger(AuditEventAspect.class);
    private final AuditLogWriter auditLogWriter;
    private final PlatformProperties platformProperties;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer parameterNameDiscoverer =
            new DefaultParameterNameDiscoverer();

    /**
     * 创建认证审计切面。
     *
     * @param auditLogWriter 审计写入器
     * @param platformProperties 平台配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public AuditEventAspect(AuditLogWriter auditLogWriter, PlatformProperties platformProperties) {
        this.auditLogWriter = auditLogWriter;
        this.platformProperties = platformProperties;
    }

    /**
     * 包裹标记入口，成功和稳定业务失败均写入审计。
     *
     * @param joinPoint 目标调用
     * @param auditEvent 审计注解
     * @return 原始接口返回值
     * @throws Throwable 原始接口异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    @Around("@annotation(auditEvent)")
    public Object record(
            ProceedingJoinPoint joinPoint,
            com.nexumcraft.platform.audit.annotation.AuditEvent auditEvent) throws Throwable {
        try {
            Object result = joinPoint.proceed();
            write(joinPoint, auditEvent, result, "SUCCESS", null);
            return result;
        } catch (Throwable exception) {
            write(joinPoint, auditEvent, null, "FAILED", exception);
            throw exception;
        }
    }

    private void write(
            ProceedingJoinPoint joinPoint,
            com.nexumcraft.platform.audit.annotation.AuditEvent annotation,
            Object result,
            String auditResult,
            Throwable exception) {
        try {
            HttpServletRequest request = currentRequest();
            Actor actor = actor(result, joinPoint, annotation);
            String targetId = evaluate(joinPoint, annotation.targetIdExpression());
            String targetName = evaluate(joinPoint, annotation.targetNameExpression());
            String details = exception == null ? "" : errorDetails(exception);
            auditLogWriter.save(platformProperties.getPlatformId(), new AuditEvent(
                    annotation.auditType(), actor.userId(), actor.account(), annotation.action(),
                    annotation.actionLabel(), annotation.targetType(), annotation.targetTypeLabel(),
                    targetId, targetName, auditResult, TraceContext.current().orElse(""),
                    request == null ? "" : request.getRemoteAddr(),
                    request == null ? "" : safeUserAgent(request), details));
        } catch (RuntimeException writeFailure) {
            LOG.warn("[审计写入失败] action={} result={}", annotation.action(), auditResult);
        }
    }

    private Actor actor(
            Object result,
            ProceedingJoinPoint joinPoint,
            com.nexumcraft.platform.audit.annotation.AuditEvent annotation) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return new Actor(user.id(), user.username());
        }
        String expressionAccount = evaluate(joinPoint, annotation.actorAccountExpression());
        if (!expressionAccount.isBlank()) {
            return new Actor(null, expressionAccount);
        }
        if (result instanceof org.springframework.http.ResponseEntity<?> responseEntity
                && responseEntity.getBody() instanceof ApiResponse<?> response
                && response.data() instanceof LoginResponse loginResponse
                && loginResponse.user() != null) {
            return new Actor(loginResponse.user().id(), loginResponse.user().username());
        }
        return new Actor(null, "");
    }

    private String evaluate(ProceedingJoinPoint joinPoint, String expression) {
        if (expression == null || expression.isBlank()) {
            return "";
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        var evaluationContext = new org.springframework.context.expression.MethodBasedEvaluationContext(
                null, signature.getMethod(), joinPoint.getArgs(), parameterNameDiscoverer);
        Object value = expressionParser.parseExpression(expression).getValue(evaluationContext);
        return value == null ? "" : String.valueOf(value).trim();
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private String safeUserAgent(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        return userAgent == null ? "" : userAgent;
    }

    private String errorDetails(Throwable exception) {
        if (exception instanceof AuthException authException) {
            return "{\"errorCode\":\"" + authException.getErrorCode().code() + "\"}";
        }
        return "{\"errorCode\":\"INTERNAL_ERROR\"}";
    }

    private record Actor(UUID userId, String account) {
    }
}
