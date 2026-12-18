package com.nexumcraft.platform.workspace.web;

/** 工作区 references/raw 下已经落盘的资料。 */
public record WorkspaceMaterialRecord(String filename, String path, long size) { }
