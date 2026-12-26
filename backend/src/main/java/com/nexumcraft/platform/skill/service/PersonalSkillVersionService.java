package com.nexumcraft.platform.skill.service;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.skill.repository.SkillUserLibraryRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 维护按平台用户划分的个人 Skill 集合版本。 */
@Service
public class PersonalSkillVersionService {
    private final PlatformUserRepository userRepository;
    private final SkillUserLibraryRepository libraryRepository;

    public PersonalSkillVersionService(PlatformUserRepository userRepository) {
        this(userRepository, null);
    }

    @Autowired
    public PersonalSkillVersionService(
            PlatformUserRepository userRepository,
            SkillUserLibraryRepository libraryRepository) {
        this.userRepository = userRepository;
        this.libraryRepository = libraryRepository;
    }

    /** 读取当前用户版本；版本在用户创建时初始化为 1。 */
    @Transactional(readOnly = true)
    public long currentVersion(String platformId, UUID userId) {
        return requiredUser(platformId, userId).getPersonalSkillVersion();
    }

    /** 在调用方业务事务中递增当前用户版本。 */
    @Transactional
    public long increment(String platformId, UUID userId) {
        PlatformUser user = userRepository.findByPlatformIdAndIdForUpdate(platformId, userId)
                .orElseThrow(() -> new IllegalStateException("personal skill owner not found"));
        long nextVersion = user.advancePersonalSkillVersion();
        userRepository.saveAndFlush(user);
        return nextVersion;
    }

    /** 公共 Skill 当前版本变化时递增所有受影响用户的版本。 */
    @Transactional
    public void incrementForResourceUsers(String platformId, UUID skillResourceId) {
        if (libraryRepository == null) return;
        libraryRepository.findUserIdsByPlatformIdAndSkillResourceId(platformId, skillResourceId)
                .forEach(userId -> increment(platformId, userId));
    }

    private PlatformUser requiredUser(String platformId, UUID userId) {
        return userRepository.findByPlatformIdAndId(platformId, userId)
                .orElseThrow(() -> new IllegalStateException("personal skill owner not found"));
    }
}
