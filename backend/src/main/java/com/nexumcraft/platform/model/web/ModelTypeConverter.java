package com.nexumcraft.platform.model.web;

import com.nexumcraft.platform.model.domain.ModelType;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * 将查询参数中的模型类型转换为领域枚举。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Component
public class ModelTypeConverter implements Converter<String, ModelType> {

    /**
     * 转换模型类型查询值。
     *
     * @param source 查询参数值
     * @return 模型类型
     */
    @Override
    public ModelType convert(String source) {
        return ModelType.fromValue(source);
    }
}
