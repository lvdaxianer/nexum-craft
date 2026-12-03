package com.nexumcraft.platform.model.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 模型连接探测结果状态。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public enum ModelProbeStatus {
    /** 探测成功。 */
    SUCCESS,
    /** 服务拒绝了身份凭据。 */
    AUTH_FAILED,
    /** 服务未找到目标模型。 */
    MODEL_NOT_FOUND,
    /** 服务地址不可达。 */
    UNREACHABLE,
    /** 探测超时。 */
    TIMEOUT,
    /** 服务协议不受支持。 */
    UNSUPPORTED,
    /** 其他探测失败。 */
    FAILED;

    /**
     * 返回前端稳定使用的短横线编码。
     *
     * @return JSON 编码
     */
    @JsonValue
    public String value() {
        return name().toLowerCase().replace('_', '-');
    }

    /**
     * 从 JSON 编码恢复状态。
     *
     * @param value JSON 编码
     * @return 状态
     */
    @JsonCreator
    public static ModelProbeStatus fromValue(String value) {
        return value == null ? null : valueOf(value.replace('-', '_').toUpperCase());
    }
}
