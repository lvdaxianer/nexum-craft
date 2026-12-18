package com.nexumcraft.platform.model.web;

import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 创建和编辑模型的受控请求字段。
 *
 * @param name 模型名称
 * @param provider 服务来源
 * @param model 模型标识
 * @param type 模型类型
 * @param contextWindow 上下文长度
 * @param maxOutputTokens 最大输出 token 数
 * @param capabilities 能力标签
 * @param description 模型描述
 * @param enabled 是否启用
 * @param accessUrl 服务访问 URL
 * @param apiKey API Key，仅写入不回显
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelRequest(
        @NotBlank @Size(max = 128) String name,
        @NotNull ModelServiceSource provider,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._:-]{0,127}") String model,
        @NotNull ModelType type,
        @NotNull @Positive @Max(4_194_304) Integer contextWindow,
        @NotNull @Positive @Max(4_194_304) Integer maxOutputTokens,
        @Valid @Size(max = 20) List<@NotNull ModelCapability> capabilities,
        @Size(max = 500) String description,
        Boolean enabled,
        @NotBlank @Size(max = 512) String accessUrl,
        @Size(max = 4096) String apiKey) {
    /**
     * 补齐历史客户端的输出容量、可选布尔值和集合默认值。
     */
    public ModelRequest {
        maxOutputTokens = maxOutputTokens == null && contextWindow != null
                ? ModelConfigurationDraft.defaultMaxOutputTokens(contextWindow) : maxOutputTokens;
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
        description = description == null ? "" : description;
        enabled = enabled == null ? Boolean.TRUE : enabled;
        accessUrl = accessUrl == null ? "" : accessUrl;
        apiKey = apiKey == null ? "" : apiKey;
    }

    /**
     * 校验输出容量不能超过总上下文长度。
     *
     * @return 是否满足容量关系
     */
    @AssertTrue(message = "最大输出 token 数不能超过上下文长度")
    public boolean isOutputCapacityWithinContext() {
        return contextWindow == null || maxOutputTokens == null || maxOutputTokens <= contextWindow;
    }
}
