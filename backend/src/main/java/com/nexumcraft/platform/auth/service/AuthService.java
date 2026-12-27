package com.nexumcraft.platform.auth.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.RefreshTokenRecord;
import com.nexumcraft.platform.auth.domain.UserSession;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.RefreshTokenRecordRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.web.LoginRequest;
import com.nexumcraft.platform.auth.web.LoginResponse;
import com.nexumcraft.platform.auth.web.UserSummary;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.DepartmentRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.RolePermission;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理员预置用户的登录和可撤销会话服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Service
public class AuthService {
    private static final int TOKEN_BYTES = 32;

    private final PlatformUserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final RefreshTokenRecordRepository refreshTokenRecordRepository;
    private final PasswordEncoder passwordEncoder;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuthProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom;
    private final CaptchaService captchaService;
    private final PasswordEncryptionService passwordEncryptionService;

    /**
     * 创建认证服务。
     *
     * @param userRepository 用户仓储
     * @param sessionRepository 会话仓储
     * @param refreshTokenRecordRepository 刷新凭证仓储
     * @param passwordEncoder 密码摘要器
     * @param departmentRepository 部门仓储
     * @param roleRepository 角色仓储
     * @param rolePermissionRepository 角色权限仓储
     * @param permissionRepository 权限仓储
     * @param userRoleRepository 用户角色仓储
     * @param properties 认证配置
     * @param clock 时间来源
     * @param captchaService 验证码服务
     * @param passwordEncryptionService 密码应用层解密服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AuthService(
            PlatformUserRepository userRepository,
            UserSessionRepository sessionRepository,
            RefreshTokenRecordRepository refreshTokenRecordRepository,
            PasswordEncoder passwordEncoder,
            DepartmentRepository departmentRepository,
            RoleRepository roleRepository,
            RolePermissionRepository rolePermissionRepository,
            PermissionRepository permissionRepository,
            UserRoleRepository userRoleRepository,
            AuthProperties properties,
            Clock clock,
            CaptchaService captchaService,
            PasswordEncryptionService passwordEncryptionService) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.refreshTokenRecordRepository = refreshTokenRecordRepository;
        this.passwordEncoder = passwordEncoder;
        this.departmentRepository = departmentRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.properties = properties;
        this.clock = clock;
        this.secureRandom = new SecureRandom();
        this.captchaService = captchaService;
        this.passwordEncryptionService = passwordEncryptionService;
    }

    /**
     * 验证管理员创建的用户并建立服务端可撤销会话。
     *
     * @param request 登录请求
     * @param platformId 平台标识
     * @return 登录成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public AuthLoginResult login(LoginRequest request, String platformId) {
        captchaService.verifyAndConsume(platformId, request.captchaId(), request.captchaCode());
        PlatformUser user = findUser(platformId, request.username());
        validateLogin(user, passwordEncryptionService.decrypt(request.password()));
        String accessToken = newAccessToken();
        String refreshToken = newAccessToken();
        Instant accessExpiresAt = clock.instant().plus(properties.getAccessTokenTtl());
        Instant refreshExpiresAt = clock.instant().plus(refreshTokenTtl(request.rememberMe()));
        UserSession session = saveSession(
                platformId, user, accessToken, accessExpiresAt, refreshToken, refreshExpiresAt,
                request.rememberMe());
        refreshTokenRecordRepository.save(new RefreshTokenRecord(
                platformId,
                session.getId(),
                AuthSecretDigest.hash(refreshToken),
                session.getRefreshTokenVersion(),
                refreshExpiresAt));
        return new AuthLoginResult(
                new LoginResponse(accessToken, accessExpiresAt, summarize(user)), refreshToken,
                request.rememberMe());
    }

    /**
     * 使用刷新凭证轮换访问凭证和刷新凭证。
     *
     * @param refreshToken 原始刷新凭证
     * @param platformId 平台标识
     * @return 新的登录凭证结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional(noRollbackFor = AuthException.class)
    public AuthLoginResult refresh(String refreshToken, String platformId) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        String tokenHash = AuthSecretDigest.hash(refreshToken);
        RefreshTokenRecord tokenRecord = refreshTokenRecordRepository
                .findByPlatformIdAndTokenHash(platformId, tokenHash)
                .orElseThrow(() -> new AuthException(ApiErrorCode.SESSION_INVALID));
        UserSession session = sessionRepository
                .findByPlatformIdAndId(platformId, tokenRecord.getSessionId())
                .orElseThrow(() -> new AuthException(ApiErrorCode.SESSION_INVALID));
        Instant now = clock.instant();
        if (tokenRecord.getConsumedAt() != null) {
            revokeForReplay(session, now);
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        if (session.getRevokedAt() != null
                || session.getRefreshTokenHash() == null
                || !MessageDigest.isEqual(
                        session.getRefreshTokenHash().getBytes(StandardCharsets.UTF_8),
                        tokenHash.getBytes(StandardCharsets.UTF_8))
                || !session.getRefreshExpiresAt().isAfter(now)
                || !tokenRecord.getExpiresAt().isAfter(now)) {
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        PlatformUser user = findSessionUser(platformId, session);
        tokenRecord.consume(now);
        refreshTokenRecordRepository.save(tokenRecord);
        String nextAccessToken = newAccessToken();
        String nextRefreshToken = newAccessToken();
        Instant accessExpiresAt = now.plus(properties.getAccessTokenTtl());
        Instant refreshExpiresAt = now.plus(refreshTokenTtl(session.isRememberMe()));
        session.rotateAccessToken(AuthSecretDigest.hash(nextAccessToken), accessExpiresAt);
        session.rotateRefreshToken(AuthSecretDigest.hash(nextRefreshToken), refreshExpiresAt);
        sessionRepository.save(session);
        refreshTokenRecordRepository.save(new RefreshTokenRecord(
                platformId,
                session.getId(),
                AuthSecretDigest.hash(nextRefreshToken),
                session.getRefreshTokenVersion(),
                refreshExpiresAt));
        return new AuthLoginResult(
                new LoginResponse(nextAccessToken, accessExpiresAt, summarize(user)),
                nextRefreshToken, session.isRememberMe());
    }

    /**
     * 根据 Bearer 凭证读取当前用户并刷新会话活跃时间。
     *
     * @param authorization Authorization 请求头
     * @param platformId 平台标识
     * @return 当前用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public UserSummary currentUser(String authorization, String platformId) {
        UserSession session = activeSession(authorization, platformId);
        PlatformUser user = findSessionUser(platformId, session);
        session.markSeen(clock.instant());
        sessionRepository.save(session);
        return summarize(user);
    }

    /**
     * 撤销当前 Bearer 会话。
     *
     * @param authorization Authorization 请求头
     * @param platformId 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public void logout(String authorization, String platformId) {
        UserSession session = activeSession(authorization, platformId);
        Instant now = clock.instant();
        consumeCurrentRefreshToken(platformId, session, now);
        session.clearRefreshToken();
        session.revoke(now);
        sessionRepository.save(session);
    }

    private void consumeCurrentRefreshToken(String platformId, UserSession session, Instant now) {
        if (session.getRefreshTokenHash() == null) {
            return;
        }
        refreshTokenRecordRepository.findByPlatformIdAndTokenHash(
                        platformId, session.getRefreshTokenHash())
                .ifPresent(record -> {
                    record.consume(now);
                    refreshTokenRecordRepository.save(record);
                });
    }

    private void revokeForReplay(UserSession session, Instant now) {
        session.clearRefreshToken();
        session.revoke(now, "REFRESH_TOKEN_REPLAY");
        sessionRepository.save(session);
    }

    /**
     * 校验会话并生成 Spring Security 使用的主体。
     *
     * @param authorization Authorization 请求头
     * @param platformId 平台标识
     * @return 已认证用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public AuthenticatedUser authenticate(String authorization, String platformId) {
        UserSession session = activeSession(authorization, platformId);
        PlatformUser user = findSessionUser(platformId, session);
        session.markSeen(clock.instant());
        sessionRepository.save(session);
        return securityUser(user);
    }

    /**
     * 查找平台范围内用户。
     *
     * @param platformId 平台标识
     * @param username 登录名
     * @return 用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private PlatformUser findUser(String platformId, String username) {
        return userRepository.findByPlatformIdAndUsername(platformId, username)
                .orElseThrow(() -> new AuthException(ApiErrorCode.AUTHENTICATION_FAILED));
    }

    /**
     * 校验用户状态和密码，不区分未知用户与错误密码。
     *
     * @param user 用户
     * @param password 原始密码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void validateLogin(PlatformUser user, String password) {
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new AuthException(ApiErrorCode.ACCOUNT_DISABLED);
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AuthException(ApiErrorCode.AUTHENTICATION_FAILED);
        }
    }

    /**
     * 保存只含令牌摘要的会话。
     *
     * @param platformId 平台标识
     * @param user 用户
     * @param accessToken 原始访问凭证
     * @param accessExpiresAt 访问凭证过期时间
     * @param refreshToken 原始刷新凭证
     * @param refreshExpiresAt 刷新凭证过期时间
     * @param rememberMe 是否使用持久化刷新会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private UserSession saveSession(
            String platformId,
            PlatformUser user,
            String accessToken,
            Instant accessExpiresAt,
            String refreshToken,
            Instant refreshExpiresAt,
            boolean rememberMe) {
        UserSession session = new UserSession(
                platformId,
                user.getId(),
                AuthSecretDigest.hash(accessToken),
                accessExpiresAt,
                AuthSecretDigest.hash(refreshToken),
                refreshExpiresAt,
                rememberMe);
        return sessionRepository.saveAndFlush(session);
    }

    private java.time.Duration refreshTokenTtl(boolean rememberMe) {
        return rememberMe ? properties.getRefreshTokenTtl() : properties.getSessionRefreshTokenTtl();
    }

    /**
     * 校验 Bearer 会话仍然有效。
     *
     * @param authorization Authorization 请求头
     * @param platformId 平台标识
     * @return 有效会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private UserSession activeSession(String authorization, String platformId) {
        String accessToken = parseBearer(authorization);
        UserSession session = sessionRepository
                .findByPlatformIdAndTokenHash(platformId, AuthSecretDigest.hash(accessToken))
                .orElseThrow(() -> new AuthException(ApiErrorCode.SESSION_INVALID));
        Instant now = clock.instant();
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)) {
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        return session;
    }

    /**
     * 读取会话所属用户并确认用户仍处于启用状态。
     *
     * @param platformId 平台标识
     * @param session 有效会话
     * @return 用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private PlatformUser findSessionUser(String platformId, UserSession session) {
        PlatformUser user = userRepository.findByPlatformIdAndId(platformId, session.getUserId())
                .orElseThrow(() -> new AuthException(ApiErrorCode.SESSION_INVALID));
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new AuthException(ApiErrorCode.ACCOUNT_DISABLED);
        }
        return user;
    }

    /**
     * 构造不包含敏感字段的用户摘要。
     *
     * @param user 用户
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private UserSummary summarize(PlatformUser user) {
        String departmentName = Optional.ofNullable(user.getDepartmentId())
                .flatMap(id -> departmentRepository.findByPlatformIdAndId(user.getPlatformId(), id))
                .map(department -> department.getName())
                .orElse("");
        List<UserRole> userRoles = userRoleRepository
                .findByPlatformIdAndUserId(user.getPlatformId(), user.getId());
        Set<UUID> roleIds = userRoles.stream().map(UserRole::getRoleId).collect(Collectors.toSet());
        List<Role> roles = roleRepository.findByPlatformIdAndIdIn(user.getPlatformId(), roleIds);
        List<String> roleNames = roles.stream().map(Role::getName).toList();
        List<String> roleCodes = roles.stream().map(Role::getCode).sorted().toList();
        List<String> permissionCodes = permissionRepository
                .findByPlatformIdAndIdIn(
                        user.getPlatformId(), permissionIds(user.getPlatformId(), roleIds)).stream()
                .map(Permission::getCode).sorted().toList();
        return new UserSummary(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getEmail(), departmentName, roleCodes, roleNames, permissionCodes,
                user.getPersonalSkillVersion());
    }

    /**
     * 查询角色集合对应的权限主键。
     *
     * @param platformId 平台标识
     * @param roleIds 角色主键集合
     * @return 权限主键集合
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private Set<UUID> permissionIds(String platformId, Set<UUID> roleIds) {
        return rolePermissionRepository.findByPlatformIdAndRoleIdIn(platformId, roleIds).stream()
                .map(RolePermission::getPermissionId)
                .collect(Collectors.toSet());
    }

    /**
     * 加载主体角色和权限编码。
     *
     * @param user 用户
     * @return SecurityContext 主体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private AuthenticatedUser securityUser(PlatformUser user) {
        List<UserRole> userRoles = userRoleRepository
                .findByPlatformIdAndUserId(user.getPlatformId(), user.getId());
        Set<UUID> roleIds = userRoles.stream().map(UserRole::getRoleId).collect(Collectors.toSet());
        List<Role> roles = roleRepository.findByPlatformIdAndIdIn(user.getPlatformId(), roleIds);
        Set<UUID> permissionIds = rolePermissionRepository
                .findByPlatformIdAndRoleIdIn(user.getPlatformId(), roleIds)
                .stream().map(RolePermission::getPermissionId).collect(Collectors.toSet());
        List<Permission> permissions = permissionRepository
                .findByPlatformIdAndIdIn(user.getPlatformId(), permissionIds);
        return new AuthenticatedUser(
                user.getId(),
                user.getPlatformId(),
                user.getUsername(),
                roles.stream().map(Role::getCode).collect(Collectors.toSet()),
                permissions.stream().map(Permission::getCode).collect(Collectors.toSet()));
    }

    /**
     * 生成高熵访问凭证。
     *
     * @return 原始访问凭证
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String newAccessToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * 计算令牌摘要，数据库永不保存原始令牌。
     *
     * @param accessToken 原始访问凭证
     * @return 十六进制令牌摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    /**
     * 解析并校验 Bearer 请求头格式。
     *
     * @param authorization Authorization 请求头
     * @return 原始访问凭证
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String parseBearer(String authorization) {
        String prefix = "Bearer ";
        if (authorization == null || !authorization.startsWith(prefix)) {
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        String token = authorization.substring(prefix.length()).trim();
        if (token.isEmpty()) {
            throw new AuthException(ApiErrorCode.SESSION_INVALID);
        }
        return token;
    }
}
