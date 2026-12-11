package com.nexumcraft.platform.skill.service;

import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import io.github.lvdaxianer.dinghai.filestorage.core.DownloadObject;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectKey;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectMetadata;
import io.github.lvdaxianer.dinghai.filestorage.core.UploadRequest;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Dinghai FileStorage 的 Skill 文件适配器。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Component
public class DinghaiSkillFileStorage implements SkillFileStorage {
    private final FileStorage fileStorage;

    /**
     * 创建 Dinghai Skill 文件适配器。
     *
     * @param fileStorage Dinghai 文件存储
     */
    public DinghaiSkillFileStorage(FileStorage fileStorage) {
        this.fileStorage = fileStorage;
    }

    /**
     * 通过 Dinghai 写入对象并计算 SHA-256。
     */
    @Override
    public StoredSkillFile store(String objectKey, InputStream content, long contentLength,
                                 String contentType) {
        try {
            ObjectKey key = ObjectKey.of(objectKey);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            ObjectMetadata metadata = fileStorage.put(UploadRequest.of(
                    key, new DigestInputStream(content, digest), contentLength, contentType));
            return new StoredSkillFile(metadata.key().value(), metadata.contentLength(),
                    hex(digest.digest()));
        } catch (NoSuchAlgorithmException | RuntimeException exception) {
            throw new SkillStorageException(exception);
        }
    }

    /**
     * 打开 Dinghai 对象并保留底层下载句柄。
     */
    @Override
    public SkillFileDownload open(String objectKey) {
        try {
            Optional<DownloadObject> result = fileStorage.get(ObjectKey.of(objectKey));
            DownloadObject download = result.orElseThrow(SkillStorageException::new);
            return new SkillFileDownload(download.inputStream(), download.metadata().contentLength(),
                    download.metadata().contentType(), () -> closeDownload(download));
        } catch (RuntimeException exception) {
            if (exception instanceof SkillStorageException) {
                throw exception;
            }
            throw new SkillStorageException(exception);
        }
    }

    /**
     * 判断 Dinghai 对象是否存在。
     */
    @Override
    public boolean exists(String objectKey) {
        try {
            return fileStorage.exists(ObjectKey.of(objectKey));
        } catch (RuntimeException exception) {
            throw new SkillStorageException(exception);
        }
    }

    /**
     * 删除 Dinghai 对象。
     */
    @Override
    public void delete(String objectKey) {
        try {
            fileStorage.delete(ObjectKey.of(objectKey));
        } catch (RuntimeException exception) {
            throw new SkillStorageException(exception);
        }
    }

    private String hex(byte[] digest) {
        StringBuilder result = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }

    private void closeDownload(DownloadObject download) {
        try {
            download.close();
        } catch (java.io.IOException exception) {
            throw new SkillStorageException(exception);
        }
    }
}
