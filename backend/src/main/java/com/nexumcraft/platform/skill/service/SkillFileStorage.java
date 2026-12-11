package com.nexumcraft.platform.skill.service;

import java.io.InputStream;

/**
 * Skill 文件存储端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public interface SkillFileStorage {
    /**
     * 写入一个由服务端生成对象 Key 的 Skill 包。
     *
     * @param objectKey 对象 Key
     * @param content 内容流
     * @param contentLength 内容长度
     * @param contentType 内容类型
     * @return 已保存文件摘要
     */
    StoredSkillFile store(String objectKey, InputStream content, long contentLength,
                          String contentType);

    /**
     * 打开已保存对象，用于受控下载。
     *
     * @param objectKey 对象 Key
     * @return 下载对象
     */
    SkillFileDownload open(String objectKey);

    /**
     * 判断对象是否存在，供发布和资源选项门禁复用。
     *
     * @param objectKey 对象 Key
     * @return 对象是否存在
     */
    boolean exists(String objectKey);

    /**
     * 删除一个 Skill 对象。
     *
     * @param objectKey 对象 Key
     */
    void delete(String objectKey);
}
