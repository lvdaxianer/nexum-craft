package com.nexumcraft.platform.workspace.web;

/** 工作区资料单文件上传状态。 */
public enum WorkspaceMaterialUploadStatus {
    /** 文件已经原子落盘并进入同步 outbox。 */
    UPLOADED,
    /** 文件未能落盘或进入同步 outbox。 */
    FAILED
}
