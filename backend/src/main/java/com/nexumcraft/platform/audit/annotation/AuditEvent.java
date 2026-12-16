package com.nexumcraft.platform.audit.annotation;

import com.nexumcraft.platform.audit.domain.AuditType;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要记录审计事件的 Web 入口。
 *
 * <p>表达式只允许读取方法参数或安全返回摘要，不应读取密码、令牌或原始请求体。</p>
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditEvent {
    /** 审计分类。 */
    AuditType auditType() default AuditType.LOGIN;

    /** 动作编码。 */
    String action();

    /** 动作中文名称。 */
    String actionLabel();

    /** 对象类型编码。 */
    String targetType();

    /** 对象类型中文名称。 */
    String targetTypeLabel();

    /** 操作者账号表达式。 */
    String actorAccountExpression() default "";

    /** 对象标识表达式。 */
    String targetIdExpression() default "";

    /** 对象名称表达式。 */
    String targetNameExpression() default "";
}
