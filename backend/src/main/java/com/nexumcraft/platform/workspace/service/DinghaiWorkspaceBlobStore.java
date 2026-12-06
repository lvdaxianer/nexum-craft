package com.nexumcraft.platform.workspace.service;

import io.github.lvdaxianer.dinghai.filestorage.core.DownloadObject;
import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectKey;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectMetadata;
import io.github.lvdaxianer.dinghai.filestorage.core.UploadRequest;
import java.io.InputStream;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 基于独立 Dinghai FileStorage 实例的工作区 blob 适配器。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public class DinghaiWorkspaceBlobStore implements WorkspaceBlobStore {
    private static final String KEY_PREFIX = "workspace-versions/";
    private static final Pattern HASH_PATTERN = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern PLATFORM_PATTERN = Pattern.compile("[A-Za-z0-9._-]+");

    private final FileStorage fileStorage;

    /**
     * 创建 Dinghai workspace blob 适配器。
     *
     * @param fileStorage 独立 versions bucket 存储
     */
    public DinghaiWorkspaceBlobStore(FileStorage fileStorage) {
        this.fileStorage = fileStorage;
    }

    /**
     * 通过内容摘要生成对象 Key，并跳过已存在的不可变 blob。
     */
    @Override
    public StoredWorkspaceBlob store(String platformId, String hash, InputStream content,
            long contentLength, String contentType) {
        ObjectKey key = objectKey(platformId, hash);
        try {
            if (fileStorage.exists(key)) {
                return metadata(fileStorage.stat(key), hash);
            }
            ObjectMetadata stored = fileStorage.put(
                    UploadRequest.of(key, content, contentLength, contentType));
            return toStoredBlob(stored, hash);
        } catch (RuntimeException exception) {
            throw wrap(exception);
        }
    }

    /** 打开 Dinghai 对象并保留底层下载句柄。 */
    @Override
    public WorkspaceBlobDownload open(String platformId, String hash) {
        ObjectKey key = objectKey(platformId, hash);
        try {
            DownloadObject download = fileStorage.get(key).orElseThrow(
                    WorkspaceBlobStorageException::new);
            return new WorkspaceBlobDownload(download.inputStream(),
                    download.metadata().contentLength(), download.metadata().contentType(),
                    () -> closeDownload(download));
        } catch (WorkspaceBlobStorageException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw wrap(exception);
        }
    }

    /** 检查 Dinghai 对象是否存在。 */
    @Override
    public boolean exists(String platformId, String hash) {
        try {
            return fileStorage.exists(objectKey(platformId, hash));
        } catch (RuntimeException exception) {
            throw wrap(exception);
        }
    }

    /** 删除 Dinghai 对象，底层实现保持幂等。 */
    @Override
    public void delete(String platformId, String hash) {
        try {
            fileStorage.delete(objectKey(platformId, hash));
        } catch (RuntimeException exception) {
            throw wrap(exception);
        }
    }

    private ObjectKey objectKey(String platformId, String hash) {
        validateKeyParts(platformId, hash);
        return ObjectKey.of(KEY_PREFIX + platformId + "/" + hash.substring(0, 2)
                + "/" + hash.substring(2, 4) + "/" + hash);
    }

    private void validateKeyParts(String platformId, String hash) {
        if (platformId == null || !PLATFORM_PATTERN.matcher(platformId).matches()
                || hash == null || !HASH_PATTERN.matcher(hash).matches()) {
            throw new IllegalArgumentException("invalid workspace blob key");
        }
    }

    private StoredWorkspaceBlob metadata(Optional<ObjectMetadata> metadata, String hash) {
        return toStoredBlob(metadata.orElseThrow(() -> new WorkspaceBlobStorageException()), hash);
    }

    private StoredWorkspaceBlob toStoredBlob(ObjectMetadata metadata, String hash) {
        return new StoredWorkspaceBlob(metadata.key().value(), metadata.contentLength(),
                metadata.contentType(), hash);
    }

    private WorkspaceBlobStorageException wrap(RuntimeException exception) {
        return exception instanceof WorkspaceBlobStorageException workspaceException
                ? workspaceException : new WorkspaceBlobStorageException(exception);
    }

    private void closeDownload(DownloadObject download) {
        try {
            download.close();
        } catch (java.io.IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }
}
