package com.nexumcraft.platform.audit.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(nullable = false, length = 128)
    private String action;

    @Column(name = "target_type", length = 128)
    private String targetType;

    @Column(name = "target_id", length = 128)
    private String targetId;

    @Column(nullable = false, length = 32)
    private String result;

    @Column(name = "trace_id", length = 64)
    private String traceId;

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
        super(platformId);
        this.actorUserId = actorUserId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.result = result;
        this.traceId = traceId;
        this.details = details;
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
