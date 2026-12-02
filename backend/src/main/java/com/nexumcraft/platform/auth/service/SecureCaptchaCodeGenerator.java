package com.nexumcraft.platform.auth.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * 使用安全随机数生成无歧义的图形验证码文本。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class SecureCaptchaCodeGenerator implements CaptchaCodeGenerator {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 4;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 生成四位大写字母数字验证码。
     *
     * @return 验证码文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public String generate() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int index = 0; index < CODE_LENGTH; index++) {
            code.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
