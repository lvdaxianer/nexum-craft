package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.skill.domain.SkillResource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;

/** 根据个人 Skill 当前版本生成顺序无关的稳定指纹。 */
@Service
public class PersonalSkillFingerprintService {
    /** 计算个人 Skill 集合的 SHA-256 指纹。 */
    public String calculate(List<SkillResource> resources) {
        String canonical = (resources == null ? List.<SkillResource>of() : resources).stream()
                .sorted(Comparator.comparing(resource -> resource.getId().toString()))
                .map(this::canonicalResource)
                .collect(java.util.stream.Collectors.joining("\n"));
        return digest(canonical);
    }

    private String canonicalResource(SkillResource resource) {
        return resource.getId() + "|" + resource.getVersion() + "|" + resource.getSha256();
    }

    private String digest(String canonical) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required", exception);
        }
    }
}
