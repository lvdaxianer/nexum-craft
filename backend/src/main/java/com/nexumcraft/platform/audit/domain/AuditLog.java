package com.nexumcraft.platform.audit.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * 平台管理操作审计记录，不保存密码和令牌明文。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "audit_logs")
public class AuditLog extends BasePlatformEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "audit_type", nullable = false, length = 16)
    private AuditType auditType;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_account", length = 128)
    private String actorAccount;

    @Column(nullable = false, length = 128)
    private String action;

    @Column(name = "action_label", length = 128)
    private String actionLabel;

    @Column(name = "target_type", length = 128)
    private String targetType;

    @Column(name = "target_type_label", length = 128)
    private String targetTypeLabel;

    @Column(name = "target_id", length = 128)
    private String targetId;

    @Column(name = "target_name", length = 128)
    private String targetName;

    @Column(nullable = false, length = 32)
    private String result;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    @Column(columnDefinition = "TEXT")
    private String details;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected AuditLog() {
    }

    /**
     * 创建审计记录。
     *
     * @param platformId 平台标识
     * @param actorUserId 操作用户主键
     * @param action 操作编码
     * @param targetType 目标类型
     * @param targetId 目标标识
     * @param result 操作结果
     * @param traceId 请求关联标识
     * @param details 脱敏后的结构化详情
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AuditLog(
            String platformId,
            UUID actorUserId,
            String action,
            String targetType,
            String targetId,
            String result,
            String traceId,
            String details) {
        this(platformId, actorUserId, "", action, targetType, targetId, result, traceId, details);
    }

    /**
     * 创建包含操作者账号快照的操作审计记录。
     *
     * @param platformId 平台标识
     * @param actorUserId 操作用户主键
     * @param actorAccount 操作者账号快照
     * @param action 操作编码
     * @param targetType 目标类型
     * @param targetId 目标标识
     * @param result 操作结果
     * @param traceId 请求关联标识
     * @param details 脱敏后的结构化详情
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public AuditLog(
            String platformId,
            UUID actorUserId,
            String actorAccount,
            String action,
            String targetType,
            String targetId,
            String result,
            String traceId,
            String details) {
        this(platformId, new AuditEvent(AuditType.OPERATION, actorUserId, actorAccount, action,
                AuditLabelCatalog.actionLabel(action, ""), targetType,
                AuditLabelCatalog.targetLabel(targetType, ""), targetId, "", result, traceId, "", "", details));
    }

    /**
     * 创建完整审计记录。
     *
     * @param platformId 平台标识
     * @param event 统一审计事件
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public AuditLog(String platformId, AuditEvent event) {
        super(platformId);
        this.auditType = event.auditType();
        this.actorUserId = event.actorUserId();
        this.actorAccount = event.actorAccount();
        this.action = event.action();
        this.actionLabel = event.actionLabel();
        this.targetType = event.targetType();
        this.targetTypeLabel = event.targetTypeLabel();
        this.targetId = event.targetId();
        this.targetName = event.targetName();
        this.result = event.result();
        this.traceId = event.traceId();
        this.clientIp = event.clientIp();
        this.userAgent = event.userAgent();
        this.details = event.details();
    }

    /**
     * 返回审计类型。
     *
     * @return 审计类型
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public AuditType getAuditType() {
        return auditType;
    }

    /**
     * 返回操作者账号快照。
     *
     * @return 操作者账号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getActorAccount() {
        return actorAccount;
    }

    /**
     * 返回动作中文名称。
     *
     * @return 动作中文名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getActionLabel() {
        return actionLabel;
    }

    /**
     * 返回对象类型中文名称。
     *
     * @return 对象类型中文名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getTargetTypeLabel() {
        return targetTypeLabel;
    }

    /**
     * 返回对象名称。
     *
     * @return 对象名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getTargetName() {
        return targetName;
    }

    /**
     * 返回客户端 IP。
     *
     * @return 客户端 IP
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getClientIp() {
        return clientIp;
    }

    /**
     * 返回客户端 User-Agent。
     *
     * @return User-Agent
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public String getUserAgent() {
        return userAgent;
    }

    /**
     * 返回操作用户主键。
     *
     * @return 操作用户主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getActorUserId() {
        return actorUserId;
    }

    /**
     * 返回操作编码。
     *
     * @return 操作编码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getAction() {
        return action;
    }

    /**
     * 返回目标资源标识。
     *
     * @return 目标资源标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getTargetId() {
        return targetId;
    }

    /**
     * 返回目标资源类型。
     *
     * @return 目标资源类型
     */
    public String getTargetType() {
        return targetType;
    }

    /**
     * 返回审计结果。
     *
     * @return 审计结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getResult() {
        return result;
    }

    /**
     * 返回请求关联标识。
     *
     * @return traceId
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getTraceId() {
        return traceId;
    }

    /**
     * 返回审计详情。
     *
     * @return 脱敏后的详情
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getDetails() {
        return details;
    }
}
