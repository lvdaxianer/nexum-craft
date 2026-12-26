package com.nexumcraft.platform.auth.domain;

import java.time.Instant;
import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 平台内由管理员维护的用户。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "platform_users")
public class PlatformUser extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 128)
    private String displayName;

    @Column(length = 320)
    private String email;

    @Column(name = "git_name", length = 128)
    private String gitName;

    @Column(name = "git_email", length = 320)
    private String gitEmail;

    @Column(name = "department_id")
    private UUID departmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private UserStatus status;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "personal_skill_version", nullable = false)
    private long personalSkillVersion;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private UUID deletedBy;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected PlatformUser() {
    }

    /**
     * 创建平台用户。
     *
     * @param platformId 平台标识
     * @param username 登录名
     * @param passwordHash 密码哈希
     * @param displayName 展示名称
     * @param departmentId 所属部门主键
     * @param status 用户状态
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public PlatformUser(
            String platformId,
            String username,
            String passwordHash,
            String displayName,
            UUID departmentId,
            UserStatus status) {
        super(platformId);
        this.username = username;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.email = null;
        this.gitName = null;
        this.gitEmail = null;
        this.departmentId = departmentId;
        this.status = status;
        this.version = 0L;
        this.deleted = false;
        this.personalSkillVersion = 1L;
    }

    /**
     * 返回登录名。
     *
     * @return 登录名
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getUsername() {
        return username;
    }

    /**
     * 返回密码哈希。
     *
     * @return 密码哈希
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * 更新密码哈希。
     *
     * @param passwordHash 新的密码哈希
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    /**
     * 返回展示名称。
     *
     * @return 展示名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 更新用户展示名称。
     *
     * @param displayName 新的展示名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public void changeDisplayName(String displayName) {
        this.displayName = displayName;
    }

    /** 返回用户管理维护的邮箱。 */
    public String getEmail() {
        return email;
    }

    /** 更新用户管理维护的邮箱。 */
    public void changeEmail(String email) {
        this.email = email;
    }

    /** 返回 Git 提交人姓名覆盖值。 */
    public String getGitName() {
        return gitName;
    }

    /** 返回 Git 提交人邮箱覆盖值。 */
    public String getGitEmail() {
        return gitEmail;
    }

    /** 更新 Git 提交人可选覆盖值。 */
    public void changeGitIdentity(String gitName, String gitEmail) {
        this.gitName = gitName;
        this.gitEmail = gitEmail;
    }

    /**
     * 返回部门主键。
     *
     * @return 部门主键，未分配部门时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getDepartmentId() {
        return departmentId;
    }

    /**
     * 更新用户所属部门。
     *
     * @param departmentId 部门主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public void changeDepartment(UUID departmentId) {
        this.departmentId = departmentId;
    }

    /**
     * 返回用户状态。
     *
     * @return 用户状态
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserStatus getStatus() {
        return status;
    }

    /**
     * 更新用户状态。
     *
     * @param status 新状态
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void changeStatus(UserStatus status) {
        this.status = status;
    }

    /**
     * 返回乐观锁版本。
     *
     * @return 版本号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Long getVersion() {
        return version;
    }

    /**
     * 标记用户为逻辑删除。
     *
     * @param deletedAt 删除时间
     * @param deletedBy 删除操作者
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public void softDelete(Instant deletedAt, UUID deletedBy) {
        this.deleted = true;
        this.deletedAt = deletedAt;
        this.deletedBy = deletedBy;
    }

    /**
     * 返回逻辑删除状态。
     *
     * @return 是否已逻辑删除
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public boolean isDeleted() {
        return deleted;
    }

    /** 返回当前用户个人 Skill 集合版本。 */
    public long getPersonalSkillVersion() {
        return personalSkillVersion;
    }

    /** 在个人 Skill 事务内递增集合版本。 */
    public long advancePersonalSkillVersion() {
        return ++personalSkillVersion;
    }
}
