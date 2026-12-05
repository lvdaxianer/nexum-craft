package com.nexumcraft.platform.skill.service;

/**
 * 已写入文件存储的 Skill 包摘要。
 *
 * @param objectKey 对象 Key
 * @param contentLength 存储字节数
 * @param sha256 SHA-256 摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record StoredSkillFile(String objectKey, long contentLength, String sha256) {
}
